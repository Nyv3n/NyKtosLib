package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.consumer.ThrowingBiConsumer;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jetbrains.annotations.Nullable;

/**
 * Values that are found by a key, without a defined order.
 *
 * <p>This type only reads. It does not say whether the content can change: that depends on whether it is a
 * {@link MutableMap} or an {@link ImmutableMap}. A method that keeps the map calls {@link #immutable()}.
 *
 * <p>It is not a {@link java.util.Map}, whose methods return {@code null} for a missing key; see
 * {@link #java()}. {@link Maps} creates maps.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
public sealed interface Map<K, V> extends Iterable<Map.Entry<K, V>> permits MutableMap, ImmutableMap, AbstractMap {

    /**
     * Returns the value of a key that has to be there. If it may be missing, use {@link #find(Object)}.
     *
     * @param key the key
     * @return the value
     * @throws NoSuchElementException if there is no such key; the message names it
     */
    V get(K key);

    /**
     * Looks up the value of a key that may be missing.
     *
     * @param key the key
     * @return the value, or an empty {@code Uncertain}
     */
    Uncertain<V> find(K key);

    /**
     * Returns the value of a key, or a replacement if it is missing.
     *
     * @param key      the key
     * @param fallback the replacement; it is not stored
     * @return the value or {@code fallback}
     */
    V getOrDefault(K key, V fallback);

    /**
     * Checks whether a key is in the map.
     *
     * @param key the key to look for
     * @return whether it has a value
     */
    boolean containsKey(K key);

    /**
     * Checks whether a value is in the map. It has to look at every entry.
     *
     * @param value the value to look for
     * @return whether at least one key has it
     */
    boolean containsValue(V value);

    /**
     * Returns the number of entries.
     *
     * @return the number, 0 if empty
     */
    int size();

    /**
     * Checks whether there are no entries.
     *
     * @return whether the size is 0
     */
    default boolean isEmpty() {
        return size() == 0;
    }

    /**
     * Copies the keys to a set.
     *
     * @return the current keys; later changes of the map do not show
     */
    default ImmutableSet<K> keys() {
        return new HashImmutableSet<>(Collections.hashed(Collections.mapped(this, Entry::key)));
    }

    /**
     * Copies the values to a list. A value that several keys have is in it once per key.
     *
     * @return the current values; later changes of the map do not show
     */
    default ImmutableList<V> values() {
        return new ArrayImmutableList<>(Collections.mapped(this, Entry::value));
    }

    /**
     * Copies the entries to a set.
     *
     * @return the current entries; later changes of the map do not show
     */
    default ImmutableSet<Entry<K, V>> entries() {
        return Sets.immutableFrom(this);
    }

    /**
     * Calls an action for every key and its value.
     *
     * @param action the action
     * @param <X>    the exception the action may throw
     * @throws X if {@code action} throws it; the remaining entries are skipped
     */
    <X extends Exception> void forEach(ThrowingBiConsumer<? super K, ? super V, X> action) throws X;

    /**
     * Makes a map of the entries that pass a check.
     *
     * @param predicate the check for a key and its value
     * @param <X>       the exception the check may throw
     * @return a new map
     * @throws X if {@code predicate} throws it
     */
    <X extends Exception> Map<K, V> filter(ThrowingBiPredicate<? super K, ? super V, X> predicate) throws X;

    /**
     * Makes a map with the same keys and converted values.
     *
     * @param mapper converts one value
     * @param <R>    the type of the new values
     * @param <X>    the exception the function may throw
     * @return a new map
     * @throws X if {@code mapper} throws it
     */
    <R, X extends Exception> Map<K, R> mapValues(ThrowingFunction<? super V, ? extends R, X> mapper) throws X;

    /**
     * Converts every entry to one element of a list.
     *
     * @param mapper returns the element for a key and its value
     * @param <R>    the type of the elements
     * @param <X>    the exception the function may throw
     * @return a new list
     * @throws X if {@code mapper} throws it
     */
    <R, X extends Exception> List<R> map(ThrowingBiFunction<? super K, ? super V, ? extends R, X> mapper) throws X;

    /**
     * Copies the entries to a new mutable map.
     *
     * @return a map that shares nothing with this one but the keys and values
     */
    default MutableMap<K, V> mutable() {
        return Maps.from(this);
    }

    /**
     * Returns the entries as an immutable map, for example to give them to others.
     *
     * @return a copy, or this map itself if it is immutable already
     */
    default ImmutableMap<K, V> immutable() {
        return Maps.immutableFrom(this);
    }

    /**
     * Copies the entries to a new map for many threads.
     *
     * @return a map that shares nothing with this one but the keys and values
     */
    default ConcurrentMap<K, V> concurrent() {
        return Maps.concurrentFrom(this);
    }

    /**
     * Returns an iterator over the entries. Only the one of a mutable type can remove entries.
     *
     * @return a new iterator
     */
    @Override
    Iterator<Entry<K, V>> iterator();

    /**
     * Returns a stream of the entries, for lazy work and for the methods of the JDK.
     *
     * @return a sequential stream
     */
    default Stream<Entry<K, V>> stream() {
        return StreamSupport.stream(spliterator(), false);
    }

    /**
     * Returns the entries as a map of the JDK, for foreign code.
     *
     * <p>It is a view and not a copy: both sides see every change. It can be written to if this map can, and it
     * rejects a {@code null} key or value, also if it is only searched. There are two exceptions, which never store
     * {@code null} but may just not find it: {@code keySet()}, {@code values()} and {@code entrySet()}, and
     * {@code remove(key, null)} on the view of a {@link ConcurrentMap}. As the JDK demands, its {@code get} returns
     * {@code null} for a missing key. A {@code removeIf} on its {@code keySet()}, {@code values()} or
     * {@code entrySet()} works entry by entry: if the filter throws, what was removed before stays removed.
     *
     * @return the view
     */
    java.util.Map<K, V> java();

    /**
     * A key with its value. It does not change when the map does.
     *
     * @param key   the key
     * @param value the value
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     */
    record Entry<K, V>(K key, V value) {

        /**
         * Creates an entry.
         *
         * @throws NullPointerException if the key or the value is {@code null}
         */
        public Entry {
            Checks.checkParameterNotNull(key, "key");
            Checks.checkParameterNotNull(value, "value");
        }

        /**
         * Compares the key and the value with those of another entry of this type. An entry of the JDK is never equal.
         *
         * @param other the object to compare with
         * @return whether both have an equal key and an equal value
         */
        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Entry<?, ?> entry && key.equals(entry.key) && value.equals(entry.value);
        }

        /**
         * Returns the same hash code as an entry of the JDK, so that the hash codes of maps match too.
         *
         * @return the hash code
         * @see java.util.Map.Entry#hashCode()
         */
        @Override
        public int hashCode() {
            return key.hashCode() ^ value.hashCode();
        }

        /**
         * Returns the entry as {@code key=value}.
         *
         * @return the text
         */
        @Override
        public String toString() {
            return key + "=" + value;
        }
    }
}
