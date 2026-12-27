package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;

/**
 * Elements without repetition and without a defined order.
 *
 * <p>This type only reads. It does not say whether the content can change: that depends on whether it is a
 * {@link MutableSet} or an {@link ImmutableSet}. A method that keeps the set calls {@link #immutable()}.
 *
 * <p>It is not a {@link java.util.Set}, see {@link #java()}. {@link Sets} creates sets.
 *
 * @param <T> the type of the elements
 */
public sealed interface Set<T> extends Collection<T> permits MutableSet, ImmutableSet, AbstractSet {

    @Override
    <X extends Exception> Set<T> filter(ThrowingPredicate<? super T, X> predicate) throws X;

    /**
     * Sorts the elements into groups that have the same key, for example players by their team.
     *
     * @param keyFunction returns the key for an element
     * @param <K>         the type of the keys
     * @param <X>         the exception the function may throw
     * @return a new map from each key to its elements; the groups are of the same kind as the map, mutable or
     *         immutable, even though their type does not say so
     * @throws X if {@code keyFunction} throws it
     */
    <K, X extends Exception> Map<K, Set<T>> groupBy(ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X;

    /**
     * Makes a set of the elements that are in this one, in the other one or in both. Of two equal elements, the one
     * of this set stays.
     *
     * @param elements the other elements
     * @return a new set
     */
    Set<T> union(Iterable<? extends T> elements);

    /**
     * Makes a set of the elements that are in both.
     *
     * @param elements the other elements
     * @return a new set
     */
    Set<T> intersection(Iterable<? extends T> elements);

    /**
     * Makes a set of the elements that are in this one but not in the other one.
     *
     * @param elements the other elements
     * @return a new set
     */
    Set<T> difference(Iterable<? extends T> elements);

    /**
     * Copies the elements to a new mutable set.
     *
     * @return a set that shares nothing with this one but the elements
     */
    default MutableSet<T> mutable() {
        return Sets.from(this);
    }

    /**
     * Returns the elements as an immutable set, for example to give them to others.
     *
     * @return a copy, or this set itself if it is immutable already
     */
    default ImmutableSet<T> immutable() {
        return Sets.immutableFrom(this);
    }

    /**
     * Copies the elements to a new set for many threads.
     *
     * @return a set that shares nothing with this one but the elements
     */
    default ConcurrentSet<T> concurrent() {
        return Sets.concurrentFrom(this);
    }

    /**
     * Returns the elements as a set of the JDK, for foreign code.
     *
     * <p>It is a view and not a copy: both sides see every change. It can be written to if this set can, and it
     * rejects {@code null} like this set. The view of a {@link ConcurrentSet} never stores {@code null} either,
     * but {@code containsAll}, {@code removeAll} and {@code retainAll} may miss one in their argument.
     *
     * @return the view
     */
    @Override
    java.util.Set<T> java();
}
