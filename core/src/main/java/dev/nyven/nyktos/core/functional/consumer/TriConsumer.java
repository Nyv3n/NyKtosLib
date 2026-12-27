package dev.nyven.nyktos.core.functional.consumer;

/**
 * An action with three arguments and no result that throws no checked exception.
 *
 * <p>It can be passed to every method that takes a {@link ThrowingTriConsumer}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 */
@FunctionalInterface
public interface TriConsumer<T1, T2, T3> extends ThrowingTriConsumer<T1, T2, T3, RuntimeException> {

    /**
     * Runs the action.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     */
    @Override
    void accept(T1 t1, T2 t2, T3 t3);
}
