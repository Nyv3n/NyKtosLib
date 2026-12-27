package dev.nyven.nyktos.core.functional.predicate;

import dev.nyven.nyktos.core.Checks;

/**
 * A yes-or-no check with two arguments that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.BiPredicate}, and to every method
 * that takes a {@link ThrowingBiPredicate}.
 *
 * @param <T1> the type of the first argument
 * @param <T2> the type of the second argument
 */
@FunctionalInterface
public interface BiPredicate<T1, T2>
        extends ThrowingBiPredicate<T1, T2, RuntimeException>, java.util.function.BiPredicate<T1, T2> {

    /**
     * Checks the values.
     *
     * @param t1 the first argument
     * @param t2 the second argument
     * @return whether the check holds
     */
    @Override
    boolean test(T1 t1, T2 t2);

    /**
     * Returns a predicate that holds if this one and another one both hold.
     * The other one is not called if this one does not hold.
     *
     * @param other the predicate that is called second
     * @return the combined predicate
     * @throws NullPointerException if {@code other} is {@code null}
     */
    @Override
    default BiPredicate<T1, T2> and(java.util.function.BiPredicate<? super T1, ? super T2> other) {
        Checks.checkParameterNotNull(other, "other");
        return (t1, t2) -> test(t1, t2) && other.test(t1, t2);
    }

    /**
     * Returns a predicate that holds if this one, another one or both hold.
     * The other one is not called if this one holds.
     *
     * @param other the predicate that is called second
     * @return the combined predicate
     * @throws NullPointerException if {@code other} is {@code null}
     */
    @Override
    default BiPredicate<T1, T2> or(java.util.function.BiPredicate<? super T1, ? super T2> other) {
        Checks.checkParameterNotNull(other, "other");
        return (t1, t2) -> test(t1, t2) || other.test(t1, t2);
    }

    /**
     * Returns the opposite of this predicate.
     *
     * @return a predicate that holds exactly when this one does not
     */
    @Override
    default BiPredicate<T1, T2> negate() {
        return (t1, t2) -> !test(t1, t2);
    }
}
