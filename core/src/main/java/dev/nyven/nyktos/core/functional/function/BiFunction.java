package dev.nyven.nyktos.core.functional.function;

import dev.nyven.nyktos.core.Checks;

/**
 * A function with two arguments that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.BiFunction}, and to every method
 * that takes a {@link ThrowingBiFunction}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <R>  the type of the result
 */
@FunctionalInterface
public interface BiFunction<T1, T2, R>
        extends ThrowingBiFunction<T1, T2, R, RuntimeException>, java.util.function.BiFunction<T1, T2, R> {

    /**
     * Computes the result.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @return the result
     */
    @Override
    R apply(T1 t1, T2 t2);

    /**
     * Returns a function that passes the result of this one on to another one.
     *
     * @param after the function that is applied to the result of this one
     * @param <V>   the type of the final result
     * @return the combined function
     * @throws NullPointerException if {@code after} is {@code null}
     */
    @Override
    default <V> BiFunction<T1, T2, V> andThen(java.util.function.Function<? super R, ? extends V> after) {
        Checks.checkParameterNotNull(after, "after");
        return (t1, t2) -> after.apply(apply(t1, t2));
    }
}
