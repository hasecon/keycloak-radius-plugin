package com.github.vzakharchenko.radius.radius.handlers;

import com.github.vzakharchenko.radius.providers.IUpstreamCall;
import org.jboss.logging.Logger;
import org.tinyradius.packet.RadiusPacket;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Limits how many request threads wait for upstream RADIUS servers at the same time. An
 * upstream server that does not answer holds a thread for seconds. Without a limit it would
 * take every thread, and logins that need no upstream server would wait as well.
 *
 * <p>All upstream servers together get half of the request threads, and one server half of
 * that. A call that finds no room is not made and counts as not answered.
 */
public final class UpstreamLimit {

    public static final int TOTAL = Math.max(2, RequestExecutor.THREADS / 2);
    public static final int PER_UPSTREAM = Math.max(1, TOTAL / 2);

    private static final Logger LOGGER = Logger.getLogger(UpstreamLimit.class);
    private static final long LOG_INTERVAL_MILLIS = 10_000L;
    private static final UpstreamLimit INSTANCE = new UpstreamLimit(TOTAL, PER_UPSTREAM);

    private final Semaphore total;
    private final int perUpstream;
    private final Map<String, Semaphore> byUpstream = new ConcurrentHashMap<>();
    private final AtomicLong refusedCount = new AtomicLong();
    private final AtomicLong lastLogged = new AtomicLong();

    public UpstreamLimit(int total, int perUpstream) {
        this.total = new Semaphore(total);
        this.perUpstream = perUpstream;
    }

    /** The limit of all RADIUS listeners of this server. */
    public static UpstreamLimit shared() {
        return INSTANCE;
    }

    /**
     * @return the answer of the upstream server; null, without calling it, when too many
     * calls are waiting already
     */
    public RadiusPacket call(IUpstreamCall call, RadiusPacket localAnswer) {
        String name = String.valueOf(call.upstream());
        Semaphore own = byUpstream.computeIfAbsent(name, key -> new Semaphore(perUpstream));
        if (!own.tryAcquire()) {
            return refused(name);
        }
        if (!total.tryAcquire()) {
            own.release();
            return refused(name);
        }
        try {
            return call.send(localAnswer);
        } finally {
            total.release();
            own.release();
        }
    }

    private RadiusPacket refused(String name) {
        long count = refusedCount.incrementAndGet();
        long now = System.currentTimeMillis();
        long last = lastLogged.get();
        if (now - last >= LOG_INTERVAL_MILLIS && lastLogged.compareAndSet(last, now)) {
            LOGGER.warnf("upstream RADIUS server \"%s\" is not asked: too many requests "
                    + "wait for an upstream answer already (%d refused so far). Is the "
                    + "server reachable?", name, count);
        }
        return null;
    }

    public long getRefused() {
        return refusedCount.get();
    }
}
