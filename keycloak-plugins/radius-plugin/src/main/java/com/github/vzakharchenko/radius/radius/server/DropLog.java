package com.github.vzakharchenko.radius.radius.server;

import org.jboss.logging.Logger;

import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Reports dropped packets without letting a flood of them fill the log: one warning per peer
 * address and reason per minute, the rest at debug level.
 *
 * <p>Not thread safe: used on one event loop.
 */
public final class DropLog {

    private static final Logger LOGGER = Logger.getLogger(DropLog.class);
    private static final long INTERVAL_NANOS = TimeUnit.MINUTES.toNanos(1);
    private static final int MAX_TRACKED = 1024;

    private final Map<String, Long> lastWarning = new HashMap<>();

    public void dropped(InetSocketAddress peer, String reason) {
        String address = peer == null || peer.getAddress() == null
                ? "unknown address" : peer.getAddress().getHostAddress();
        String key = address + '|' + reason;
        long now = System.nanoTime();
        Long last = lastWarning.get(key);
        if (last == null || now - last > INTERVAL_NANOS) {
            if (lastWarning.size() >= MAX_TRACKED) {
                lastWarning.clear();
            }
            lastWarning.put(key, now);
            LOGGER.warnf("RADIUS packet from %s dropped: %s (repeats within a minute are "
                    + "logged at debug level)", address, reason);
        } else {
            LOGGER.debugf("RADIUS packet from %s dropped: %s", address, reason);
        }
    }
}
