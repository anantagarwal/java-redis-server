package io.anant.store;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple in-memory key-value store backed by a ConcurrentHashMap.
 * Redis itself uses a single-threaded model, but we use ConcurrentHashMap
 * for safe access in a multi-threaded environment if needed in the future.
 */
public class InMemoryStore {

    private final ConcurrentHashMap<String, String> data = new ConcurrentHashMap<>();

    public void set(String key, String value) {
        data.put(key, value);
    }

    public String get(String key) {
        return data.get(key);
    }

    public boolean exists(String key) {
        return data.containsKey(key);
    }

    public boolean delete(String key) {
        return data.remove(key) != null;
    }

    public int size() {
        return data.size();
    }
}
