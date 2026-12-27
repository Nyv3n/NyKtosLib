package dev.nyven.nyktos.core.functional.runnable;

/**
 * An action without arguments and result that may throw a checked exception.
 *
 * @param <X> the exception it may throw; {@link RuntimeException} if none is checked
 * @see Runnable
 */
@FunctionalInterface
public interface ThrowingRunnable<X extends Exception> {

    /**
     * Runs the action.
     *
     * @throws X if the action fails with it
     */
    void run() throws X;
}
