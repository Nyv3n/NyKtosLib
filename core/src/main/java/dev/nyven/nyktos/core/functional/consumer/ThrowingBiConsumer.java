package dev.nyven.nyktos.core.functional.consumer;

/**
 * An action with two arguments and no result that may throw a checked exception.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <X>  the exception it may throw; {@link RuntimeException} if none is checked
 * @see BiConsumer
 */
@FunctionalInterface
public interface ThrowingBiConsumer<T1, T2, X extends Exception> {

    /**
     * Runs the action.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @throws X if the action fails with it
     */
    void accept(T1 t1, T2 t2) throws X;
}
