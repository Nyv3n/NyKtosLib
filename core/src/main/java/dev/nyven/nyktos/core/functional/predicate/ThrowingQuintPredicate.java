package dev.nyven.nyktos.core.functional.predicate;

/**
 * A yes-or-no check with five arguments that may throw a checked exception.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 * @param <T4> the type of the fourth argument
 * @param <T5> the type of the fifth argument
 * @param <X>  the exception it may throw; {@link RuntimeException} if none is checked
 * @see QuintPredicate
 */
@FunctionalInterface
public interface ThrowingQuintPredicate<T1, T2, T3, T4, T5, X extends Exception> {

    /**
     * Checks the values.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     * @param t4 the fourth argument
     * @param t5 the fifth argument
     * @return whether the check holds
     * @throws X if the check fails with it
     */
    boolean test(T1 t1, T2 t2, T3 t3, T4 t4, T5 t5) throws X;
}
