package com.github.vzakharchenko.radius.load.support;

/**
 * The meters of the plugin as the metrics endpoint of Keycloak names them, and the labels the
 * load tests ask for.
 */
public final class Meters {

    public static final String RESPONSES = "keycloak_radius_responses_total";
    public static final String ACCEPT = "type=\"access_accept\"";
    public static final String REJECT = "type=\"access_reject\"";
    public static final String DROPPED = "keycloak_radius_requests_dropped_total";
    public static final String QUEUE_FULL = "reason=\"queue_full\"";
    public static final String WAITED_TOO_LONG = "reason=\"waited_too_long\"";
    public static final String UNANSWERED = "keycloak_radius_requests_unanswered_total";
    public static final String REFUSED = "keycloak_radius_packets_refused_total";
    public static final String HANDLED = "keycloak_radius_requests_handling_seconds_count";
    public static final String WAITED = "keycloak_radius_requests_wait_seconds_count";
    public static final String WAITED_SECONDS = "keycloak_radius_requests_wait_seconds_sum";
    public static final String WAITING = "keycloak_radius_requests_waiting";
    public static final String BUSY = "keycloak_radius_handlers_busy";

    private Meters() {
    }

    /** @return how much the samples with that name and those labels rose between the two */
    public static double delta(MetricsSnapshot before, MetricsSnapshot after, String name,
                               String... labels) {
        return after.sum(name, labels) - before.sum(name, labels);
    }
}
