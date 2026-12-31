package com.github.vzakharchenko.radius.dm.logout;

import org.jboss.logging.Logger;

import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Sends Disconnect-Requests off the request threads. A device that does not answer costs
 * seconds, so the work is bounded: a few threads, a queue of limited length, and never more
 * than one request at a time for a session. What finds no room is not lost: the check of all
 * sessions, once a minute, takes it up again.
 */
public final class DisconnectQueue {

    public static final int THREADS = 4;
    public static final int QUEUE_LENGTH = 256;

    private static final Logger LOGGER = Logger.getLogger(DisconnectQueue.class);
    private static final long IDLE_SECONDS = 60L;
    private static final long LOG_INTERVAL_MILLIS = 10_000L;

    private final Set<String> inProgress = ConcurrentHashMap.newKeySet();
    private final Consumer<DisconnectJob> sender;
    private final ThreadPoolExecutor pool;
    private final AtomicLong lastLogged = new AtomicLong();

    public DisconnectQueue(Consumer<DisconnectJob> sender) {
        this(sender, THREADS, QUEUE_LENGTH);
    }

    public DisconnectQueue(Consumer<DisconnectJob> sender, int threads, int queueLength) {
        AtomicInteger number = new AtomicInteger();
        this.sender = sender;
        this.pool = new ThreadPoolExecutor(threads, threads, IDLE_SECONDS, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(queueLength), runnable -> {
                    Thread thread = new Thread(runnable,
                            "radius-disconnect-" + number.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                });
        pool.allowCoreThreadTimeOut(true);
    }

    /**
     * Sends the request in the background.
     *
     * @return false if it is not sent: the session already has a request in progress, the
     * queue is full, or the server is stopping
     */
    public boolean submit(DisconnectJob job) {
        String id = job.session().getId();
        if (!inProgress.add(id)) {
            return false;
        }
        try {
            pool.execute(() -> finish(job));
            return true;
        } catch (RejectedExecutionException e) {
            inProgress.remove(id);
            refused(e);
            return false;
        }
    }

    /**
     * Sends the request on the calling thread and waits for the device.
     *
     * @return false if it is not sent: the session already has a request in progress
     */
    public boolean send(DisconnectJob job) {
        if (!inProgress.add(job.session().getId())) {
            return false;
        }
        finish(job);
        return true;
    }

    private void finish(DisconnectJob job) {
        try {
            sender.accept(job);
        } catch (RuntimeException e) {
            LOGGER.error("the outcome of a Disconnect-Request could not be recorded", e);
        } finally {
            inProgress.remove(job.session().getId());
        }
    }

    private void refused(RejectedExecutionException e) {
        if (pool.isShutdown()) {
            LOGGER.debug("Disconnect-Request not sent: shutting down", e);
            return;
        }
        long now = System.currentTimeMillis();
        long last = lastLogged.get();
        if (now - last >= LOG_INTERVAL_MILLIS && lastLogged.compareAndSet(last, now)) {
            LOGGER.warnf("Disconnect-Requests wait for devices that do not answer (%d "
                    + "wait); new ones are left to the check of all RADIUS sessions, once a "
                    + "minute", pool.getQueue().size());
        }
    }

    /** @return the number of requests that wait for a thread now */
    public int getWaiting() {
        return pool.getQueue().size();
    }

    public void close() {
        pool.shutdownNow();
    }
}
