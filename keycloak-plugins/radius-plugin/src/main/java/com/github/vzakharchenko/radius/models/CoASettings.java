package com.github.vzakharchenko.radius.models;

import java.time.Duration;

public class CoASettings {
    /** How long the record of an ended RADIUS session is kept, unless configured. */
    public static final Duration DEFAULT_RETENTION = Duration.ofDays(30);

    private int coaPort;
    private boolean useCoAPackage;
    private Duration retention = DEFAULT_RETENTION;

    public int getCoaPort() {
        return coaPort;
    }

    public void setCoaPort(int coaPort) {
        this.coaPort = coaPort;
    }

    public boolean isUseCoAPackage() {
        return useCoAPackage;
    }

    public void setUseCoAPackage(boolean useCoAPackage) {
        this.useCoAPackage = useCoAPackage;
    }

    /**
     * @return how long the record of an ended RADIUS session is kept before it is deleted
     */
    public Duration getRetention() {
        return retention;
    }

    public void setRetention(Duration retention) {
        this.retention = retention == null ? DEFAULT_RETENTION : retention;
    }
}
