package com.github.vzakharchenko.radius.radius.handlers;

import org.jboss.logging.Logger;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Handles RADIUS requests off the network threads, with a fixed number of threads and a
 * queue of limited length. A request that finds the queue full is dropped; the device sends
 * it again. So a flood of requests costs a bounded amount of memory and threads, and Keycloak
 * itself keeps running.
 */
public final class RequestExecutor {

    /** Handling a request waits for the database or LDAP, hence more threads than cores. */
    public static final int THREADS = Math.max(8,
            Runtime.getRuntime().availableProcessors() * 4);
    public static final int QUEUE_LENGTH = THREADS * 32;

    private static final Logger LOGGER = Logger.getLogger(RequestExecutor.class);
    private static final long IDLE_SECONDS = 60L;
    private static final long LOG_INTERVAL_MILLIS = 10_000L;
    private static final RequestExecutor INSTANCE = new RequestExecutor(THREADS, QUEUE_LENGTH);

    private final ThreadPoolExecutor executor;
    private final AtomicLong droppedCount = new AtomicLong();
    private final AtomicLong lastLogged = new AtomicLong();

    public RequestExecutor(int threads, int queueLength) {
        AtomicInteger number = new AtomicInteger();
        executor = new ThreadPoolExecutor(threads, threads, IDLE_SECONDS, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueLength), runnable -> {
                    Thread thread = new Thread(runnable,
                            "radius-request-" + number.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                }, (task, pool) -> dropped(pool));
        executor.allowCoreThreadTimeOut(true);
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
        executor.execute(() -> run(task));
    }

    private void dropped(ThreadPoolExecutor pool) {
        long total = droppedCount.incrementAndGet();
        long now = System.currentTimeMillis();
        long last = lastLogged.get();
        if (now - last >= LOG_INTERVAL_MILLIS && lastLogged.compareAndSet(last, now)) {
            LOGGER.warnf("RADIUS requests are being dropped: all %d handlers are busy and "
                            + "%d requests wait (%d dropped so far)",
                    pool.getMaximumPoolSize(), pool.getQueue().size(), total);
        }
    }

    private static void run(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            LOGGER.error("a RADIUS request could not be handled", e);
        }
    }

    public long getDropped() {
        return droppedCount.get();
    }

    /** @return the number of threads that exist now */
    public int getThreads() {
        return executor.getPoolSize();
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
