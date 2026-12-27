package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.Function;
import java.util.ArrayList;
import java.util.stream.Collector;

/**
 * Creates lists.
 *
 * <p>The plain name gives a mutable list. <b>This differs from the JDK</b>, whose {@code List.of} cannot be changed;
 * here that is {@code immutableOf}. The methods that end in {@code from} copy existing elements, so that
 * {@code of(list)} is a list that holds a list.
 */
public final class Lists {

    private Lists() {
    }

    /**
     * Creates a mutable list from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new list
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> MutableList<T> of(T... elements) {
        return new ArrayMutableList<>(Collections.copied(elements));
    }

    /**
     * Creates a mutable list with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new list
     * @throws NullPointerException if {@code elements} or one of them is {@code null}; for an element the message is
     *                              {@code Parameter 'elements[<index>]' must not be null}
     */
    public static <T> MutableList<T> from(Iterable<? extends T> elements) {
        return new ArrayMutableList<>(Collections.copied(elements));
    }

    /**
     * Creates an immutable list from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new list
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> ImmutableList<T> immutableOf(T... elements) {
        return new ArrayImmutableList<>(Collections.copied(elements));
    }

    /**
     * Creates an immutable list with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new list
     * @throws NullPointerException if {@code elements} or one of them is {@code null}; for an element the message is
     *                              {@code Parameter 'elements[<index>]' must not be null}
     */
    public static <T> ImmutableList<T> immutableFrom(Iterable<? extends T> elements) {
        return new ArrayImmutableList<>(Collections.copied(elements));
    }

    /**
     * Creates a concurrent list from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new list
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> ConcurrentList<T> concurrentOf(T... elements) {
        return new CopyOnWriteList<>(Collections.copied(elements));
    }

    /**
     * Creates a concurrent list with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new list
     * @throws NullPointerException if {@code elements} or one of them is {@code null}; for an element the message is
     *                              {@code Parameter 'elements[<index>]' must not be null}
     */
    public static <T> ConcurrentList<T> concurrentFrom(Iterable<? extends T> elements) {
        return new CopyOnWriteList<>(Collections.copied(elements));
    }

    /**
     * Collects a stream to a mutable list: {@code stream.collect(Lists.collector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, MutableList<T>> collector() {
        return collector(ArrayMutableList::new);
    }

    /**
     * Collects a stream to an immutable list: {@code stream.collect(Lists.immutableCollector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, ImmutableList<T>> immutableCollector() {
        return collector(ArrayImmutableList::new);
    }

    /**
     * Collects a stream to a concurrent list: {@code stream.collect(Lists.concurrentCollector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, ConcurrentList<T>> concurrentCollector() {
        return collector(CopyOnWriteList::new);
    }

    private static <T, L extends List<T>> Collector<T, ?, L> collector(Function<Object[], L> constructor) {
        return Collector.<T, ArrayList<T>, L>of(
                ArrayList::new,
                (elements, element) -> elements.add(Checks.checkParameterNotNull(element, "element")),
                (first, second) -> {
                    first.addAll(second);
                    return first;
                },
                elements -> constructor.apply(elements.toArray()));
    }
}
