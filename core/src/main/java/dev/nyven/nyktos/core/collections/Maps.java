package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.Function;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collector;

/**
 * Creates maps.
 *
 * <p>The plain name gives a mutable map. <b>This differs from the JDK</b>, whose {@code Map.of} cannot be changed;
 * here that is {@code immutableOf}. The methods that end in {@code from} copy existing entries.
 *
 * <p>Where keys are given twice, one of the two values would be lost without notice. So every method here throws
 * an {@link IllegalArgumentException} that names the key.
 *
 * <p>There is one exception: if the source is a {@link ConcurrentMap} or a {@link java.util.concurrent.ConcurrentMap},
 * the last value counts. Such a map can return a key twice when another thread writes to it, and the caller could do
 * nothing about it.
 */
public final class Maps {

    private Maps() {
    }

    /**
     * Creates an entry, for the methods that take entries: {@code Maps.ofEntries(entry("a", 1), entry("b", 2))}.
     *
     * @param key   the key
     * @param value the value
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     * @return the entry
     */
    public static <K, V> Map.Entry<K, V> entry(K key, V value) {
        return new Map.Entry<>(key, value);
    }

    /**
     * Creates an empty mutable map.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     */
    public static <K, V> MutableMap<K, V> of() {
        return new HashMutableMap<>(new HashMap<>());
    }

    /**
     * Creates a mutable map with one entry.
     *
     * @param key    the key
     * @param value  the value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     */
    public static <K, V> MutableMap<K, V> of(K key, V value) {
        return ofEntries(entry(key, value));
    }

    /**
     * Creates a mutable map with two entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> MutableMap<K, V> of(K key1, V value1, K key2, V value2) {
        return ofEntries(entry(key1, value1), entry(key2, value2));
    }

    /**
     * Creates a mutable map with three entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param key3   the third key
     * @param value3 the third value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> MutableMap<K, V> of(K key1, V value1, K key2, V value2, K key3, V value3) {
        return ofEntries(entry(key1, value1), entry(key2, value2), entry(key3, value3));
    }

    /**
     * Creates a mutable map from any number of entries.
     *
     * @param entries the entries, see {@link #entry}
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <K, V> MutableMap<K, V> ofEntries(Map.Entry<? extends K, ? extends V>... entries) {
        return new HashMutableMap<>(given(entries));
    }

    /**
     * Creates a mutable map with the entries of something else, for example of a list of entries.
     *
     * @param entries the entries to copy; read once
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal, unless the source is a {@link ConcurrentMap}
     */
    public static <K, V> MutableMap<K, V> from(
            Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        return new HashMutableMap<>(copied(entries));
    }

    /**
     * Creates a mutable map with the entries of a map of the JDK.
     *
     * @param map the map to copy
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     * @throws NullPointerException     if the map has a {@code null} key or value; the message is
     *                                  {@code Parameter 'map' must not have a null key}, or
     *                                  {@code Parameter 'map' must not have a null value: } and the key
     * @throws IllegalArgumentException if two keys are equal, which is possible in an
     *                                  {@link java.util.IdentityHashMap}, unless the source is a
     *                                  {@link java.util.concurrent.ConcurrentMap}
     */
    public static <K, V> MutableMap<K, V> from(java.util.Map<? extends K, ? extends V> map) {
        return new HashMutableMap<>(copied(map));
    }

    /**
     * Creates an empty immutable map.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     */
    public static <K, V> ImmutableMap<K, V> immutableOf() {
        return new HashImmutableMap<>(new HashMap<>());
    }

    /**
     * Creates an immutable map with one entry.
     *
     * @param key    the key
     * @param value  the value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     */
    public static <K, V> ImmutableMap<K, V> immutableOf(K key, V value) {
        return immutableOfEntries(entry(key, value));
    }

    /**
     * Creates an immutable map with two entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> ImmutableMap<K, V> immutableOf(K key1, V value1, K key2, V value2) {
        return immutableOfEntries(entry(key1, value1), entry(key2, value2));
    }

    /**
     * Creates an immutable map with three entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param key3   the third key
     * @param value3 the third value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> ImmutableMap<K, V> immutableOf(K key1, V value1, K key2, V value2, K key3, V value3) {
        return immutableOfEntries(entry(key1, value1), entry(key2, value2), entry(key3, value3));
    }

    /**
     * Creates an immutable map from any number of entries.
     *
     * @param entries the entries, see {@link #entry}
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <K, V> ImmutableMap<K, V> immutableOfEntries(Map.Entry<? extends K, ? extends V>... entries) {
        return new HashImmutableMap<>(given(entries));
    }

    /**
     * Creates an immutable map with the entries of something else, for example of a list of entries.
     *
     * @param entries the entries to copy; read once
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal, unless the source is a {@link ConcurrentMap}
     */
    public static <K, V> ImmutableMap<K, V> immutableFrom(
            Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        return new HashImmutableMap<>(copied(entries));
    }

    /**
     * Creates an immutable map with the entries of a map of the JDK.
     *
     * @param map the map to copy
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     * @throws NullPointerException     if the map has a {@code null} key or value; the message is
     *                                  {@code Parameter 'map' must not have a null key}, or
     *                                  {@code Parameter 'map' must not have a null value: } and the key
     * @throws IllegalArgumentException if two keys are equal, which is possible in an
     *                                  {@link java.util.IdentityHashMap}, unless the source is a
     *                                  {@link java.util.concurrent.ConcurrentMap}
     */
    public static <K, V> ImmutableMap<K, V> immutableFrom(java.util.Map<? extends K, ? extends V> map) {
        return new HashImmutableMap<>(copied(map));
    }

    /**
     * Creates an empty concurrent map.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     */
    public static <K, V> ConcurrentMap<K, V> concurrentOf() {
        return new HashConcurrentMap<>(new ConcurrentHashMap<>());
    }

    /**
     * Creates a concurrent map with one entry.
     *
     * @param key    the key
     * @param value  the value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     */
    public static <K, V> ConcurrentMap<K, V> concurrentOf(K key, V value) {
        return concurrentOfEntries(entry(key, value));
    }

    /**
     * Creates a concurrent map with two entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> ConcurrentMap<K, V> concurrentOf(K key1, V value1, K key2, V value2) {
        return concurrentOfEntries(entry(key1, value1), entry(key2, value2));
    }

    /**
     * Creates a concurrent map with three entries.
     *
     * @param key1   the first key
     * @param value1 the first value
     * @param key2   the second key
     * @param value2 the second value
     * @param key3   the third key
     * @param value3 the third value
     * @param <K>    the type of the keys
     * @param <V>    the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    public static <K, V> ConcurrentMap<K, V> concurrentOf(K key1, V value1, K key2, V value2, K key3, V value3) {
        return concurrentOfEntries(entry(key1, value1), entry(key2, value2), entry(key3, value3));
    }

    /**
     * Creates a concurrent map from any number of entries.
     *
     * @param entries the entries, see {@link #entry}
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <K, V> ConcurrentMap<K, V> concurrentOfEntries(Map.Entry<? extends K, ? extends V>... entries) {
        return new HashConcurrentMap<>(new ConcurrentHashMap<>(given(entries)));
    }

    /**
     * Creates a concurrent map with the entries of something else, for example of a list of entries.
     *
     * @param entries the entries to copy; read once
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a new map
     * @throws IllegalArgumentException if two keys are equal, unless the source is a {@link ConcurrentMap}
     */
    public static <K, V> ConcurrentMap<K, V> concurrentFrom(
            Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        return new HashConcurrentMap<>(new ConcurrentHashMap<>(copied(entries)));
    }

    /**
     * Creates a concurrent map with the entries of a map of the JDK.
     *
     * @param map the map to copy
     * @param <K> the type of the keys
     * @param <V> the type of the values
     * @return a new map
     * @throws NullPointerException     if the map has a {@code null} key or value; the message is
     *                                  {@code Parameter 'map' must not have a null key}, or
     *                                  {@code Parameter 'map' must not have a null value: } and the key
     * @throws IllegalArgumentException if two keys are equal, which is possible in an
     *                                  {@link java.util.IdentityHashMap}, unless the source is a
     *                                  {@link java.util.concurrent.ConcurrentMap}
     */
    public static <K, V> ConcurrentMap<K, V> concurrentFrom(java.util.Map<? extends K, ? extends V> map) {
        return new HashConcurrentMap<>(new ConcurrentHashMap<>(copied(map)));
    }

    /**
     * Collects a stream to a mutable map with one entry per element. Two elements with the same key make the
     * stream fail with an {@link IllegalArgumentException}.
     *
     * @param keyFunction   returns the key for an element
     * @param valueFunction returns the value for an element
     * @param <E>           the type of the elements
     * @param <K>           the type of the keys
     * @param <V>           the type of the values
     * @return the collector
     */
    public static <E, K, V> Collector<E, ?, MutableMap<K, V>> collector(
            Function<? super E, ? extends K> keyFunction, Function<? super E, ? extends V> valueFunction) {
        Checks.checkParameterNotNull(keyFunction, "keyFunction");
        Checks.checkParameterNotNull(valueFunction, "valueFunction");
        return collector(keyFunction, valueFunction, HashMutableMap::new);
    }

    /**
     * Collects a stream to an immutable map with one entry per element. Two elements with the same key make the
     * stream fail with an {@link IllegalArgumentException}.
     *
     * @param keyFunction   returns the key for an element
     * @param valueFunction returns the value for an element
     * @param <E>           the type of the elements
     * @param <K>           the type of the keys
     * @param <V>           the type of the values
     * @return the collector
     */
    public static <E, K, V> Collector<E, ?, ImmutableMap<K, V>> immutableCollector(
            Function<? super E, ? extends K> keyFunction, Function<? super E, ? extends V> valueFunction) {
        Checks.checkParameterNotNull(keyFunction, "keyFunction");
        Checks.checkParameterNotNull(valueFunction, "valueFunction");
        return collector(keyFunction, valueFunction, HashImmutableMap::new);
    }

    /**
     * Collects a stream to a concurrent map with one entry per element. Two elements with the same key make the
     * stream fail with an {@link IllegalArgumentException}.
     *
     * @param keyFunction   returns the key for an element
     * @param valueFunction returns the value for an element
     * @param <E>           the type of the elements
     * @param <K>           the type of the keys
     * @param <V>           the type of the values
     * @return the collector
     */
    public static <E, K, V> Collector<E, ?, ConcurrentMap<K, V>> concurrentCollector(
            Function<? super E, ? extends K> keyFunction, Function<? super E, ? extends V> valueFunction) {
        Checks.checkParameterNotNull(keyFunction, "keyFunction");
        Checks.checkParameterNotNull(valueFunction, "valueFunction");
        return collector(
                keyFunction, valueFunction, entries -> new HashConcurrentMap<>(new ConcurrentHashMap<>(entries)));
    }

    private static <K, V> HashMap<K, V> given(Map.Entry<? extends K, ? extends V>[] entries) {
        Checks.checkParameterNotNull(entries, "entries");
        return copied(Arrays.asList(entries));
    }

    private static <K, V> HashMap<K, V> copied(Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        List<Map.Entry<K, V>> elements = new ArrayImmutableList<>(Collections.copied(entries, "entries"));
        HashMap<K, V> copy = new HashMap<>();
        for (Map.Entry<K, V> entry : elements) {
            store(copy, entry.key(), entry.value(), entries instanceof ConcurrentMap<?, ?>);
        }
        return copy;
    }

    private static <K, V> HashMap<K, V> copied(java.util.Map<? extends K, ? extends V> map) {
        Checks.checkParameterNotNull(map, "map");
        HashMap<K, V> copy = new HashMap<>();
        for (java.util.Map.Entry<? extends K, ? extends V> entry : map.entrySet()) {
            K key = entry.getKey();
            V value = entry.getValue();
            if (key == null) {
                throw new NullPointerException("Parameter 'map' must not have a null key");
            }
            if (value == null) {
                throw new NullPointerException("Parameter 'map' must not have a null value: " + key);
            }
            store(copy, key, value, map instanceof java.util.concurrent.ConcurrentMap<?, ?>);
        }
        return copy;
    }

    private static <K, V> void store(HashMap<K, V> entries, K key, V value, boolean lastCounts) {
        if (lastCounts) {
            entries.put(key, value);
        } else {
            Collections.putNew(entries, key, value);
        }
    }

    private static <E, K, V, M extends Map<K, V>> Collector<E, ?, M> collector(
            Function<? super E, ? extends K> keyFunction, Function<? super E, ? extends V> valueFunction,
            Function<HashMap<K, V>, M> constructor) {
        return Collector.<E, HashMap<K, V>, M>of(
                HashMap::new,
                (entries, element) -> Collections.putNew(entries,
                        Checks.checkReturnedNotNull(keyFunction.apply(element), "keyFunction"),
                        Checks.checkReturnedNotNull(valueFunction.apply(element), "valueFunction")),
                (first, second) -> {
                    second.forEach((key, value) -> Collections.putNew(first, key, value));
                    return first;
                },
                constructor::apply);
    }
}
