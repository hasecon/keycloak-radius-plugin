package com.github.vzakharchenko.radius.load.support;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Watches Keycloak while devices are at work, once a second: it asks Keycloak itself for a
 * page and for its readiness, and it reads the queue and the handlers of the plugin from the
 * metrics endpoint. A server that is flooded over RADIUS must go on answering all three.
 *
 * <p>Read the results after {@link #close()}.
 */
public final class ServerWatch implements AutoCloseable {

    /** How long Keycloak may take to answer. */
    public static final Duration TIMEOUT = Duration.ofSeconds(5);

    private static final String WAITING = "keycloak_radius_requests_waiting";
    private static final String BUSY = "keycloak_radius_handlers_busy";
    private static final long INTERVAL_MILLIS = 1000;

    private final LoadEnvironment env;
    private final AtomicBoolean stop = new AtomicBoolean();
    private final List<String> failures = new ArrayList<>();
    private final Thread thread;
    private int rounds;
    private long slowestMillis;
    private double mostWaiting;
    private double mostBusy;

    private ServerWatch(LoadEnvironment env) {
        this.env = env;
        this.thread = Thread.ofPlatform().name("load-watch").start(this::watch);
    }

    public static ServerWatch start(LoadEnvironment env) {
        return new ServerWatch(env);
    }

    private void watch() {
        while (!stop.get()) {
            ask(() -> status(env.realmUrl()));
            ask(() -> status(env.readyUrl()));
            ask(() -> {
                MetricsSnapshot now = env.metrics(TIMEOUT);
                mostWaiting = Math.max(mostWaiting, now.sum(WAITING));
                mostBusy = Math.max(mostBusy, now.sum(BUSY));
            });
            rounds++;
            try {
                Thread.sleep(INTERVAL_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private void status(String url) {
        int status = env.get(url, TIMEOUT).statusCode();
        if (status != 200) {
            throw new IllegalStateException(url + " answered " + status);
        }
    }

    private void ask(Runnable question) {
        long started = System.nanoTime();
        try {
            question.run();
        } catch (IllegalStateException e) {
            failures.add(e.getMessage());
        }
        slowestMillis = Math.max(slowestMillis,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started));
    }

    /** Stops watching; the results are complete when this returns. */
    @Override
    public void close() {
        stop.set(true);
        try {
            thread.join(TimeUnit.SECONDS.toMillis(30));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** The times Keycloak did not answer, or not with 200, within {@link #TIMEOUT}. */
    public List<String> failures() {
        return List.copyOf(failures);
    }

    /** How often Keycloak was asked: every round is a page, the readiness and the metrics. */
    public int rounds() {
        return rounds;
    }

    public long slowestMillis() {
        return slowestMillis;
    }

    /** The longest queue that was seen. */
    public double mostWaiting() {
        return mostWaiting;
    }

    /** The most handlers that were seen at work at one moment. */
    public double mostBusy() {
        return mostBusy;
    }
}
