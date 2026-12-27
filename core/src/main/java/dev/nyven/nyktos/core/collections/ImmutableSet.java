package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;

/**
 * A set whose elements never change. Safe for many threads, and safe to hand out.
 *
 * <p>The iterator and {@link #java()} throw {@link UnsupportedOperationException} on a write.
 *
 * @param <T> the type of the elements
 * @see Sets#immutableOf(Object[])
 */
public sealed interface ImmutableSet<T> extends Set<T> permits HashImmutableSet {

    @Override
    default <X extends Exception> ImmutableSet<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
        return new HashImmutableSet<>(Collections.hashed(Collections.filtered(this, predicate)));
    }

    @Override
    default <R, X extends Exception> ImmutableList<R> map(ThrowingFunction<? super T, ? extends R, X> mapper) throws X {
        return new ArrayImmutableList<>(Collections.mapped(this, mapper));
    }

    @Override
    default <R, X extends Exception> ImmutableList<R> flatMap(
            ThrowingFunction<? super T, ? extends Iterable<? extends R>, X> mapper) throws X {
        return new ArrayImmutableList<>(Collections.flatMapped(this, mapper));
    }

    @Override
    default ImmutableList<T> sorted(Comparator<? super T> comparator) {
        return Lists.<T>from(this).sort(comparator).immutable();
    }

    @Override
    default <K, V, X extends Exception, Y extends Exception> ImmutableMap<K, V> toMap(
            ThrowingFunction<? super T, ? extends K, X> keyFunction,
            ThrowingFunction<? super T, ? extends V, Y> valueFunction) throws X, Y {
        return new HashImmutableMap<>(Collections.associated(this, keyFunction, valueFunction));
    }

    @Override
    default <K, X extends Exception> ImmutableMap<K, Set<T>> groupBy(
            ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X {
        HashMap<K, ArrayList<T>> groups = Collections.grouped(this, keyFunction);
        return new HashImmutableMap<>(groups).mapValues(group -> new HashImmutableSet<>(new HashSet<>(group)));
    }

    @Override
    default ImmutableSet<T> union(Iterable<? extends T> elements) {
        MutableSet<T> all = mutable();
        all.addAll(elements);
        return all.immutable();
    }

    @Override
    default ImmutableSet<T> intersection(Iterable<? extends T> elements) {
        Set<T> others = Sets.immutableFrom(elements);
        return filter(others::contains);
    }

    @Override
    default ImmutableSet<T> difference(Iterable<? extends T> elements) {
        Set<T> others = Sets.immutableFrom(elements);
        return filter(element -> !others.contains(element));
    }
}
