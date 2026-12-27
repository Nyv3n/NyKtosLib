package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;

/**
 * A list whose elements never change. Safe for many threads, and safe to hand out.
 *
 * <p>The elements themselves can still change if their type allows it. The iterator and {@link #java()} throw
 * {@link UnsupportedOperationException} on a write.
 *
 * @param <T> the type of the elements
 * @see Lists#immutableOf(Object[])
 */
public sealed interface ImmutableList<T> extends List<T> permits ArrayImmutableList {

    @Override
    default <X extends Exception> ImmutableList<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
        return new ArrayImmutableList<>(Collections.filtered(this, predicate));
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
    default <K, X extends Exception> ImmutableMap<K, List<T>> groupBy(
            ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X {
        HashMap<K, ArrayList<T>> groups = Collections.grouped(this, keyFunction);
        return new HashImmutableMap<>(groups).mapValues(group -> new ArrayImmutableList<>(group.toArray()));
    }

    @Override
    default ImmutableList<T> reversed() {
        return Lists.<T>from(this).reverse().immutable();
    }

    @Override
    default ImmutableList<T> distinct() {
        MutableSet<T> seen = Sets.of();
        return filter(seen::add);
    }

    @Override
    default ImmutableList<T> take(int count) {
        Checks.checkParameterNotNegative(count, "count");
        Object[] elements = Collections.copied(this);
        return new ArrayImmutableList<>(Arrays.copyOf(elements, Math.min(count, elements.length)));
    }

    @Override
    default ImmutableList<T> skip(int count) {
        Checks.checkParameterNotNegative(count, "count");
        Object[] elements = Collections.copied(this);
        int start = Math.min(count, elements.length);
        return new ArrayImmutableList<>(Arrays.copyOfRange(elements, start, elements.length));
    }
}
