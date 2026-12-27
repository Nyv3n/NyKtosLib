package dev.nyven.nyktos.core.functional.predicate;

import dev.nyven.nyktos.core.Checks;

/**
 * A yes-or-no check with one argument that throws no checked exception.
 *
 * <p>It can be passed to code of the JDK that expects a {@link java.util.function.Predicate}, and to every method
 * that takes a {@link ThrowingPredicate}.
 *
 * @param <T> the type of the argument
 */
@FunctionalInterface
public interface Predicate<T> extends ThrowingPredicate<T, RuntimeException>, java.util.function.Predicate<T> {

    /**
     * Checks the value.
     *
     * @param t the argument
     * @return whether the check holds
     */
    @Override
    boolean test(T t);

    /**
     * Returns a predicate that holds if this one and another one both hold.
     * The other one is not called if this one does not hold.
     *
     * @param other the predicate that is called second
     * @return the combined predicate
     * @throws NullPointerException if {@code other} is {@code null}
     */
    @Override
    default Predicate<T> and(java.util.function.Predicate<? super T> other) {
        Checks.checkParameterNotNull(other, "other");
        return t -> test(t) && other.test(t);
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
    default Predicate<T> or(java.util.function.Predicate<? super T> other) {
        Checks.checkParameterNotNull(other, "other");
        return t -> test(t) || other.test(t);
    }

    /**
     * Returns the opposite of this predicate.
     *
     * @return a predicate that holds exactly when this one does not
     */
    @Override
    default Predicate<T> negate() {
        return t -> !test(t);
    }

    /**
     * Returns the opposite of a predicate, for method references: {@code list.filter(Predicate.not(String::isEmpty))}.
     *
     * @param target the predicate to turn around
     * @param <T>    the type of the checked value
     * @return a predicate that holds exactly when {@code target} does not
     * @throws NullPointerException if {@code target} is {@code null}
     */
    static <T> Predicate<T> not(java.util.function.Predicate<? super T> target) {
        Checks.checkParameterNotNull(target, "target");
        return t -> !target.test(t);
    }

    /**
     * Returns a predicate that checks whether a value equals a given one.
     *
     * <p>Unlike {@link java.util.function.Predicate#isEqual(Object)}, it does not accept {@code null}.
     *
     * @param target the value to compare with, by its {@link Object#equals(Object)}
     * @param <T>    the type of the checked value
     * @return a predicate that holds for values equal to {@code target}
     * @throws NullPointerException if {@code target} is {@code null}; thrown at once, not when the
     *                              predicate is called
     */
    static <T> Predicate<T> isEqual(Object target) {
        Checks.checkParameterNotNull(target, "target");
        return target::equals;
    }
}
