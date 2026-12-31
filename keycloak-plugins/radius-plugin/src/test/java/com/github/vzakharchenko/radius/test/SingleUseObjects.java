package com.github.vzakharchenko.radius.test;

import org.keycloak.models.SingleUseObjectProvider;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Keycloak's store for single use objects, kept in memory for unit tests. Nothing expires;
 * the lifespan an entry was stored with can be asked for.
 */
public class SingleUseObjects implements SingleUseObjectProvider {

    private final Map<String, Map<String, String>> notes = new ConcurrentHashMap<>();
    private final Map<String, Long> lifespans = new ConcurrentHashMap<>();

    @Override
    public void put(String key, long lifespanSeconds, Map<String, String> values) {
        notes.put(key, values == null ? Map.of() : Map.copyOf(values));
        lifespans.put(key, lifespanSeconds);
    }

    @Override
    public Map<String, String> get(String key) {
        return notes.get(key);
    }

    @Override
    public Map<String, String> remove(String key) {
        lifespans.remove(key);
        return notes.remove(key);
    }

    @Override
    public boolean replace(String key, Map<String, String> values) {
        return notes.replace(key, Map.copyOf(values)) != null;
    }

    @Override
    public boolean putIfAbsent(String key, long lifespanInSeconds) {
        boolean stored = notes.putIfAbsent(key, Map.of()) == null;
        if (stored) {
            lifespans.put(key, lifespanInSeconds);
        }
        return stored;
    }

    @Override
    public boolean contains(String key) {
        return notes.containsKey(key);
    }

    /** @return the seconds each entry was stored for, by key */
    public Map<String, Long> lifespans() {
        return Map.copyOf(lifespans);
    }

    public void clear() {
        notes.clear();
        lifespans.clear();
    }

    @Override
    public void close() {
        // a provider is closed at the end of each session; the entries stay
    }
}
