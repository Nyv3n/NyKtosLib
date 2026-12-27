package dev.nyven.nyktos.core.functional.predicate;

/**
 * A yes-or-no check with four arguments that throws no checked exception.
 *
 * <p>It can be passed to every method that takes a {@link ThrowingQuadPredicate}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 * @param <T4> the type of the fourth argument
 */
@FunctionalInterface
public interface QuadPredicate<T1, T2, T3, T4> extends ThrowingQuadPredicate<T1, T2, T3, T4, RuntimeException> {

    /**
     * Checks the values.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     * @param t4 the fourth argument
     * @return whether the check holds
     */
    @Override
    boolean test(T1 t1, T2 t2, T3 t3, T4 t4);
}
