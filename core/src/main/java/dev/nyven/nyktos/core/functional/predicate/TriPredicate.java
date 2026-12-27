package dev.nyven.nyktos.core.functional.predicate;

/**
 * A yes-or-no check with three arguments that throws no checked exception.
 *
 * <p>It can be passed to every method that takes a {@link ThrowingTriPredicate}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 * @param <T3> the type of the third argument
 */
@FunctionalInterface
public interface TriPredicate<T1, T2, T3> extends ThrowingTriPredicate<T1, T2, T3, RuntimeException> {

    /**
     * Checks the values.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @param t3 the third argument
     * @return whether the check holds
     */
    @Override
    boolean test(T1 t1, T2 t2, T3 t3);
}
