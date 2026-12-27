package dev.nyven.nyktos.core.functional.function;

/**
 * A function with three arguments that throws no checked exception.
 *
 * <p>It can be passed to every method that takes a {@link ThrowingTriFunction}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 * @param <R>  the type of the result
 */
@FunctionalInterface
public interface TriFunction<T1, T2, T3, R> extends ThrowingTriFunction<T1, T2, T3, R, RuntimeException> {

    /**
     * Computes the result.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     * @return the result
     */
    @Override
    R apply(T1 t1, T2 t2, T3 t3);
}
