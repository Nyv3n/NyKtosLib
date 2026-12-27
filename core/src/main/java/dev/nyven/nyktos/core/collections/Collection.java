package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.Comparator;
import java.util.Iterator;
import java.util.StringJoiner;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

/**
 * What lists and sets have in common, for methods that only read and accept both.
 *
 * <p>For an action per element that throws a checked exception, use a {@code for} loop:
 * {@link Iterable#forEach} takes a function of the JDK.
 *
 * @param <T> the type of the elements
 */
public sealed interface Collection<T> extends Iterable<T> permits List, Set {

    /**
     * Returns the number of elements.
     *
     * @return the number, 0 if empty
     */
    int size();

    /**
     * Checks whether there are no elements.
     *
     * @return whether the size is 0
     */
    default boolean isEmpty() {
        return size() == 0;
    }

    /**
     * Checks whether an element is in the collection.
     *
     * @param element the element to look for
     * @return whether an equal element is in it
     */
    boolean contains(T element);

    /**
     * Checks whether several elements are all in the collection.
     *
     * @param elements the elements to look for
     * @return whether each of them is in it; true if there are none to look for
     */
    default boolean containsAll(Iterable<? extends T> elements) {
        return Lists.<T>immutableFrom(elements).all(this::contains);
    }

    /**
     * Finds an element that passes a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return the first match in the order of iteration, or an empty {@code Uncertain}
     * @throws X if {@code predicate} throws it
     */
    default <X extends Exception> Uncertain<T> find(ThrowingPredicate<? super T, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        for (T element : this) {
            if (predicate.test(element)) {
                return Uncertain.of(element);
            }
        }
        return Uncertain.empty();
    }

    /**
     * Checks whether at least one element passes a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return whether one passes; false if there are no elements
     * @throws X if {@code predicate} throws it
     */
    default <X extends Exception> boolean any(ThrowingPredicate<? super T, X> predicate) throws X {
        return find(predicate).present();
    }

    /**
     * Checks whether every element passes a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return whether all pass; true if there are no elements
     * @throws X if {@code predicate} throws it
     */
    default <X extends Exception> boolean all(ThrowingPredicate<? super T, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        for (T element : this) {
            if (!predicate.test(element)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Checks whether no element passes a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return whether none passes; true if there are no elements
     * @throws X if {@code predicate} throws it
     */
    default <X extends Exception> boolean none(ThrowingPredicate<? super T, X> predicate) throws X {
        return find(predicate).absent();
    }

    /**
     * Counts the elements that pass a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return how many pass
     * @throws X if {@code predicate} throws it
     */
    default <X extends Exception> int count(ThrowingPredicate<? super T, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        int count = 0;
        for (T element : this) {
            if (predicate.test(element)) {
                count++;
            }
        }
        return count;
    }

    /**
     * Finds the smallest element.
     *
     * @param comparator the order
     * @return the first of the smallest elements, or an empty {@code Uncertain} if there are no elements
     */
    default Uncertain<T> min(Comparator<? super T> comparator) {
        Checks.checkParameterNotNull(comparator, "comparator");
        Iterator<T> elements = iterator();
        if (!elements.hasNext()) {
            return Uncertain.empty();
        }
        T smallest = elements.next();
        while (elements.hasNext()) {
            T element = elements.next();
            if (comparator.compare(element, smallest) < 0) {
                smallest = element;
            }
        }
        return Uncertain.of(smallest);
    }

    /**
     * Finds the largest element.
     *
     * @param comparator the order
     * @return the first of the largest elements, or an empty {@code Uncertain} if there are no elements
     */
    default Uncertain<T> max(Comparator<? super T> comparator) {
        Checks.checkParameterNotNull(comparator, "comparator");
        return min((a, b) -> comparator.compare(b, a));
    }

    /**
     * Combines all elements into one value, for example a sum: {@code prices.fold(0, Integer::sum)}.
     *
     * @param start    the value to start with, and the result if there are no elements
     * @param function combines the value so far with the next element
     * @param <R>      the type of the value
     * @param <X>      the exception the function may throw
     * @return the last value
     * @throws X if {@code function} throws it
     */
    default <R, X extends Exception> R fold(R start, ThrowingBiFunction<? super R, ? super T, ? extends R, X> function)
            throws X {
        Checks.checkParameterNotNull(start, "start");
        Checks.checkParameterNotNull(function, "function");
        R value = start;
        for (T element : this) {
            value = Checks.checkReturnedNotNull(function.apply(value, element), "function");
        }
        return value;
    }

    /**
     * Joins the elements as text, for example to {@code a, b, c}.
     *
     * @param separator the text between two elements
     * @return the text, empty if there are no elements
     */
    default String join(String separator) {
        Checks.checkParameterNotNull(separator, "separator");
        StringJoiner text = new StringJoiner(separator);
        for (T element : this) {
            text.add(String.valueOf(element));
        }
        return text.toString();
    }

    /**
     * Makes a collection of the elements that pass a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return a new collection of the same sort, list or set
     * @throws X if {@code predicate} throws it
     */
    <X extends Exception> Collection<T> filter(ThrowingPredicate<? super T, X> predicate) throws X;

    /**
     * Converts every element.
     *
     * <p>The result of a set is a list too, so that equal results do not vanish. For a set, use
     * {@link Sets#from(Iterable)} on it.
     *
     * @param mapper converts one element
     * @param <R>    the type of the new elements
     * @param <X>    the exception the function may throw
     * @return a new list with one element for each of this collection
     * @throws X if {@code mapper} throws it
     */
    <R, X extends Exception> List<R> map(ThrowingFunction<? super T, ? extends R, X> mapper) throws X;

    /**
     * Converts every element to any number of new ones and puts them all in one list.
     *
     * @param mapper returns the new elements for one element, possibly none
     * @param <R>    the type of the new elements
     * @param <X>    the exception the function may throw
     * @return a new list
     * @throws X if {@code mapper} throws it
     */
    <R, X extends Exception> List<R> flatMap(
            ThrowingFunction<? super T, ? extends Iterable<? extends R>, X> mapper) throws X;

    /**
     * Makes a sorted list of the elements. Equal elements keep their order.
     *
     * @param comparator the order, for example {@link Comparator#naturalOrder()}
     * @return a new list
     */
    List<T> sorted(Comparator<? super T> comparator);

    /**
     * Makes a map with one entry per element.
     *
     * @param keyFunction   returns the key for an element
     * @param valueFunction returns the value for an element
     * @param <K>           the type of the keys
     * @param <V>           the type of the values
     * @param <X>           the exception the first function may throw
     * @param <Y>           the exception the second function may throw
     * @return a new map
     * @throws X                        if {@code keyFunction} throws it
     * @throws Y                        if {@code valueFunction} throws it
     * @throws IllegalArgumentException if two elements have the same key
     * @see List#groupBy
     * @see Set#groupBy
     */
    <K, V, X extends Exception, Y extends Exception> Map<K, V> toMap(
            ThrowingFunction<? super T, ? extends K, X> keyFunction,
            ThrowingFunction<? super T, ? extends V, Y> valueFunction) throws X, Y;

    /**
     * Returns an iterator over the elements. Only the one of a mutable type can remove elements, but not
     * that of a {@link ConcurrentList}.
     *
     * @return a new iterator
     */
    @Override
    Iterator<T> iterator();

    /**
     * Returns a stream of the elements, for lazy work and for the methods of the JDK.
     *
     * @return a sequential stream
     */
    default Stream<T> stream() {
        return StreamSupport.stream(spliterator(), false);
    }

    /**
     * Returns the elements as a collection of the JDK, for foreign code.
     *
     * <p>It is a view and not a copy: both sides see every change. It can be written to if this collection can,
     * and it rejects {@code null} like this collection.
     *
     * @return the view
     */
    java.util.Collection<T> java();
}
