package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.Function;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collector;

/**
 * Creates sets.
 *
 * <p>The plain name gives a mutable set. <b>This differs from the JDK</b>, whose {@code Set.of} cannot be changed;
 * here that is {@code immutableOf}. The methods that end in {@code from} copy existing elements, so that
 * {@code of(set)} is a set that holds a set.
 *
 * <p>Equal elements are kept once: the first one stays.
 */
public final class Sets {

    private Sets() {
    }

    /**
     * Creates a mutable set from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new set
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> MutableSet<T> of(T... elements) {
        return new HashMutableSet<>(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Creates a mutable set with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new set
     */
    public static <T> MutableSet<T> from(Iterable<? extends T> elements) {
        return new HashMutableSet<>(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Creates an immutable set from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new set
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> ImmutableSet<T> immutableOf(T... elements) {
        return new HashImmutableSet<>(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Creates an immutable set with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new set
     */
    public static <T> ImmutableSet<T> immutableFrom(Iterable<? extends T> elements) {
        return new HashImmutableSet<>(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Creates a concurrent set from single elements.
     *
     * @param elements the elements, possibly none; the array is copied
     * @param <T>      the type of the elements
     * @return a new set
     */
    @SafeVarargs
    @SuppressWarnings("varargs") // the array is only copied
    public static <T> ConcurrentSet<T> concurrentOf(T... elements) {
        return concurrent(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Creates a concurrent set with the elements of something else, for example of a collection of the JDK.
     *
     * @param elements the elements to copy; read once
     * @param <T>      the type of the elements
     * @return a new set
     */
    public static <T> ConcurrentSet<T> concurrentFrom(Iterable<? extends T> elements) {
        return concurrent(Collections.hashed(Collections.copied(elements)));
    }

    /**
     * Collects a stream to a mutable set: {@code stream.collect(Sets.collector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, MutableSet<T>> collector() {
        return collector(HashMutableSet::new);
    }

    /**
     * Collects a stream to an immutable set: {@code stream.collect(Sets.immutableCollector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, ImmutableSet<T>> immutableCollector() {
        return collector(HashImmutableSet::new);
    }

    /**
     * Collects a stream to a concurrent set: {@code stream.collect(Sets.concurrentCollector())}.
     *
     * @param <T> the type of the elements
     * @return the collector
     */
    public static <T> Collector<T, ?, ConcurrentSet<T>> concurrentCollector() {
        return collector(Sets::concurrent);
    }

    private static <T> ConcurrentSet<T> concurrent(HashSet<T> elements) {
        ConcurrentHashMap.KeySetView<T, Boolean> copy = ConcurrentHashMap.newKeySet();
        copy.addAll(elements);
        return new HashConcurrentSet<>(copy);
    }

    private static <T, S extends Set<T>> Collector<T, ?, S> collector(Function<HashSet<T>, S> constructor) {
        return Collector.<T, HashSet<T>, S>of(
                HashSet::new,
                (elements, element) -> elements.add(Checks.checkParameterNotNull(element, "element")),
                (first, second) -> {
                    first.addAll(second);
                    return first;
                },
                constructor::apply);
    }
}
