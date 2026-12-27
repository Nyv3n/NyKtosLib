package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * A map that can be changed. Only a {@link ConcurrentMap} may be used by many threads.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 * @see Maps#of()
 */
public sealed interface MutableMap<K, V> extends Map<K, V> permits ConcurrentMap, AbstractMutableMap {

    /**
     * Sets the value of a key.
     *
     * @param key   the key
     * @param value the new value
     * @return the old value, or an empty {@code Uncertain} if the key is new
     */
    Uncertain<V> put(K key, V value);

    /**
     * Sets the value of a key only if the key is missing.
     *
     * @param key   the key
     * @param value the new value
     * @return the value that was there and stays, or an empty {@code Uncertain} if the new one was stored
     */
    Uncertain<V> putIfAbsent(K key, V value);

    /**
     * Sets the values of several keys, for example of another map. Existing values are replaced.
     *
     * @param entries the entries; if a key is in it twice, the last one counts
     * @return this map
     */
    MutableMap<K, V> putAll(Iterable<? extends Map.Entry<? extends K, ? extends V>> entries);

    /**
     * Sets the value of a key only if the key has a value already.
     *
     * @param key   the key
     * @param value the new value
     * @return the old value, or an empty {@code Uncertain} if the key is missing and nothing changed
     */
    Uncertain<V> replace(K key, V value);

    /**
     * Sets the value of a key only if it has the expected value.
     *
     * @param key      the key
     * @param expected the value it must have now
     * @param value    the new value
     * @return whether it was replaced
     */
    boolean replace(K key, V expected, V value);

    /**
     * Removes a key and its value.
     *
     * @param key the key
     * @return the removed value, or an empty {@code Uncertain} if the key is missing
     */
    Uncertain<V> remove(K key);

    /**
     * Removes a key only if it has the expected value.
     *
     * @param key      the key
     * @param expected the value it must have now
     * @return whether it was removed
     */
    boolean remove(K key, V expected);

    /**
     * Returns the value of a key, and makes and stores it first if it is missing.
     *
     * @param key      the key
     * @param function makes the value; not called if there is one
     * @param <X>      the exception the function may throw
     * @return the value that the key has now
     * @throws X if {@code function} throws it; nothing is stored then
     */
    <X extends Exception> V computeIfAbsent(K key, ThrowingFunction<? super K, ? extends V, X> function) throws X;

    /**
     * Sets or removes the value of a key, depending on the current one.
     *
     * <pre>{@code
     * // Takes one item. The entry goes away with the last one.
     * stock.compute(item, (key, count) -> count.map(value -> value - 1).filter(value -> value > 0));
     * }</pre>
     *
     * @param key      the key
     * @param function gets the key and its value, which is empty if the key is missing, and returns the new
     *                 value; empty removes the entry
     * @param <X>      the exception the function may throw
     * @return the new value, or an empty {@code Uncertain} if there is none now
     * @throws X if {@code function} throws it; nothing changes then
     */
    <X extends Exception> Uncertain<V> compute(
            K key, ThrowingBiFunction<? super K, ? super Uncertain<V>, ? extends Uncertain<? extends V>, X> function)
            throws X;

    /**
     * Stores a value, or combines it with the one that is there: {@code counts.merge(word, 1, Integer::sum)}.
     *
     * @param key      the key
     * @param value    the value for a missing key, otherwise the second argument of {@code function}
     * @param function combines the current value with {@code value}
     * @param <X>      the exception the function may throw
     * @return the value that the key has now
     * @throws X if {@code function} throws it; nothing changes then
     */
    <X extends Exception> V merge(K key, V value, ThrowingBiFunction<? super V, ? super V, ? extends V, X> function)
            throws X;

    /**
     * Removes every entry that passes a check.
     *
     * @param filter the check for a key and its value
     * @param <X>    the exception the check may throw
     * @return whether something was removed
     * @throws X                                         if {@code filter} throws it
     * @throws java.util.ConcurrentModificationException if {@code filter} changes this map, unless it is a
     *                                                   {@link ConcurrentMap}
     */
    <X extends Exception> boolean removeIf(ThrowingBiPredicate<? super K, ? super V, X> filter) throws X;

    /**
     * Replaces every value with the result of a function.
     *
     * @param function returns the new value for a key and its old value
     * @param <X>      the exception the function may throw
     * @return this map
     * @throws X                                         if {@code function} throws it
     * @throws java.util.ConcurrentModificationException if {@code function} changes this map, unless it is a
     *                                                   {@link ConcurrentMap}
     */
    <X extends Exception> MutableMap<K, V> replaceAll(
            ThrowingBiFunction<? super K, ? super V, ? extends V, X> function) throws X;

    /**
     * Removes all entries.
     *
     * @return this map
     */
    MutableMap<K, V> clear();

    /**
     * Copies this map to a new one of the same kind: the copy of a {@link ConcurrentMap} is concurrent too.
     *
     * @return a map that shares nothing with this one but the keys and values
     */
    MutableMap<K, V> copy();

    @Override
    default <X extends Exception> MutableMap<K, V> filter(ThrowingBiPredicate<? super K, ? super V, X> predicate)
            throws X {
        return new HashMutableMap<>(Collections.filteredEntries(this, predicate));
    }

    @Override
    default <R, X extends Exception> MutableMap<K, R> mapValues(ThrowingFunction<? super V, ? extends R, X> mapper)
            throws X {
        return new HashMutableMap<>(Collections.mappedValues(this, mapper));
    }

    @Override
    default <R, X extends Exception> MutableList<R> map(ThrowingBiFunction<? super K, ? super V, ? extends R, X> mapper)
            throws X {
        Checks.checkParameterNotNull(mapper, "mapper");
        return new ArrayMutableList<>(Collections.mapped(this, entry -> mapper.apply(entry.key(), entry.value())));
    }
}
