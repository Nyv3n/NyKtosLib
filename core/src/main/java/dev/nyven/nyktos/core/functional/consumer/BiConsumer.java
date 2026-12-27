package dev.nyven.nyktos.core.functional.consumer;

import dev.nyven.nyktos.core.Checks;

/**
 * An action with two arguments and no result that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.BiConsumer}, and to every method
 * that takes a {@link ThrowingBiConsumer}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 */
@FunctionalInterface
public interface BiConsumer<T1, T2>
        extends ThrowingBiConsumer<T1, T2, RuntimeException>, java.util.function.BiConsumer<T1, T2> {

    /**
     * Runs the action.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     */
    @Override
    void accept(T1 t1, T2 t2);

    /**
     * Returns a consumer that runs this one and then another one with the same arguments. If this one throws,
     * the other one is not called.
     *
     * @param after the consumer that runs second
     * @return the combined consumer
     * @throws NullPointerException if {@code after} is {@code null}
     */
    @Override
    default BiConsumer<T1, T2> andThen(java.util.function.BiConsumer<? super T1, ? super T2> after) {
        Checks.checkParameterNotNull(after, "after");
        return (t1, t2) -> {
            accept(t1, t2);
            after.accept(t1, t2);
        };
    }
}
