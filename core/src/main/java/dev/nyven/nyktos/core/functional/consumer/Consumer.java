package dev.nyven.nyktos.core.functional.consumer;

import dev.nyven.nyktos.core.Checks;

/**
 * An action with one argument and no result that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.Consumer}, and to every method
 * that takes a {@link ThrowingConsumer}.
 *
 * @param <T> the type of the argument
 */
@FunctionalInterface
public interface Consumer<T> extends ThrowingConsumer<T, RuntimeException>, java.util.function.Consumer<T> {

    /**
     * Runs the action.
     *
     * @param t the argument
     */
    @Override
    void accept(T t);

    /**
     * Returns a consumer that runs this one and then another one with the same argument. If this one throws,
     * the other one is not called.
     *
     * @param after the consumer that runs second
     * @return the combined consumer
     * @throws NullPointerException if {@code after} is {@code null}
     */
    @Override
    default Consumer<T> andThen(java.util.function.Consumer<? super T> after) {
        Checks.checkParameterNotNull(after, "after");
        return t -> {
            accept(t);
            after.accept(t);
        };
    }
}
