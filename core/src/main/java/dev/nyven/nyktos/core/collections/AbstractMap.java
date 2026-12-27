package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.consumer.ThrowingBiConsumer;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.Iterator;
import java.util.NoSuchElementException;
import org.jetbrains.annotations.Nullable;

/**
 * What all maps have in common: reading, equality and the text form, on top of a map of the JDK.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
abstract sealed class AbstractMap<K, V> implements Map<K, V> permits AbstractMutableMap, HashImmutableMap {

    /** The entries. Without {@code null}. */
    final java.util.Map<K, V> content;

    /**
     * Creates the map.
     *
     * @param entries the entries, without {@code null}; the map keeps this object
     */
    AbstractMap(java.util.Map<K, V> entries) {
        this.content = entries;
    }

    @Override
    public V get(K key) {
        V value = content.get(Checks.checkParameterNotNull(key, "key"));
        if (value == null) {
            throw new NoSuchElementException("No such key: " + key);
        }
        return value;
    }

    @Override
    public Uncertain<V> find(K key) {
        return Uncertain.of(content.get(Checks.checkParameterNotNull(key, "key")));
    }

    @Override
    public V getOrDefault(K key, V fallback) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(fallback, "fallback");
        V value = content.get(key);
        return value == null ? fallback : value;
    }

    @Override
    public boolean containsKey(K key) {
        return content.containsKey(Checks.checkParameterNotNull(key, "key"));
    }

    @Override
    public boolean containsValue(V value) {
        return content.containsValue(Checks.checkParameterNotNull(value, "value"));
    }

    @Override
    public int size() {
        return content.size();
    }

    @Override
    public <X extends Exception> void forEach(ThrowingBiConsumer<? super K, ? super V, X> action) throws X {
        Checks.checkParameterNotNull(action, "action");
        for (java.util.Map.Entry<K, V> entry : content.entrySet()) {
            action.accept(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public Iterator<Map.Entry<K, V>> iterator() {
        Iterator<java.util.Map.Entry<K, V>> entries = content.entrySet().iterator();
        return new Iterator<>() {
            @Override
            public boolean hasNext() {
                return entries.hasNext();
            }

            @Override
            public Map.Entry<K, V> next() {
                java.util.Map.Entry<K, V> entry = entries.next();
                return new Map.Entry<>(entry.getKey(), entry.getValue());
            }

            @Override
            public void remove() {
                entries.remove();
            }
        };
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return this == other || other instanceof Map<?, ?> map && content.equals(map.java());
    }

    @Override
    public int hashCode() {
        return content.hashCode();
    }

    /**
     * Returns the content in the form of the JDK, for example {@code {a=1, b=2}}.
     *
     * @return the text
     */
    @Override
    public String toString() {
        return content.toString();
    }
}
