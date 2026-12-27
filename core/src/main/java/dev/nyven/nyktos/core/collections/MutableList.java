package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Random;

/**
 * A list that can be changed. Only a {@link ConcurrentList} may be used by many threads.
 *
 * <p>Removing by position is {@link #removeAt(int)} and removing by element is {@link #remove(Object)}, so that
 * {@code remove(1)} on numbers cannot mean the wrong one.
 *
 * <p>{@code sort}, {@code reverse} and {@code shuffle} change this list; {@code sorted} and {@code reversed}
 * make a new one.
 *
 * @param <T> the type of the elements
 * @see Lists#of(Object[])
 */
public sealed interface MutableList<T> extends List<T> permits ConcurrentList, ArrayMutableList {

    /**
     * Adds an element at the end.
     *
     * @param element the new element
     * @return this list
     */
    MutableList<T> add(T element);

    /**
     * Inserts an element. The one at this position and all behind it move back.
     *
     * @param index   the position of the new element, at most the size of the list
     * @param element the new element
     * @return this list
     * @throws IndexOutOfBoundsException if there is no such position
     */
    MutableList<T> add(int index, T element);

    /**
     * Adds several elements at the end.
     *
     * @param elements the new elements
     * @return this list
     */
    MutableList<T> addAll(Iterable<? extends T> elements);

    /**
     * Inserts several elements. The one at this position and all behind it move back.
     *
     * @param index    the position of the first new element, at most the size of the list
     * @param elements the new elements
     * @return this list
     * @throws IndexOutOfBoundsException if there is no such position
     */
    MutableList<T> addAll(int index, Iterable<? extends T> elements);

    /**
     * Replaces the element at a position.
     *
     * @param index   the position, starting at 0
     * @param element the new element
     * @return the element that was there
     * @throws IndexOutOfBoundsException if there is no such position
     */
    T set(int index, T element);

    /**
     * Removes the element at a position.
     *
     * @param index the position, starting at 0
     * @return the removed element
     * @throws IndexOutOfBoundsException if there is no such position
     */
    T removeAt(int index);

    /**
     * Removes the first element that equals the given one.
     *
     * @param element the element to remove
     * @return whether it was in the list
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
     * @throws X                                         if {@code filter} throws it; nothing is removed then
     * @throws java.util.ConcurrentModificationException if {@code filter} changes this list; nothing is removed
     *                                                   then
     */
    <X extends Exception> boolean removeIf(ThrowingPredicate<? super T, X> filter) throws X;

    /**
     * Replaces every element with the result of a function.
     *
     * @param function returns the new element for an old one
     * @param <X>      the exception the function may throw
     * @return this list
     * @throws X                                         if {@code function} throws it; nothing is replaced then
     * @throws java.util.ConcurrentModificationException if {@code function} changes this list; nothing is
     *                                                   replaced then
     */
    <X extends Exception> MutableList<T> replaceAll(ThrowingFunction<? super T, ? extends T, X> function) throws X;

    /**
     * Sorts this list. Equal elements keep their order.
     *
     * @param comparator the order, for example {@link Comparator#naturalOrder()}
     * @return this list
     */
    MutableList<T> sort(Comparator<? super T> comparator);

    /**
     * Turns the order of this list around.
     *
     * @return this list
     */
    MutableList<T> reverse();

    /**
     * Puts this list in a random order.
     *
     * @return this list
     */
    MutableList<T> shuffle();

    /**
     * Puts this list in a random order that can be repeated: the same seed gives the same order for the same
     * kind of list with the same content.
     *
     * @param random the source of the randomness
     * @return this list
     */
    MutableList<T> shuffle(Random random);

    /**
     * Removes all elements.
     *
     * @return this list
     */
    MutableList<T> clear();

    /**
     * Copies this list to a new one of the same kind: the copy of a {@link ConcurrentList} is concurrent too.
     *
     * @return a list that shares nothing with this one but the elements
     */
    MutableList<T> copy();

    @Override
    default <X extends Exception> MutableList<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
        return new ArrayMutableList<>(Collections.filtered(this, predicate));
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
    default <K, X extends Exception> MutableMap<K, List<T>> groupBy(
            ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X {
        HashMap<K, ArrayList<T>> groups = Collections.grouped(this, keyFunction);
        return new HashMutableMap<>(groups).mapValues(group -> new ArrayMutableList<>(group.toArray()));
    }

    @Override
    default MutableList<T> reversed() {
        return Lists.<T>from(this).reverse();
    }

    @Override
    default MutableList<T> distinct() {
        MutableSet<T> seen = Sets.of();
        return filter(seen::add);
    }

    @Override
    default MutableList<T> take(int count) {
        Checks.checkParameterNotNegative(count, "count");
        Object[] elements = Collections.copied(this);
        return new ArrayMutableList<>(Arrays.copyOf(elements, Math.min(count, elements.length)));
    }

    @Override
    default MutableList<T> skip(int count) {
        Checks.checkParameterNotNegative(count, "count");
        Object[] elements = Collections.copied(this);
        int start = Math.min(count, elements.length);
        return new ArrayMutableList<>(Arrays.copyOfRange(elements, start, elements.length));
    }
}
