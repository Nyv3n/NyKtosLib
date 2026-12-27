package dev.nyven.nyktos.core.functional.consumer;

/**
 * An action with three arguments and no result that may throw a checked exception.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 * @param <X>  the exception it may throw; {@link RuntimeException} if none is checked
 * @see TriConsumer
 */
@FunctionalInterface
public interface ThrowingTriConsumer<T1, T2, T3, X extends Exception> {

    /**
     * Runs the action.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     * @throws X if the action fails with it
     */
    void accept(T1 t1, T2 t2, T3 t3) throws X;
}
