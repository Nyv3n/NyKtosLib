package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import java.util.Comparator;
import java.util.Random;

/**
 * A list for many threads, made for lists that are read far more often than written.
 *
 * <p>Every write copies the elements and takes effect in one step, also {@code addAll}, {@code sort} or
 * {@code removeIf}: a reader sees the list before or after it. Reading needs no lock. While the function of
 * {@code removeIf} or {@code replaceAll}, or the comparator of {@code sort}, runs, other writers wait. None of them
 * may write to this list; that throws a {@link java.util.ConcurrentModificationException} and changes nothing else.
 * Every write counts that stores or removes something, also if it is undone later or stores an equal element.
 *
 * <p>An iterator shows the elements at the time it was created and cannot remove any. The same is true for the
 * iterator of {@link #java()}. The list iterators and the {@code subList} of that view must not be used while
 * other threads write. The same is true for its methods that came with Java 21, {@code getFirst}, {@code getLast},
 * {@code removeFirst}, {@code removeLast} and {@code reversed}: they work in several steps. Use {@link #first()},
 * {@link #last()} and {@link #reversed()} of this list instead.
 *
 * @param <T> the type of the elements
 * @see Lists#concurrentOf(Object[])
 */
public sealed interface ConcurrentList<T> extends MutableList<T> permits CopyOnWriteList {

    @Override
    ConcurrentList<T> add(T element);

    @Override
    ConcurrentList<T> add(int index, T element);

    @Override
    ConcurrentList<T> addAll(Iterable<? extends T> elements);

    @Override
    ConcurrentList<T> addAll(int index, Iterable<? extends T> elements);

    @Override
    <X extends Exception> ConcurrentList<T> replaceAll(ThrowingFunction<? super T, ? extends T, X> function) throws X;

    /**
     * Sorts this list. Equal elements keep their order.
     *
     * @param comparator the order, for example {@link Comparator#naturalOrder()}
     * @return this list
     * @throws java.util.ConcurrentModificationException if {@code comparator} changes this list; nothing is sorted
     *                                                   then
     */
    @Override
    ConcurrentList<T> sort(Comparator<? super T> comparator);

    @Override
    ConcurrentList<T> reverse();

    @Override
    ConcurrentList<T> shuffle();

    @Override
    ConcurrentList<T> shuffle(Random random);

    @Override
    ConcurrentList<T> clear();

    @Override
    ConcurrentList<T> copy();
}
