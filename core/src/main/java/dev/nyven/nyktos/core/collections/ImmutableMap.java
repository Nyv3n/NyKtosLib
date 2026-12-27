package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;

/**
 * A map whose entries never change. Safe for many threads, and safe to hand out.
 *
 * <p>The iterator and {@link #java()} throw {@link UnsupportedOperationException} on a write.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 * @see Maps#immutableOf()
 */
public sealed interface ImmutableMap<K, V> extends Map<K, V> permits HashImmutableMap {

    @Override
    default <X extends Exception> ImmutableMap<K, V> filter(ThrowingBiPredicate<? super K, ? super V, X> predicate)
            throws X {
        return new HashImmutableMap<>(Collections.filteredEntries(this, predicate));
    }

    @Override
    default <R, X extends Exception> ImmutableMap<K, R> mapValues(ThrowingFunction<? super V, ? extends R, X> mapper)
            throws X {
        return new HashImmutableMap<>(Collections.mappedValues(this, mapper));
    }

    @Override
    default <R, X extends Exception> ImmutableList<R> map(
            ThrowingBiFunction<? super K, ? super V, ? extends R, X> mapper) throws X {
        Checks.checkParameterNotNull(mapper, "mapper");
        return new ArrayImmutableList<>(Collections.mapped(this, entry -> mapper.apply(entry.key(), entry.value())));
    }
}
