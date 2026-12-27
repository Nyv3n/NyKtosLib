package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.functional.consumer.ThrowingConsumer;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.functional.runnable.ThrowingRunnable;
import dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier;
import dev.nyven.nyktos.core.owner.OwnerId;

/**
 * The outcome of work that can fail: either a value or an {@link Error}.
 *
 * <p>A {@code switch} reads both sides and needs no {@code default}, because there are only these two:
 *
 * <pre>{@code
 * switch (load(file)) {
 *     case Result.Success(var config) -> apply(config);
 *     case Result.Failure(var error) -> log.warn(error);
 * }
 * }</pre>
 *
 * <p>A mod built for a Java version without such patterns uses {@link #fold}. Steps that build on each other
 * are chained with {@link #map} and {@link #flatMap}; the first failure skips the rest.
 *
 * <p>A result cannot be changed. Two results are equal if their values or their errors are equal. A result that
 * holds an error should not be stored, see {@link Error}.
 *
 * @param <V> the type of the value; {@link Unit} if there is none
 */
public sealed interface Result<V> {

    /**
     * Returns a result that holds a value.
     *
     * @param value the value
     * @param <V>   the type of the value
     * @return a success
     */
    static <V> Result<V> success(V value) {
        return new Success<>(value);
    }

    /**
     * Returns a result that holds an error.
     *
     * @param error the error
     * @param <V>   the type of the value that is missing
     * @return a failure
     */
    static <V> Result<V> failure(Error error) {
        return new Failure<>(error);
    }

    /**
     * Returns the success of work that has no value.
     *
     * @return a success that holds {@link Unit#INSTANCE}
     */
    static Result<Unit> unit() {
        return success(Unit.INSTANCE);
    }

    /**
     * Runs code and turns a checked exception into a failure.
     *
     * <p>A {@link RuntimeException} is a bug and not an expected failure, so it reaches the caller. For the few
     * that are expected, see {@link #attempt(Class, ThrowingSupplier)}. After an {@link InterruptedException}
     * the interrupt flag of the thread is set again.
     *
     * @param supplier the code that returns the value
     * @param <V>      the type of the value
     * @param <X>      the checked exception the code may throw
     * @return the value, or a failure with {@link Error#of(Throwable)}
     */
    static <V, X extends Exception> Result<V> attempt(ThrowingSupplier<? extends V, X> supplier) {
        Checks.checkParameterNotNull(supplier, "supplier");
        V value;
        try {
            value = supplier.get();
        } catch (RuntimeException exception) {
            throw exception;
        } catch (Exception exception) {
            ForeignCode.letFatalThrough(exception);
            return failure(Error.of(exception));
        }
        return success(Checks.checkReturnedNotNull(value, "supplier"));
    }

    /**
     * Runs code without a value and turns a checked exception into a failure.
     *
     * <p>A {@link RuntimeException} reaches the caller, and after an {@link InterruptedException} the interrupt
     * flag of the thread is set again.
     *
     * @param action the code to run
     * @param <X>    the checked exception the code may throw
     * @return {@link #unit()}, or a failure with {@link Error#of(Throwable)}
     */
    static <X extends Exception> Result<Unit> attempt(ThrowingRunnable<X> action) {
        Checks.checkParameterNotNull(action, "action");
        return attempt(() -> {
            action.run();
            return Unit.INSTANCE;
        });
    }

    /**
     * Runs code and turns one expected runtime exception into a failure.
     *
     * <pre>{@code
     * Result<Integer> amount = Result.attempt(NumberFormatException.class, () -> Integer.parseInt(text));
     * }</pre>
     *
     * <p>Every other exception reaches the caller, checked ones included. If the code returns {@code null}, that is
     * always a {@link NullPointerException} for the caller, even if {@code expected} covers it.
     *
     * @param expected the exception to catch, with its subclasses
     * @param supplier the code that returns the value
     * @param <V>      the type of the value
     * @param <E>      the exception to catch
     * @param <X>      the checked exception the code may throw
     * @return the value, or a failure with {@link Error#of(Throwable)}
     * @throws X if the code throws it
     */
    static <V, E extends RuntimeException, X extends Exception> Result<V> attempt(
            Class<E> expected, ThrowingSupplier<? extends V, X> supplier) throws X {
        Checks.checkParameterNotNull(expected, "expected");
        Checks.checkParameterNotNull(supplier, "supplier");
        V value;
        try {
            value = supplier.get();
        } catch (RuntimeException exception) {
            if (expected.isInstance(exception)) {
                return failure(Error.of(exception));
            }
            throw exception;
        }
        return success(Checks.checkReturnedNotNull(value, "supplier"));
    }

    /**
     * Turns many results into one: all values, or all errors.
     *
     * <p>It does not stop at the first failure, so somebody who checks a whole config sees every problem at once.
     *
     * @param results the results, for example one per entry of a config
     * @param <V>     the type of the values
     * @return all values in order, or a failure with all errors in order, see {@link Error#combine(Iterable)};
     *         an empty list if there are no results
     */
    static <V> Result<ImmutableList<V>> all(Iterable<? extends Result<? extends V>> results) {
        MutableList<V> values = Lists.of();
        MutableList<Error> errors = Lists.of();
        for (Result<? extends V> result : Lists.<Result<? extends V>>immutableFrom(results)) {
            switch (result) {
                case Success<? extends V> success -> values.add(success.value());
                case Failure<? extends V> failure -> errors.add(failure.error());
            }
        }
        return errors.isEmpty() ? success(values.immutable()) : failure(Error.combine(errors));
    }

    /** Every result can be read as one of a supertype, because it never takes a value. */
    @SuppressWarnings("unchecked")
    private static <V> Result<V> widen(Result<? extends V> result) {
        return (Result<V>) result;
    }

    /**
     * Checks whether the work succeeded.
     *
     * @return whether this holds a value
     */
    boolean succeeded();

    /**
     * Checks whether the work failed.
     *
     * @return whether this holds an error
     */
    default boolean failed() {
        return !succeeded();
    }

    /**
     * Converts the value. A failure stays as it is.
     *
     * @param mapper converts the value; not called for a failure
     * @param <U>    the type of the new value
     * @param <X>    the exception the function may throw
     * @return the converted value, or the same error
     * @throws X if {@code mapper} throws it
     */
    <U, X extends Exception> Result<U> map(ThrowingFunction<? super V, ? extends U, X> mapper) throws X;

    /**
     * Continues with a next step that can fail too. A failure stays as it is.
     *
     * @param mapper the next step; not called for a failure
     * @param <U>    the type of the new value
     * @param <X>    the exception the function may throw
     * @return the result of the next step, or the same error
     * @throws X if {@code mapper} throws it
     */
    <U, X extends Exception> Result<U> flatMap(
            ThrowingFunction<? super V, ? extends Result<? extends U>, X> mapper) throws X;

    /**
     * Keeps the value only if it passes a check. A failure stays as it is.
     *
     * @param predicate the check
     * @param rejection makes the error for a value that does not pass
     * @param <X>       the exception the check may throw
     * @param <Y>       the exception the other function may throw
     * @return this result, or a failure with the error of {@code rejection}
     * @throws X if {@code predicate} throws it
     * @throws Y if {@code rejection} throws it
     */
    <X extends Exception, Y extends Exception> Result<V> filter(
            ThrowingPredicate<? super V, X> predicate,
            ThrowingFunction<? super V, ? extends Error, Y> rejection) throws X, Y;

    /**
     * Replaces the error, for example to add context. A success stays as it is.
     *
     * @param mapper makes the new error; not called for a success
     * @param <X>    the exception the function may throw
     * @return this result, or a failure with the new error
     * @throws X if {@code mapper} throws it
     */
    <X extends Exception> Result<V> mapError(ThrowingFunction<? super Error, ? extends Error, X> mapper)
            throws X;

    /**
     * Tries something else after a failure. A success stays as it is.
     *
     * @param recovery the second attempt, which can fail too; not called for a success
     * @param <X>      the exception the function may throw
     * @return this result, or the result of the second attempt
     * @throws X if {@code recovery} throws it
     */
    <X extends Exception> Result<V> recover(
            ThrowingFunction<? super Error, ? extends Result<? extends V>, X> recovery) throws X;

    /**
     * Says at which key the failure happened, by putting the key in front of the path of the error.
     *
     * @param key the key, for example of a config section
     * @return this result, or a failure with the longer path
     * @throws IllegalArgumentException if {@code key} is empty, also for a success
     * @see Error#atPath(String)
     */
    Result<V> atPath(String key);

    /**
     * Says at which position of a list the failure happened, by putting it in front of the path of the error.
     *
     * @param index the position, starting at 0
     * @return this result, or a failure with the longer path
     * @throws IllegalArgumentException if {@code index} is negative, also for a success
     * @see Error#atPath(int)
     */
    Result<V> atPath(int index);

    /**
     * Says which mod the failure comes from. An error that has an owner already keeps it.
     *
     * @param owner the id of the mod
     * @return this result, or a failure whose error has an owner
     * @see Error#attributeTo(OwnerId)
     */
    Result<V> attributeTo(OwnerId owner);

    /**
     * Does something with the value, for example logs it, and goes on with the same result.
     *
     * @param action called with the value; not called for a failure
     * @param <X>    the exception the action may throw
     * @return this result
     * @throws X if {@code action} throws it
     */
    <X extends Exception> Result<V> inspect(ThrowingConsumer<? super V, X> action) throws X;

    /**
     * Does something with the error, for example logs it, and goes on with the same result.
     *
     * @param action called with the error; not called for a success
     * @param <X>    the exception the action may throw
     * @return this result
     * @throws X if {@code action} throws it
     */
    <X extends Exception> Result<V> inspectError(ThrowingConsumer<? super Error, X> action) throws X;

    /**
     * Turns both sides into one value.
     *
     * @param onSuccess makes it from the value
     * @param onFailure makes it from the error
     * @param <R>       the type of the result
     * @param <X>       the exception the first function may throw
     * @param <Y>       the exception the second function may throw
     * @return what the called function returned
     * @throws X if {@code onSuccess} throws it
     * @throws Y if {@code onFailure} throws it
     */
    <R, X extends Exception, Y extends Exception> R fold(
            ThrowingFunction<? super V, ? extends R, X> onSuccess,
            ThrowingFunction<? super Error, ? extends R, Y> onFailure) throws X, Y;

    /**
     * Returns the value, or a replacement after a failure.
     *
     * @param other the replacement
     * @return the value or {@code other}
     */
    V orElse(V other);

    /**
     * Returns the value, or makes a replacement after a failure.
     *
     * @param fallback makes the replacement from the error; not called for a success
     * @param <X>      the exception the function may throw
     * @return the value or the replacement
     * @throws X if {@code fallback} throws it
     */
    <X extends Exception> V orElseGet(ThrowingFunction<? super Error, ? extends V, X> fallback) throws X;

    /**
     * Returns the value and treats a failure as a bug.
     *
     * @return the value
     * @throws UnhandledErrorException if this is a failure; it carries the error
     */
    V orElseThrow();

    /**
     * Forgets the error, for callers that only want to know whether there is a value.
     *
     * @return the value, or an empty {@code Uncertain} for a failure
     */
    Uncertain<V> uncertain();

    /**
     * The outcome of work that succeeded.
     *
     * @param value the value
     * @param <V>   the type of the value
     */
    record Success<V>(V value) implements Result<V> {

        /**
         * Creates a success.
         *
         * @throws NullPointerException if the value is {@code null}
         */
        public Success {
            Checks.checkParameterNotNull(value, "value");
        }

        @Override
        public boolean succeeded() {
            return true;
        }

        @Override
        public <U, X extends Exception> Result<U> map(ThrowingFunction<? super V, ? extends U, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return success(Checks.checkReturnedNotNull(mapper.apply(value), "mapper"));
        }

        @Override
        public <U, X extends Exception> Result<U> flatMap(
                ThrowingFunction<? super V, ? extends Result<? extends U>, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return widen(Checks.checkReturnedNotNull(mapper.apply(value), "mapper"));
        }

        @Override
        public <X extends Exception, Y extends Exception> Result<V> filter(
                ThrowingPredicate<? super V, X> predicate,
                ThrowingFunction<? super V, ? extends Error, Y> rejection) throws X, Y {
            Checks.checkParameterNotNull(predicate, "predicate");
            Checks.checkParameterNotNull(rejection, "rejection");
            return predicate.test(value) ? this
                    : failure(Checks.checkReturnedNotNull(rejection.apply(value), "rejection"));
        }

        @Override
        public <X extends Exception> Result<V> mapError(ThrowingFunction<? super Error, ? extends Error, X> mapper)
                throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return this;
        }

        @Override
        public <X extends Exception> Result<V> recover(
                ThrowingFunction<? super Error, ? extends Result<? extends V>, X> recovery) throws X {
            Checks.checkParameterNotNull(recovery, "recovery");
            return this;
        }

        @Override
        public Result<V> atPath(String key) {
            Checks.checkParameterNotEmpty(key, "key");
            return this;
        }

        @Override
        public Result<V> atPath(int index) {
            Checks.checkParameterNotNegative(index, "index");
            return this;
        }

        @Override
        public Result<V> attributeTo(OwnerId owner) {
            Checks.checkParameterNotNull(owner, "owner");
            return this;
        }

        @Override
        public <X extends Exception> Result<V> inspect(ThrowingConsumer<? super V, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
            action.accept(value);
            return this;
        }

        @Override
        public <X extends Exception> Result<V> inspectError(ThrowingConsumer<? super Error, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
            return this;
        }

        @Override
        public <R, X extends Exception, Y extends Exception> R fold(
                ThrowingFunction<? super V, ? extends R, X> onSuccess,
                ThrowingFunction<? super Error, ? extends R, Y> onFailure) throws X, Y {
            Checks.checkParameterNotNull(onSuccess, "onSuccess");
            Checks.checkParameterNotNull(onFailure, "onFailure");
            return Checks.checkReturnedNotNull(onSuccess.apply(value), "onSuccess");
        }

        @Override
        public V orElse(V other) {
            Checks.checkParameterNotNull(other, "other");
            return value;
        }

        @Override
        public <X extends Exception> V orElseGet(ThrowingFunction<? super Error, ? extends V, X> fallback) throws X {
            Checks.checkParameterNotNull(fallback, "fallback");
            return value;
        }

        @Override
        public V orElseThrow() {
            return value;
        }

        @Override
        public Uncertain<V> uncertain() {
            return Uncertain.of(value);
        }
    }

    /**
     * The outcome of work that failed.
     *
     * @param error the error
     * @param <V>   the type of the value that is missing
     */
    record Failure<V>(Error error) implements Result<V> {

        /**
         * Creates a failure.
         *
         * @throws NullPointerException if the error is {@code null}
         */
        public Failure {
            Checks.checkParameterNotNull(error, "error");
        }

        @Override
        public boolean succeeded() {
            return false;
        }

        @Override
        public <U, X extends Exception> Result<U> map(ThrowingFunction<? super V, ? extends U, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return failure(error);
        }

        @Override
        public <U, X extends Exception> Result<U> flatMap(
                ThrowingFunction<? super V, ? extends Result<? extends U>, X> mapper) throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return failure(error);
        }

        @Override
        public <X extends Exception, Y extends Exception> Result<V> filter(
                ThrowingPredicate<? super V, X> predicate,
                ThrowingFunction<? super V, ? extends Error, Y> rejection) throws X, Y {
            Checks.checkParameterNotNull(predicate, "predicate");
            Checks.checkParameterNotNull(rejection, "rejection");
            return this;
        }

        @Override
        public <X extends Exception> Result<V> mapError(ThrowingFunction<? super Error, ? extends Error, X> mapper)
                throws X {
            Checks.checkParameterNotNull(mapper, "mapper");
            return failure(Checks.checkReturnedNotNull(mapper.apply(error), "mapper"));
        }

        @Override
        public <X extends Exception> Result<V> recover(
                ThrowingFunction<? super Error, ? extends Result<? extends V>, X> recovery) throws X {
            Checks.checkParameterNotNull(recovery, "recovery");
            return widen(Checks.checkReturnedNotNull(recovery.apply(error), "recovery"));
        }

        @Override
        public Result<V> atPath(String key) {
            return failure(error.atPath(key));
        }

        @Override
        public Result<V> atPath(int index) {
            return failure(error.atPath(index));
        }

        @Override
        public Result<V> attributeTo(OwnerId owner) {
            Checks.checkParameterNotNull(owner, "owner");
            return failure(error.attributeTo(owner));
        }

        @Override
        public <X extends Exception> Result<V> inspect(ThrowingConsumer<? super V, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
            return this;
        }

        @Override
        public <X extends Exception> Result<V> inspectError(ThrowingConsumer<? super Error, X> action) throws X {
            Checks.checkParameterNotNull(action, "action");
            action.accept(error);
            return this;
        }

        @Override
        public <R, X extends Exception, Y extends Exception> R fold(
                ThrowingFunction<? super V, ? extends R, X> onSuccess,
                ThrowingFunction<? super Error, ? extends R, Y> onFailure) throws X, Y {
            Checks.checkParameterNotNull(onSuccess, "onSuccess");
            Checks.checkParameterNotNull(onFailure, "onFailure");
            return Checks.checkReturnedNotNull(onFailure.apply(error), "onFailure");
        }

        @Override
        public V orElse(V other) {
            Checks.checkParameterNotNull(other, "other");
            return other;
        }

        @Override
        public <X extends Exception> V orElseGet(ThrowingFunction<? super Error, ? extends V, X> fallback) throws X {
            Checks.checkParameterNotNull(fallback, "fallback");
            return Checks.checkReturnedNotNull(fallback.apply(error), "fallback");
        }

        @Override
        public V orElseThrow() {
            throw new UnhandledErrorException(error);
        }

        @Override
        public Uncertain<V> uncertain() {
            return Uncertain.empty();
        }
    }
}
