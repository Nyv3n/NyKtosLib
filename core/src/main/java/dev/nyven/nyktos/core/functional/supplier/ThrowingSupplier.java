package dev.nyven.nyktos.core.functional.supplier;

/**
 * A source of values that may throw a checked exception.
 *
 * @param <T> the type of the value
 * @param <X> the exception it may throw; {@link RuntimeException} if none is checked
 * @see Supplier
 */
@FunctionalInterface
public interface ThrowingSupplier<T, X extends Exception> {

    /**
     * Returns a value. Whether it is a new one on every call is up to the implementation.
     *
     * @return the value
     * @throws X if the source fails with it
     */
    T get() throws X;
}
