package dev.nyven.nyktos.core.functional.runnable;

/**
 * An action without arguments and result that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.lang.Runnable}, and to every method
 * that takes a {@link ThrowingRunnable}.
 *
 * <p>It has the name of a type in {@code java.lang}: without the import, the code compiles with that one.
 */
@FunctionalInterface
public interface Runnable extends ThrowingRunnable<RuntimeException>, java.lang.Runnable {

    /**
     * Runs the action.
     */
    @Override
    void run();
}
