package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;

/**
 * A set that can be changed. Only a {@link ConcurrentSet} may be used by many threads.
 *
 * @param <T> the type of the elements
 * @see Sets#of(Object[])
 */
public sealed interface MutableSet<T> extends Set<T> permits ConcurrentSet, AbstractMutableSet {

    /**
     * Adds an element.
     *
     * @param element the element
     * @return whether it is new; false if an equal one was in the set already, which then stays
     */
    boolean add(T element);

    /**
     * Adds several elements.
     *
     * @param elements the elements
     * @return whether at least one of them is new
     */
    boolean addAll(Iterable<? extends T> elements);

    /**
     * Removes an element.
     *
     * @param element the element to remove
     * @return whether it was in the set
     */
    boolean remove(T element);

    /**
     * Removes every element that is in another collection.
     *
     * @param elements the elements to remove
     * @return whether something was removed
     */
    boolean removeAll(Iterable<? extends T> elements);

    /**
     * Removes every element that is not in another collection.
     *
     * @param elements the elements to keep
     * @return whether something was removed
     */
    boolean retainAll(Iterable<? extends T> elements);

    /**
     * Removes every element that passes a check.
     *
     * @param filter the check
     * @param <X>    the exception the check may throw
     * @return whether something was removed
     * @throws X                                         if {@code filter} throws it
     * @throws java.util.ConcurrentModificationException if {@code filter} changes this set, unless it is a
     *                                                   {@link ConcurrentSet}
     */
    <X extends Exception> boolean removeIf(ThrowingPredicate<? super T, X> filter) throws X;

    /**
     * Removes all elements.
     *
     * @return this set
     */
    MutableSet<T> clear();

    /**
     * Copies this set to a new one of the same kind: the copy of a {@link ConcurrentSet} is concurrent too.
     *
     * @return a set that shares nothing with this one but the elements
     */
    MutableSet<T> copy();

    @Override
    default <X extends Exception> MutableSet<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
        return new HashMutableSet<>(Collections.hashed(Collections.filtered(this, predicate)));
    }

    @Override
    default <R, X extends Exception> MutableList<R> map(ThrowingFunction<? super T, ? extends R, X> mapper) throws X {
        return new ArrayMutableList<>(Collections.mapped(this, mapper));
    }

    @Override
    default <R, X extends Exception> MutableList<R> flatMap(
            ThrowingFunction<? super T, ? extends Iterable<? extends R>, X> mapper) throws X {
        return new ArrayMutableList<>(Collections.flatMapped(this, mapper));
    }

    @Override
    default MutableList<T> sorted(Comparator<? super T> comparator) {
        return Lists.<T>from(this).sort(comparator);
    }

    @Override
    default <K, V, X extends Exception, Y extends Exception> MutableMap<K, V> toMap(
            ThrowingFunction<? super T, ? extends K, X> keyFunction,
            ThrowingFunction<? super T, ? extends V, Y> valueFunction) throws X, Y {
        return new HashMutableMap<>(Collections.associated(this, keyFunction, valueFunction));
    }

    @Override
    default <K, X extends Exception> MutableMap<K, Set<T>> groupBy(
            ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X {
        HashMap<K, ArrayList<T>> groups = Collections.grouped(this, keyFunction);
        return new HashMutableMap<>(groups).mapValues(group -> new HashMutableSet<>(new HashSet<>(group)));
    }

    @Override
    default MutableSet<T> union(Iterable<? extends T> elements) {
        MutableSet<T> all = mutable();
        all.addAll(elements);
        return all;
    }

    @Override
    default MutableSet<T> intersection(Iterable<? extends T> elements) {
        Set<T> others = Sets.immutableFrom(elements);
        return filter(others::contains);
    }

    @Override
    default MutableSet<T> difference(Iterable<? extends T> elements) {
        Set<T> others = Sets.immutableFrom(elements);
        return filter(element -> !others.contains(element));
    }
}
