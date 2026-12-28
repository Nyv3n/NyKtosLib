package dev.nyven.nyktos.core.lazy;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.Function;
import dev.nyven.nyktos.core.functional.supplier.Supplier;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.concurrent.locks.ReentrantLock;
import org.jetbrains.annotations.Nullable;

/**
 * A value that is computed on first use and never changes afterwards, for example a reflection lookup.
 *
 * <pre>{@code
 * private final Lazy<Pattern> pattern = Lazy.of(() -> Pattern.compile(text));
 * ...
 * pattern.get().matcher(line);
 * }</pre>
 *
 * <p><b>Failure.</b> If the supplier throws or returns {@code null}, nothing is stored: the caller of
 * {@link #get()} gets the exception, and the next call runs the supplier again. A thread that was waiting does not
 * get the exception but runs the supplier itself. A failure that is expected is a value, {@code Lazy<Result<T>>},
 * and is kept like any other. If it should be tried again, use a {@link ResettableLazy}.
 *
 * <p><b>Threads.</b> The supplier runs on the thread that asks first, never on two threads at once. Other threads
 * wait for it. An interrupt does not end the wait, and the thread stays marked as interrupted. Reading a stored
 * value takes no lock. The value itself is shared and does not become safe for many threads.
 *
 * <p><b>Values that need each other.</b> A supplier that asks for its own value on the same thread, directly or
 * through other values, gets an {@link IllegalStateException}. If it asks on another thread and waits for that one,
 * it waits forever. So do two threads that ask at the same moment for two values whose suppliers need each other.
 *
 * <p>The supplier is released once the value is stored. Two instances are equal only if they are the same object.
 *
 * @param <T> the type of the value
 */
public final class Lazy<T> implements Supplier<T> {

    /** Held while the supplier runs. */
    private final ReentrantLock lock = new ReentrantLock();

    /** {@code null} until it is computed. */
    private volatile @Nullable T value;

    /** Read and written only with the lock; {@code null} once the value is stored. */
    private @Nullable Supplier<? extends T> supplier;

    private Lazy(Supplier<? extends T> supplier) {
        this.supplier = supplier;
    }

    /**
     * Creates a value that is computed on first use. The supplier is not called yet.
     *
     * @param supplier computes the value
     * @param <T>      the type of the value
     * @return the lazy value
     */
    public static <T> Lazy<T> of(Supplier<? extends T> supplier) {
        return new Lazy<>(Checks.checkParameterNotNull(supplier, "supplier"));
    }

    /**
     * Returns the value and computes it first if that has not happened yet.
     *
     * @return the value, always the same one
     * @throws IllegalStateException if the supplier of this value calls it on the same thread
     * @throws NullPointerException  if the supplier returns {@code null}
     */
    @Override
    public T get() {
        T stored = value;
        return stored != null ? stored : compute();
    }

    private T compute() {
        if (computedByCurrentThread()) {
            throw new IllegalStateException("The supplier of a lazy value must not ask for that value");
        }
        lock.lock();
        try {
            Supplier<? extends T> source = supplier;
            if (source == null) {
                // Another thread stored the value while this one waited.
                return peek().orElseThrow();
            }
            T computed = Checks.checkReturnedNotNull(source.get(), "supplier");
            value = computed;
            supplier = null;
            return computed;
        } finally {
            lock.unlock();
        }
    }

    /**
     * Returns the value only if it is already there. Never computes it and never waits.
     *
     * @return the value; empty if it has not been computed yet or is being computed right now
     */
    public Uncertain<T> peek() {
        return Uncertain.of(value);
    }

    /**
     * Derives a second lazy value from this one. Nothing is computed yet.
     *
     * <p>Asking for the derived value computes this one too, if needed. The function follows the same rules as a
     * supplier: its result is kept, and it runs again only after a failure. Once the derived value is stored, it
     * holds neither the function nor this value.
     *
     * @param mapper computes the derived value from this one
     * @param <U>    the type of the derived value
     * @return the derived lazy value
     */
    public <U> Lazy<U> map(Function<? super T, ? extends U> mapper) {
        Checks.checkParameterNotNull(mapper, "mapper");
        return new Lazy<>(() -> Checks.checkReturnedNotNull(mapper.apply(get()), "mapper"));
    }

    /**
     * Describes the state for logs. Never computes the value.
     *
     * @return {@code Lazy[<value>]}, or {@code Lazy.empty} if there is no value yet
     */
    @Override
    public String toString() {
        T stored = value;
        return stored == null ? "Lazy.empty" : "Lazy[" + stored + "]";
    }

    /**
     * Checks whether the current thread is computing this value at the moment.
     *
     * @return whether the caller was called by the supplier of this value
     */
    boolean computedByCurrentThread() {
        return lock.isHeldByCurrentThread();
    }
}
