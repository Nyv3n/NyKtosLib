package dev.nyven.nyktos.core.functional.function;

/**
 * A function with two arguments that may throw a checked exception.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <R>  the type of the result
 * @param <X>  the exception it may throw; {@link RuntimeException} if none is checked
 * @see BiFunction
 */
@FunctionalInterface
public interface ThrowingBiFunction<T1, T2, R, X extends Exception> {

    /**
     * Computes the result.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @return the result
     * @throws X if the function fails with it
     */
    R apply(T1 t1, T2 t2) throws X;
}
