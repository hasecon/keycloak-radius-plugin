package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.radius.metrics.RadiusMetrics;
import org.jboss.logging.Logger;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Handles RADIUS requests off the network threads, with a fixed number of threads and a
 * queue of limited length. A request that finds the queue full is dropped, and so is one
 * that waited so long that the device no longer expects the answer; the device sends it
 * again. So a flood of requests costs a bounded amount of memory and threads, the server does
 * no work whose result nobody waits for, and Keycloak itself keeps running.
 */
public final class RequestExecutor {

    /** Handling a request waits for the database or LDAP, hence more threads than cores. */
    public static final int THREADS = Math.max(8,
            Runtime.getRuntime().availableProcessors() * 4);
    public static final int QUEUE_LENGTH = THREADS * 32;
    /**
     * A request that waited longer for a thread is not handled any more: devices give up, or
     * send the request again, after a few seconds.
     */
    public static final long MAX_WAIT_MILLIS = 10_000L;

    private static final Logger LOGGER = Logger.getLogger(RequestExecutor.class);
    private static final long IDLE_SECONDS = 60L;
    private static final long LOG_INTERVAL_MILLIS = 10_000L;
    private static final Runnable NOTHING = () -> { };
    private static final RequestExecutor INSTANCE = measured(
            new RequestExecutor(THREADS, QUEUE_LENGTH));

    private final ThreadPoolExecutor executor;
    private final long maxWaitNanos;
    private final AtomicLong droppedCount = new AtomicLong();
    private final AtomicLong lastLogged = new AtomicLong();

    /** A request in the queue: what to do, and what to do when it is not handled. */
    private final class Job implements Runnable {
        private final Runnable task;
        private final Runnable unhandled;
        private final long queuedAt = System.nanoTime();

        private Job(Runnable task, Runnable unhandled) {
            this.task = task;
            this.unhandled = unhandled;
        }

        @Override
        public void run() {
            long waited = System.nanoTime() - queuedAt;
            if (waited > maxWaitNanos) {
                RadiusMetrics.waitedTooLong();
                dropped("they waited too long for a free handler");
                giveUp();
                return;
            }
            RadiusMetrics.waited(waited);
            handle();
        }

        private void handle() {
            long started = System.nanoTime();
            try {
                task.run();
            } catch (RuntimeException e) {
                LOGGER.error("a RADIUS request could not be handled", e);
                giveUp();
            } finally {
                RadiusMetrics.handled(System.nanoTime() - started);
            }
        }

        private void giveUp() {
            try {
                unhandled.run();
            } catch (RuntimeException e) {
                LOGGER.debug("a dropped RADIUS request could not be reported", e);
            }
        }
    }

    public RequestExecutor(int threads, int queueLength) {
        this(threads, queueLength, MAX_WAIT_MILLIS);
    }

    public RequestExecutor(int threads, int queueLength, long maxWaitMillis) {
        AtomicInteger number = new AtomicInteger();
        maxWaitNanos = TimeUnit.MILLISECONDS.toNanos(maxWaitMillis);
        executor = new ThreadPoolExecutor(threads, threads, IDLE_SECONDS, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueLength), runnable -> {
                    Thread thread = new Thread(runnable,
                            "radius-request-" + number.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                }, (job, pool) -> rejected(job));
        executor.allowCoreThreadTimeOut(true);
    }

    /** The shared executor is the one whose queue and handlers are on the metrics endpoint. */
    private static RequestExecutor measured(RequestExecutor executor) {
        RadiusMetrics.gauge(RadiusMetrics.WAITING,
                "RADIUS requests that wait for a free handler", executor,
                RequestExecutor::getWaiting);
        RadiusMetrics.gauge(RadiusMetrics.BUSY,
                "Handlers that work on a RADIUS request", executor, RequestExecutor::getBusy);
        return executor;
    }

    /** The executor of all RADIUS listeners of this server. */
    public static RequestExecutor shared() {
        return INSTANCE;
    }

    /**
     * Handles the request on one of the threads, or drops it when all are busy and the queue
     * is full, or when the server is stopping.
     */
    public void execute(Runnable task) {
        execute(task, NOTHING);
    }

    /**
     * @param unhandled runs instead when the request is dropped or handling it failed; it
     *                  must not block
     */
    public void execute(Runnable task, Runnable unhandled) {
        executor.execute(new Job(task, unhandled));
    }

    private void rejected(Runnable job) {
        RadiusMetrics.queueFull();
        dropped("all handlers are busy and the queue is full");
        if (job instanceof Job request) {
            request.giveUp();
        }
    }

    private void dropped(String why) {
        long total = droppedCount.incrementAndGet();
        long now = System.currentTimeMillis();
        long last = lastLogged.get();
        if (now - last >= LOG_INTERVAL_MILLIS && lastLogged.compareAndSet(last, now)) {
            LOGGER.warnf("RADIUS requests are being dropped: %s (%d handlers, %d requests "
                            + "wait, %d dropped so far)", why, executor.getMaximumPoolSize(),
                    executor.getQueue().size(), total);
        }
    }

    public long getDropped() {
        return droppedCount.get();
    }

    /** @return the number of threads that exist now */
    public int getThreads() {
        return executor.getPoolSize();
    }

    /** @return the number of threads that handle a request now */
    public int getBusy() {
        return executor.getActiveCount();
    }

    /** @return the number of requests that wait for a thread now */
    public int getWaiting() {
        return executor.getQueue().size();
    }

    /**
     * Stops taking requests; what is being handled is finished. The shared executor is never
     * stopped: its threads are daemon threads and end by themselves when idle.
     */
    public void shutdown() {
        executor.shutdown();
    }
}
