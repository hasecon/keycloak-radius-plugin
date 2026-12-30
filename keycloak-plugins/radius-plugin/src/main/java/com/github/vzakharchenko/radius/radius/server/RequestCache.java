package com.github.vzakharchenko.radius.radius.server;

import com.github.vzakharchenko.radius.radius.wire.RadiusWire;

import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * Remembers the requests of the last seconds per peer and identifier (RFC 5080 section 2.2.2).
 * It answers a retransmission with the reply that was already sent instead of doing the work
 * again, and it keeps the Request Authenticator that is needed to sign the reply.
 *
 * <p>Not thread safe: one instance belongs to one channel and is only used on its event loop.
 */
public final class RequestCache {

    public static final int DEFAULT_CAPACITY = 16_384;
    public static final long DEFAULT_LIFETIME_SECONDS = 30;

    private final Map<Key, Entry> entries = new LinkedHashMap<>();
    private final int capacity;
    private final long lifetimeNanos;
    private final LongSupplier clock;

    /** One request and, once it was sent, its reply. */
    public static final class Entry {
        private final byte[] requestAuthenticator;
        private final byte[] secret;
        private final long created;
        private byte[] response;

        private Entry(byte[] requestAuthenticator, byte[] secret, long created) {
            this.requestAuthenticator = requestAuthenticator;
            this.secret = secret;
            this.created = created;
        }

        public byte[] getRequestAuthenticator() {
            return requestAuthenticator.clone();
        }

        public byte[] getSecret() {
            return secret.clone();
        }

        /**
         * @return the reply that was sent, or null while the request is still being handled
         */
        public byte[] getResponse() {
            return response == null ? null : response.clone();
        }

        public void setResponse(byte[] value) {
            this.response = value.clone();
        }
    }

    private record Key(InetSocketAddress peer, int identifier) {
    }

    public RequestCache() {
        this(DEFAULT_CAPACITY, DEFAULT_LIFETIME_SECONDS, System::nanoTime);
    }

    public RequestCache(int capacity, long lifetimeSeconds, LongSupplier nanoClock) {
        this.capacity = capacity;
        this.lifetimeNanos = TimeUnit.SECONDS.toNanos(lifetimeSeconds);
        this.clock = nanoClock;
    }

    /**
     * @return the pending or answered request with this peer and identifier, or null
     */
    public Entry find(InetSocketAddress peer, int identifier) {
        Entry entry = entries.get(new Key(peer, identifier));
        return entry == null || expired(entry) ? null : entry;
    }

    /**
     * @return the earlier request that this packet repeats, or null if the packet is new
     */
    public Entry duplicateOf(InetSocketAddress peer, byte[] packet) {
        Entry entry = find(peer, RadiusWire.identifier(packet));
        boolean same = entry != null && MessageDigest.isEqual(entry.requestAuthenticator,
                RadiusWire.authenticator(packet));
        return same ? entry : null;
    }

    /**
     * Records a new request; an older one with the same peer and identifier is forgotten.
     */
    public Entry begin(InetSocketAddress peer, byte[] packet, byte[] secret) {
        Key key = new Key(peer, RadiusWire.identifier(packet));
        entries.remove(key);
        evict();
        Entry entry = new Entry(RadiusWire.authenticator(packet), secret.clone(),
                clock.getAsLong());
        entries.put(key, entry);
        return entry;
    }

    /**
     * Forgets a request that ends without a reply, so its retransmission is handled as a new
     * request. A request that was answered, or that another request with the same identifier
     * has replaced, stays.
     */
    public void forget(UnansweredRequest unanswered) {
        Key key = new Key(unanswered.getPeer(), unanswered.getIdentifier());
        Entry entry = entries.get(key);
        if (entry != null && entry.response == null
                && unanswered.isFor(entry.requestAuthenticator)) {
            entries.remove(key);
        }
    }

    public int size() {
        return entries.size();
    }

    private boolean expired(Entry entry) {
        return clock.getAsLong() - entry.created > lifetimeNanos;
    }

    private void evict() {
        Iterator<Entry> oldestFirst = entries.values().iterator();
        while (oldestFirst.hasNext()) {
            Entry entry = oldestFirst.next();
            if (!expired(entry) && entries.size() < capacity) {
                break;
            }
            oldestFirst.remove();
        }
    }
}
