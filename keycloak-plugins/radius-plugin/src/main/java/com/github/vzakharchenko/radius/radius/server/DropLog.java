package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.radius.metrics.RadiusMetrics;
import org.jboss.logging.Logger;

import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Reports dropped packets without letting a flood of them fill the log. Per minute there is
 * one warning per peer address and reason, and at most {@value #MAX_WARNINGS} warnings in
 * all: packets with forged sender addresses would otherwise each be a new peer. The rest is
 * logged at debug level, and counted in one warning when the minute is over.
 *
 * <p>Not thread safe: used on one event loop.
 */
public final class DropLog {

    /** Warnings per minute, all peers and reasons together. */
    public static final int MAX_WARNINGS = 20;

    private static final Logger LOGGER = Logger.getLogger(DropLog.class);
    private static final long INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(1);

    private final Map<String, Long> lastWarning = new HashMap<>();
    private final LongSupplier clock;
    private long windowStart;
    private int warnings;
    private long unreported;

    public DropLog() {
        this(System::nanoTime);
    }

    public DropLog(LongSupplier nanoClock) {
        this.clock = nanoClock;
        this.windowStart = nanoClock.getAsLong();
    }

    /**
     * @return true if the packet was reported as a warning
     */
    public boolean dropped(InetSocketAddress peer, String reason) {
        RadiusMetrics.refusedPacket();
        String address = peer == null || peer.getAddress() == null
                ? "unknown address" : peer.getAddress().getHostAddress();
        String key = address + '|' + reason;
        long now = clock.getAsLong();
        nextMinute(now);
        Long last = lastWarning.get(key);
        boolean repeat = last != null && now - last <= INTERVAL_NANOS;
        if (repeat || warnings >= MAX_WARNINGS) {
            unreported += repeat ? 0 : 1;
            LOGGER.debugf("RADIUS packet from %s dropped: %s", address, reason);
            return false;
        }
        warnings++;
        lastWarning.put(key, now);
        LOGGER.warnf("RADIUS packet from %s dropped: %s (repeats within a minute are "
                + "logged at debug level)", address, reason);
        return true;
    }

    private void nextMinute(long now) {
        if (now - windowStart <= INTERVAL_NANOS) {
            return;
        }
        if (unreported > 0) {
            LOGGER.warnf("%d more RADIUS packets from other senders were dropped; only %d "
                    + "warnings a minute are written, the rest is logged at debug level",
                    unreported, MAX_WARNINGS);
        }
        lastWarning.values().removeIf(last -> now - last > INTERVAL_NANOS);
        windowStart = now;
        warnings = 0;
        unreported = 0;
    }
}
