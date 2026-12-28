package dev.nyven.nyktos.core.lazy;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.supplier.Supplier;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * A value that is computed on first use and can be reset, for example something derived from a config that is
 * reloaded.
 *
 * <pre>{@code
 * private final ResettableLazy<Prices> prices = ResettableLazy.of(() -> Prices.from(config.get()));
 * ...
 * void onReload() {
 *     prices.reset();
 * }
 * }</pre>
 *
 * <p>Between two resets it follows the rules of {@link Lazy}: for failures, for threads and for values that need
 * each other. The supplier is kept, because it is needed again.
 *
 * <p><b>Reset during a computation.</b> {@link #reset()} does not wait, so it can be called on the server thread.
 * The computation that is running goes on and returns its value to those who already wait for it, but that value is
 * not kept. If it fails, one of those who wait runs the supplier again and the others get its value, which is not kept
 * either. The first call of {@link #get()} after the reset starts a new computation. The supplier can therefore run
 * several times at the same time.
 *
 * <p>Only the computation since the last reset counts as the current one. If another thread resets the value while
 * the supplier runs, that supplier is no longer stopped from calling {@code reset()}, and its call of {@code get()}
 * is like one from outside: it returns the value since that reset and computes it if there is none.
 *
 * <p>A {@link Lazy} whose supplier reads this value keeps what it has computed when this one is reset. Two instances
 * are equal only if they are the same object.
 *
 * @param <T> the type of the value
 */
public final class ResettableLazy<T> implements Supplier<T> {

    private final Supplier<? extends T> supplier;

    /** Replaced by every reset. A computation that still runs stores its value in the old one. */
    private volatile Lazy<T> current;

    private ResettableLazy(Supplier<? extends T> supplier) {
        this.supplier = supplier;
        this.current = Lazy.of(supplier);
    }

    /**
     * Creates a value that is computed on first use and after every reset. The supplier is not called yet.
     *
     * @param supplier computes the value
     * @param <T>      the type of the value
     * @return the lazy value
     */
    public static <T> ResettableLazy<T> of(Supplier<? extends T> supplier) {
        return new ResettableLazy<>(Checks.checkParameterNotNull(supplier, "supplier"));
    }

    /**
     * Returns the value and computes it first if there is none since the last reset.
     *
     * @return the value; never one whose computation began before a reset that had finished when this call began
     * @throws IllegalStateException if the supplier calls it on the same thread during the current computation
     * @throws NullPointerException  if the supplier returns {@code null}
     */
    @Override
    public T get() {
        return current.get();
    }

    /**
     * Returns the value only if it is already there. Never computes it and never waits.
     *
     * @return the value; empty if it has not been computed since the last reset or is being computed right now
     */
    public Uncertain<T> peek() {
        return current.peek();
    }

    /**
     * Forgets the value, so that the next {@link #get()} computes it again. Never waits, also if the value is being
     * computed right now.
     *
     * @throws IllegalStateException if the supplier calls it on the same thread during the current computation,
     *                               because that could go on forever
     */
    public void reset() {
        if (current.computedByCurrentThread()) {
            throw new IllegalStateException("The supplier of a lazy value must not reset that value");
        }
        current = Lazy.of(supplier);
    }

    /**
     * Describes the state for logs. Never computes the value.
     *
     * @return {@code ResettableLazy[<value>]}, or {@code ResettableLazy.empty} if there is no value
     */
    @Override
    public String toString() {
        return peek().map(value -> "ResettableLazy[" + value + "]").orElse("ResettableLazy.empty");
    }
}
