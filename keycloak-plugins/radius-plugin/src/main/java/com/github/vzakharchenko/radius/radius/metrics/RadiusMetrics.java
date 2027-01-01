package com.github.vzakharchenko.radius.radius.metrics;

import com.github.vzakharchenko.radius.radius.wire.RadiusWire;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.Metrics;
import io.micrometer.core.instrument.Timer;

import java.util.concurrent.TimeUnit;
import java.util.function.ToDoubleFunction;

/**
 * The meters of the RADIUS server. They are registered in the meter registry of Keycloak, so
 * with metrics switched on ({@code KC_METRICS_ENABLED=true}) they are on the metrics endpoint,
 * next to the meters of Keycloak itself. With metrics switched off they cost next to nothing.
 *
 * <p>Names and tags are fixed. Never put a value from a packet (a user name, an address, an
 * attribute) in a name or a tag: every new value is a new time series that is kept for as
 * long as Keycloak runs, so a sender could fill the memory with them.
 */
public final class RadiusMetrics {

    /** Replies that a handler sent, by kind ({@code type}). */
    public static final String RESPONSES = "keycloak.radius.responses";
    /** Requests that a handler ended without a reply, the dropped ones among them. */
    public static final String UNANSWERED = "keycloak.radius.requests.unanswered";
    /** Requests that were not handled because the server was saturated ({@code reason}). */
    public static final String DROPPED = "keycloak.radius.requests.dropped";
    /** UDP packets the guard refused: unknown sender, malformed, not authentic. */
    public static final String REFUSED = "keycloak.radius.packets.refused";
    /** How long a request waited for a free handler. */
    public static final String WAIT = "keycloak.radius.requests.wait";
    /** How long a handler worked on a request. */
    public static final String HANDLING = "keycloak.radius.requests.handling";
    /** Requests that wait for a free handler now. */
    public static final String WAITING = "keycloak.radius.requests.waiting";
    /** Handlers that work on a request now. */
    public static final String BUSY = "keycloak.radius.handlers.busy";

    public static final String TAG_TYPE = "type";
    public static final String TAG_REASON = "reason";

    private static final Counter ACCESS_ACCEPTS = responses("access_accept");
    private static final Counter ACCESS_REJECTS = responses("access_reject");
    private static final Counter ACCOUNTING_RESPONSES = responses("accounting_response");
    private static final Counter OTHER_RESPONSES = responses("other");
    private static final Counter UNANSWERED_REQUESTS = Counter.builder(UNANSWERED)
            .description("RADIUS requests that a handler ended without a reply")
            .register(Metrics.globalRegistry);
    private static final Counter QUEUE_FULL = dropped("queue_full");
    private static final Counter WAITED_TOO_LONG = dropped("waited_too_long");
    private static final Counter REFUSED_PACKETS = Counter.builder(REFUSED)
            .description("RADIUS packets over UDP that were refused before they were handled")
            .register(Metrics.globalRegistry);
    private static final Timer WAIT_TIMER = Timer.builder(WAIT)
            .description("Time a RADIUS request waited for a free handler")
            .register(Metrics.globalRegistry);
    private static final Timer HANDLING_TIMER = Timer.builder(HANDLING)
            .description("Time a handler worked on a RADIUS request")
            .register(Metrics.globalRegistry);

    private RadiusMetrics() {
    }

    private static Counter responses(String type) {
        return Counter.builder(RESPONSES)
                .description("RADIUS replies sent by the handlers")
                .tag(TAG_TYPE, type)
                .register(Metrics.globalRegistry);
    }

    private static Counter dropped(String reason) {
        return Counter.builder(DROPPED)
                .description("RADIUS requests dropped because the server was saturated")
                .tag(TAG_REASON, reason)
                .register(Metrics.globalRegistry);
    }

    /**
     * A handler sent a reply.
     *
     * @param code the packet code of the reply (RFC 2865 section 3)
     */
    public static void response(int code) {
        responseCounter(code).increment();
    }

    private static Counter responseCounter(int code) {
        if (code == RadiusWire.ACCESS_ACCEPT) {
            return ACCESS_ACCEPTS;
        }
        if (code == RadiusWire.ACCESS_REJECT) {
            return ACCESS_REJECTS;
        }
        return code == RadiusWire.ACCOUNTING_RESPONSE ? ACCOUNTING_RESPONSES : OTHER_RESPONSES;
    }

    /** A handler ended a request without a reply. */
    public static void unanswered() {
        UNANSWERED_REQUESTS.increment();
    }

    /** A request was dropped because all handlers were busy and the queue was full. */
    public static void queueFull() {
        QUEUE_FULL.increment();
    }

    /** A request was dropped because it waited too long for a free handler. */
    public static void waitedTooLong() {
        WAITED_TOO_LONG.increment();
    }

    /** The guard refused a packet. */
    public static void refusedPacket() {
        REFUSED_PACKETS.increment();
    }

    /** A request got a handler after it waited this long. */
    public static void waited(long nanos) {
        WAIT_TIMER.record(nanos, TimeUnit.NANOSECONDS);
    }

    /** A handler worked this long on a request. */
    public static void handled(long nanos) {
        HANDLING_TIMER.record(nanos, TimeUnit.NANOSECONDS);
    }

    /**
     * Registers a value that is read when the metrics are collected. The registry does not
     * keep the source alive.
     */
    public static <T> void gauge(String name, String description, T source,
                                 ToDoubleFunction<T> value) {
        Gauge.builder(name, source, value)
                .description(description)
                .register(Metrics.globalRegistry);
    }
}
