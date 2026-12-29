package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.consumer.ThrowingConsumer;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.functional.runnable.ThrowingRunnable;
import dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier;
import java.util.NoSuchElementException;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * A value that may be absent, where that is normal and not a failure. Used instead of {@link Optional}.
 *
 * <pre>{@code
 * if (players.find(id) instanceof Uncertain.Present(var player)) {
 *     player.send(message);
 * }
 * }</pre>
 *
 * <p>In contrast to {@code Optional}, it can be taken apart by patterns, and its functions may throw checked
 * exceptions. If the caller should learn why there is no value, use a {@link Result}.
 *
 * <p>It cannot be changed. Two of them are equal if both are absent or their values are equal.
 *
 * @param <T> the type of the value
 */
public sealed interface Uncertain<T> {

    /**
     * Wraps a value that may be {@code null}, for example from a method of the JDK or of Minecraft.
     *
     * @param value the value or {@code null}
     * @param <T>   the type of the value
     * @return the value, or an empty {@code Uncertain} for {@code null}
     */
    static <T> Uncertain<T> of(@Nullable T value) {
        return value == null ? empty() : new Present<>(value);
    }

    /**
     * Returns an {@code Uncertain} without a value.
     *
     * @param <T> the type of the value that is absent
     * @return an empty {@code Uncertain}
     */
    static <T> Uncertain<T> empty() {
        @SuppressWarnings("unchecked") // it holds nothing, so its type does not matter
        Uncertain<T> empty = (Uncertain<T>) Absent.INSTANCE;
        return empty;
    }

    /**
     * Converts an {@link Optional} from foreign code.
     *
     * @param optional the optional
     * @param <T>      the type of the value
     * @return the same value, or an empty {@code Uncertain}
     */
    static <T> Uncertain<T> wrap(Optional<? extends T> optional) {
        Checks.checkParameterNotNull(optional, "optional");
        return of(optional.orElse(null));
    }

    /** Every one can be read as one of a supertype, because it never takes a value. */
    @SuppressWarnings("unchecked")
    private static <T> Uncertain<T> widen(Uncertain<? extends T> uncertain) {
        return (Uncertain<T>) uncertain;
    }

    /**
     * Converts to an {@link Optional}, for foreign code.
     *
     * @return the same value, or an empty optional
     */
    Optional<T> optional();

    /**
     * Turns the absence into a failure with the code {@link StandardErrorCode#ABSENT}.
     *
     * @return the value, or a failure with the message {@code No value present}
     */
    Result<T> result();

    /**
     * Turns the absence into a failure with the given error.
     *
     * @param ifAbsent the error if there is no value
     * @return the value, or a failure with {@code ifAbsent}
     */
    Result<T> result(Error ifAbsent);

    /**
     * Turns the absence into a failure with an error that is only made if there is no value.
     *
     * <p>Better than {@link #result(Error)} if making the error costs something, for example because its
     * message is put together.
     *
     * @param ifAbsent makes the error; not called if there is a value
     * @param <X>      the exception the function may throw
     * @return the value, or a failure with the error of {@code ifAbsent}
     * @throws X if {@code ifAbsent} throws it
     */
    <X extends Exception> Result<T> result(ThrowingSupplier<? extends Error, X> ifAbsent) throws X;

    /**
     * Checks whether there is a value.
     *
     * @return whether there is one
     */
    boolean present();

    /**
     * Checks whether there is no value.
     *
     * @return whether there is none
     */
    default boolean absent() {
        return !present();
    }

    /**
     * Converts the value, if there is one.
     *
     * <p>A function that returns {@code null} is rejected and does not make the value absent as
     * {@link Optional#map} does. For that, use {@link #flatMap}.
     *
     * @param mapper converts the value
     * @param <U>    the type of the new value
     * @param <X>    the exception the function may throw
     * @return the converted value, or an empty {@code Uncertain}
     * @throws X if {@code mapper} throws it
     */
    <U, X extends Exception> Uncertain<U> map(ThrowingFunction<? super T, ? extends U, X> mapper) throws X;

    /**
     * Continues with a next step whose value may be absent too.
     *
     * @param mapper the next step
     * @param <U>    the type of the new value
     * @param <X>    the exception the function may throw
     * @return what {@code mapper} returned, or an empty {@code Uncertain}
     * @throws X if {@code mapper} throws it
     */
    <U, X extends Exception> Uncertain<U> flatMap(
            ThrowingFunction<? super T, ? extends Uncertain<? extends U>, X> mapper) throws X;

    /**
     * Keeps the value only if it passes a check.
     *
     * @param predicate the check
     * @param <X>       the exception the check may throw
     * @return the value, or an empty {@code Uncertain}
     * @throws X if {@code predicate} throws it
     */
    <X extends Exception> Uncertain<T> filter(ThrowingPredicate<? super T, X> predicate) throws X;

    /**
     * Looks somewhere else if there is no value.
     *
     * @param supplier the second place to look, which may have no value either
     * @param <X>      the exception the function may throw
     * @return this, or what {@code supplier} returned
     * @throws X if {@code supplier} throws it
     */
    <X extends Exception> Uncertain<T> or(ThrowingSupplier<? extends Uncertain<? extends T>, X> supplier)
            throws X;

    /**
     * Returns the value, or a replacement if there is none.
     *
     * @param other the replacement
     * @return the value or {@code other}
     */
    T orElse(T other);

    /**
     * Returns the value, or makes a replacement if there is none.
     *
     * @param supplier makes the replacement; not called if there is a value
     * @param <X>      the exception the function may throw
     * @return the value or the replacement
     * @throws X if {@code supplier} throws it
     */
    <X extends Exception> T orElseGet(ThrowingSupplier<? extends T, X> supplier) throws X;

    /**
     * Returns the value and treats its absence as a bug.
     *
     * @return the value
     * @throws NoSuchElementException if there is no value
     */
    T orElseThrow();

    /**
     * Returns the value or {@code null}, for foreign code that expects {@code null}.
     *
     * @return the value or {@code null}
     */
    @Nullable T orNull();

    /**
     * Does something with the value, if there is one.
     *
     * @param action called with the value
     * @param <X>    the exception the action may throw
     * @throws X if {@code action} throws it
     */
    <X extends Exception> void ifPresent(ThrowingConsumer<? super T, X> action) throws X;

    /**
     * Does something with the value, or something else if there is none.
     *
     * @param action      called with the value
     * @param emptyAction called if there is no value
     * @param <X>         the exception the first action may throw
     * @param <Y>         the exception the second action may throw
     * @throws X if {@code action} throws it
     * @throws Y if {@code emptyAction} throws it
     */
    <X extends Exception, Y extends Exception> void ifPresentOrElse(
            ThrowingConsumer<? super T, X> action, ThrowingRunnable<Y> emptyAction) throws X, Y;

    /**
     * A value that is there.
     *
     * @param value the value
     * @param <T>   the type of the value
     */
    record Present<T>(T value) implements Uncertain<T> {

        /**
         * Wraps a value.
         *
         * @throws NullPointerException if the value is {@code null}
         */
        public Present {
            Checks.checkParameterNotNull(value, "value");
        }

        @Override
        public Optional<T> optional() {
            return Optional.of(value);
        }

        @Override
        public Result<T> result() {
            return Result.success(value);
        }

        @Override
        public Result<T> result(Error ifAbsent) {
            Checks.checkParameterNotNull(ifAbsent, "ifAbsent");
            return Result.success(value);
        }

        @Override
        public <X extends Exception> Result<T> result(ThrowingSupplier<? extends Error, X> ifAbsent) throws X {
            Checks.checkParameterNotNull(ifAbsent, "ifAbsent");
            return Result.success(value);
        }

        @Override
        public boolean present() {
            return true;
        }

        @Override
        public <U, X extends Exception> Uncertain<U> map(ThrowingFunction<? super T, ? extends U, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return new Present<>(Checks.checkReturnedNotNull(mapper.apply(value), "mapper"));
        }

        @Override
        public <U, X extends Exception> Uncertain<U> flatMap(
                ThrowingFunction<? super T, ? extends Uncertain<? extends U>, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return widen(Checks.checkReturnedNotNull(mapper.apply(value), "mapper"));
        }

        @Override
        public <X extends Exception> Uncertain<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
            Checks.checkParameterNotNull(predicate, "predicate");
            return predicate.test(value) ? this : empty();
        }

        @Override
        public <X extends Exception> Uncertain<T> or(ThrowingSupplier<? extends Uncertain<? extends T>, X> supplier)
                throws X {
            Checks.checkParameterNotNull(supplier, "supplier");
            return this;
        }

        @Override
        public T orElse(T other) {
            Checks.checkParameterNotNull(other, "other");
            return value;
        }

        @Override
        public <X extends Exception> T orElseGet(ThrowingSupplier<? extends T, X> supplier) throws X {
            Checks.checkParameterNotNull(supplier, "supplier");
            return value;
        }

        @Override
        public T orElseThrow() {
            return value;
        }

        @Override
        public @Nullable T orNull() {
            return value;
        }

        @Override
        public <X extends Exception> void ifPresent(ThrowingConsumer<? super T, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
            action.accept(value);
        }

        @Override
        public <X extends Exception, Y extends Exception> void ifPresentOrElse(
                ThrowingConsumer<? super T, X> action, ThrowingRunnable<Y> emptyAction) throws X, Y {
            Checks.checkParameterNotNull(action, "action");
            Checks.checkParameterNotNull(emptyAction, "emptyAction");
            action.accept(value);
        }
    }

    /**
     * A value that is absent. {@link Uncertain#empty()} returns it without creating an object.
     *
     * @param <T> the type of the value that is absent
     */
    record Absent<T>() implements Uncertain<T> {

        private static final Absent<?> INSTANCE = new Absent<>();

        @Override
        public Optional<T> optional() {
            return Optional.empty();
        }

        @Override
        public Result<T> result() {
            return result(Error.of(StandardErrorCode.ABSENT, "No value present"));
        }

        @Override
        public Result<T> result(Error ifAbsent) {
            Checks.checkParameterNotNull(ifAbsent, "ifAbsent");
            return Result.failure(ifAbsent);
        }

        @Override
        public <X extends Exception> Result<T> result(ThrowingSupplier<? extends Error, X> ifAbsent) throws X {
            Checks.checkParameterNotNull(ifAbsent, "ifAbsent");
            return Result.failure(Checks.checkReturnedNotNull(ifAbsent.get(), "ifAbsent"));
        }

        @Override
        public boolean present() {
            return false;
        }

        @Override
        public <U, X extends Exception> Uncertain<U> map(ThrowingFunction<? super T, ? extends U, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return empty();
        }

        @Override
        public <U, X extends Exception> Uncertain<U> flatMap(
                ThrowingFunction<? super T, ? extends Uncertain<? extends U>, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return empty();
        }

        @Override
        public <X extends Exception> Uncertain<T> filter(ThrowingPredicate<? super T, X> predicate) throws X {
            Checks.checkParameterNotNull(predicate, "predicate");
            return this;
        }

        @Override
        public <X extends Exception> Uncertain<T> or(ThrowingSupplier<? extends Uncertain<? extends T>, X> supplier)
                throws X {
            Checks.checkParameterNotNull(supplier, "supplier");
            return widen(Checks.checkReturnedNotNull(supplier.get(), "supplier"));
        }

        @Override
        public T orElse(T other) {
            Checks.checkParameterNotNull(other, "other");
            return other;
        }

        @Override
        public <X extends Exception> T orElseGet(ThrowingSupplier<? extends T, X> supplier) throws X {
            Checks.checkParameterNotNull(supplier, "supplier");
            return Checks.checkReturnedNotNull(supplier.get(), "supplier");
        }

        @Override
        public T orElseThrow() {
            throw new NoSuchElementException("No value present");
        }

        @Override
        public @Nullable T orNull() {
            return null;
        }

        @Override
        public <X extends Exception> void ifPresent(ThrowingConsumer<? super T, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
        }

        @Override
        public <X extends Exception, Y extends Exception> void ifPresentOrElse(
                ThrowingConsumer<? super T, X> action, ThrowingRunnable<Y> emptyAction) throws X, Y {
            Checks.checkParameterNotNull(action, "action");
            Checks.checkParameterNotNull(emptyAction, "emptyAction");
            emptyAction.run();
        }
    }
}
