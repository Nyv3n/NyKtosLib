package dev.nyven.nyktos.core.collections;

import java.util.HashMap;

/**
 * An immutable map on top of a {@link HashMap}.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class HashImmutableMap<K, V> extends AbstractMap<K, V> implements ImmutableMap<K, V> {

    /**
     * Creates the map.
     *
     * @param entries the entries, without {@code null}; the map keeps this object
     */
    HashImmutableMap(HashMap<K, V> entries) {
        super(java.util.Collections.unmodifiableMap(entries));
    }

    @Override
    public ImmutableMap<K, V> immutable() {
        return this;
    }

    @Override
    public java.util.Map<K, V> java() {
        return new JavaMapView<>(this);
    }
}
