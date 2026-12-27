package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * Elements in a fixed order that can be read by position.
 *
 * <p>This type only reads. It does not say whether the content can change: that depends on whether it is a
 * {@link MutableList} or an {@link ImmutableList}. A method that keeps the list calls {@link #immutable()}.
 *
 * <p>It is not a {@link java.util.List}, see {@link #java()}. {@link Lists} creates lists.
 *
 * @param <T> the type of the elements
 */
public sealed interface List<T> extends Collection<T> permits MutableList, ImmutableList, AbstractList {

    /**
     * Returns the element at a position.
     *
     * @param index the position, starting at 0
     * @return the element
     * @throws IndexOutOfBoundsException if there is no such position
     */
    T get(int index);

    /**
     * Returns the first element.
     *
     * @return the element, or an empty {@code Uncertain} if the list is empty
     */
    default Uncertain<T> first() {
        return isEmpty() ? Uncertain.empty() : Uncertain.of(get(0));
    }

    /**
     * Returns the last element.
     *
     * @return the element, or an empty {@code Uncertain} if the list is empty
     */
    default Uncertain<T> last() {
        return isEmpty() ? Uncertain.empty() : Uncertain.of(get(size() - 1));
    }

    /**
     * Returns the first position of an element.
     *
     * @param element the element to look for
     * @return the position, or -1 if it is not in the list
     */
    int indexOf(T element);

    /**
     * Returns the last position of an element.
     *
     * @param element the element to look for
     * @return the position, or -1 if it is not in the list
     */
    int lastIndexOf(T element);

    @Override
    <X extends Exception> List<T> filter(ThrowingPredicate<? super T, X> predicate) throws X;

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
    <K, X extends Exception> Map<K, List<T>> groupBy(ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X;

    /**
     * Makes a list with the elements in the opposite order.
     *
     * @return a new list
     * @see MutableList#reverse()
     */
    List<T> reversed();

    /**
     * Makes a list without repeated elements. The first one of equal elements stays.
     *
     * @return a new list
     */
    List<T> distinct();

    /**
     * Makes a list of the first elements.
     *
     * @param count how many; if the list is shorter, it takes all
     * @return a new list
     * @throws IllegalArgumentException if {@code count} is negative
     */
    List<T> take(int count);

    /**
     * Makes a list without the first elements.
     *
     * @param count how many to leave out; if the list is shorter, the new one is empty
     * @return a new list
     * @throws IllegalArgumentException if {@code count} is negative
     */
    List<T> skip(int count);

    /**
     * Copies the elements to a new mutable list.
     *
     * @return a list that shares nothing with this one but the elements
     */
    default MutableList<T> mutable() {
        return Lists.from(this);
    }

    /**
     * Returns the elements as an immutable list, for example to give them to others.
     *
     * @return a copy, or this list itself if it is immutable already
     */
    default ImmutableList<T> immutable() {
        return Lists.immutableFrom(this);
    }

    /**
     * Copies the elements to a new list for many threads.
     *
     * @return a list that shares nothing with this one but the elements
     */
    default ConcurrentList<T> concurrent() {
        return Lists.concurrentFrom(this);
    }

    /**
     * Returns the elements as a list of the JDK, for foreign code.
     *
     * <p>It is a view and not a copy: both sides see every change. It can be written to if this list can, and it
     * rejects {@code null} like this list.
     *
     * @return the view
     */
    @Override
    java.util.List<T> java();
}
