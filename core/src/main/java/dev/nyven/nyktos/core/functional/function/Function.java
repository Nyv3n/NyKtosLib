package dev.nyven.nyktos.core.functional.function;

import dev.nyven.nyktos.core.Checks;

/**
 * A function with one argument that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.Function}, and to every method
 * that takes a {@link ThrowingFunction}.
 *
 * @param <T> the type of the argument
 * @param <R> the type of the result
 */
@FunctionalInterface
public interface Function<T, R>
        extends ThrowingFunction<T, R, RuntimeException>, java.util.function.Function<T, R> {

    /**
     * Computes the result.
     *
     * @param t the argument
     * @return the result
     */
    @Override
    R apply(T t);

    /**
     * Returns a function that passes the result of this one on to another one.
     *
     * @param after the function that is applied to the result of this one
     * @param <V>   the type of the final result
     * @return the combined function
     * @throws NullPointerException if {@code after} is {@code null}
     */
    @Override
    default <V> Function<T, V> andThen(java.util.function.Function<? super R, ? extends V> after) {
        Checks.checkParameterNotNull(after, "after");
        return t -> after.apply(apply(t));
    }

    /**
     * Returns a function that applies another one first and passes its result to this one.
     *
     * @param before the function that is applied first
     * @param <V>    the type of the argument of the combined function
     * @return the combined function
     * @throws NullPointerException if {@code before} is {@code null}
     */
    @Override
    default <V> Function<V, R> compose(java.util.function.Function<? super V, ? extends T> before) {
        Checks.checkParameterNotNull(before, "before");
        return v -> apply(before.apply(v));
    }

    /**
     * Returns a function that gives back its argument unchanged.
     *
     * @param <T> the type of the argument and the result
     * @return the function
     */
    static <T> Function<T, T> identity() {
        return t -> t;
    }
}
