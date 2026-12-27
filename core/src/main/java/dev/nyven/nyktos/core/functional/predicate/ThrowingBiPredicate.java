package dev.nyven.nyktos.core.functional.predicate;

/**
 * A yes-or-no check with two arguments that may throw a checked exception.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <X>  the exception it may throw; {@link RuntimeException} if none is checked
 * @see BiPredicate
 */
@FunctionalInterface
public interface ThrowingBiPredicate<T1, T2, X extends Exception> {

    /**
     * Checks the values.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @return whether the check holds
     * @throws X if the check fails with it
     */
    boolean test(T1 t1, T2 t2) throws X;
}
