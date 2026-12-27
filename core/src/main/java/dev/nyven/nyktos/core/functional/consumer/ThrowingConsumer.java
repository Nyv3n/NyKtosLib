package dev.nyven.nyktos.core.functional.consumer;

/**
 * An action with one argument and no result that may throw a checked exception.
 *
 * @param <T> the type of the argument
 * @param <X> the exception it may throw; {@link RuntimeException} if none is checked
 * @see Consumer
 */
@FunctionalInterface
public interface ThrowingConsumer<T, X extends Exception> {

    /**
     * Runs the action.
     *
     * @param t the argument
     * @throws X if the action fails with it
     */
    void accept(T t) throws X;
}
