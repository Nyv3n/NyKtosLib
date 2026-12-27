package dev.nyven.nyktos.core.functional.predicate;

/**
 * A yes-or-no check with one argument that may throw a checked exception.
 *
 * @param <T> the type of the argument
 * @param <X> the exception it may throw; {@link RuntimeException} if none is checked
 * @see Predicate
 */
@FunctionalInterface
public interface ThrowingPredicate<T, X extends Exception> {

    /**
     * Checks the value.
     *
     * @param t the argument
     * @return whether the check holds
     * @throws X if the check fails with it
     */
    boolean test(T t) throws X;
}
