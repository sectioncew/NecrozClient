package com.necrozd.client.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Deterministic, insertion-ordered registry with immutable snapshots.
 * Writes are synchronized; readers use a safely published snapshot.
 */
public final class Registry<T> {
    private final Function<? super T, String> keyOf;
    private final Map<String, T> entries = new LinkedHashMap<>();
    private volatile Map<String, T> lookup = Map.of();
    private volatile List<T> snapshot = List.of();

    public Registry(Function<? super T, String> keyOf) {
        this.keyOf = Objects.requireNonNull(keyOf, "keyOf");
    }

    public synchronized boolean register(T value) {
        Objects.requireNonNull(value, "value");
        String key = Objects.requireNonNull(keyOf.apply(value), "registry key");
        if (key.isBlank() || entries.containsKey(key)) return false;
        entries.put(key, value);
        publish();
        return true;
    }

    public T get(String key) {
        return key == null ? null : lookup.get(key);
    }

    public List<T> values() {
        return snapshot;
    }

    public int size() {
        return snapshot.size();
    }

    public synchronized void clear() {
        if (entries.isEmpty()) return;
        entries.clear();
        publish();
    }

    private void publish() {
        lookup = Map.copyOf(entries);
        snapshot = List.copyOf(entries.values());
    }
}
