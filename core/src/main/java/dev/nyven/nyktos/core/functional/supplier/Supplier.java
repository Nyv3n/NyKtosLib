package dev.nyven.nyktos.core.functional.supplier;

/**
 * A source of values that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.Supplier}, and to every method
 * that takes a {@link ThrowingSupplier}.
 *
 * @param <T> the type of the value
 */
@FunctionalInterface
public interface Supplier<T> extends ThrowingSupplier<T, RuntimeException>, java.util.function.Supplier<T> {

    /**
     * Returns a value. Whether it is a new one on every call is up to the implementation.
     *
     * @return the value
     */
    @Override
    T get();
}
