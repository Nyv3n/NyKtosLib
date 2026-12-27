package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;

/**
 * A map for many threads.
 *
 * <p>A method for one key takes effect in one step: two threads that call {@code merge(name, 1, Integer::sum)}
 * never lose a count. While the function of {@code compute}, {@code computeIfAbsent} or {@code merge} runs, other
 * writers of this key wait. It must be short and must not use this map.
 *
 * <p>A method for many entries works entry by entry: others can see a part of its changes, and if its function
 * throws, the changes made before stay. {@code removeIf} removes an entry only if it still has the value that was
 * checked. The function of {@code replaceAll} may run again for an entry that is changed meanwhile, and an entry
 * that is removed meanwhile stays removed.
 *
 * <p>An iterator, and every method that copies the entries, may or may not show changes that are made while it
 * runs. None of them throws a {@link java.util.ConcurrentModificationException}. If a key is removed and added
 * again meanwhile, an iterator can return it twice, and {@code values()} and {@code entries()} can hold it twice. A
 * new map, for example of {@code copy()} or {@code filter}, has it once, with the last value that was put in.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 * @see Maps#concurrentOf()
 */
public sealed interface ConcurrentMap<K, V> extends MutableMap<K, V> permits HashConcurrentMap {

    @Override
    ConcurrentMap<K, V> putAll(Iterable<? extends Map.Entry<? extends K, ? extends V>> entries);

    @Override
    <X extends Exception> ConcurrentMap<K, V> replaceAll(
            ThrowingBiFunction<? super K, ? super V, ? extends V, X> function) throws X;

    @Override
    ConcurrentMap<K, V> clear();

    @Override
    ConcurrentMap<K, V> copy();

    @Override
    java.util.concurrent.ConcurrentMap<K, V> java();
}
