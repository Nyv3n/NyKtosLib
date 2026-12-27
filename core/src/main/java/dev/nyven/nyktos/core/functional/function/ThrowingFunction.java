package dev.nyven.nyktos.core.functional.function;

/**
 * A function with one argument that may throw a checked exception.
 *
 * @param <T> the type of the argument
 * @param <R> the type of the result
 * @param <X> the exception it may throw; {@link RuntimeException} if none is checked
 * @see Function
 */
@FunctionalInterface
public interface ThrowingFunction<T, R, X extends Exception> {

    /**
     * Computes the result.
     *
     * @param t the argument
     * @return the result
     * @throws X if the function fails with it
     */
    R apply(T t) throws X;
}
