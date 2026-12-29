package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.runnable.ThrowingRunnable;
import dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier;
import org.jetbrains.annotations.ApiStatus;

/**
 * Runs code of a mod so that whatever it throws cannot break the caller, for example a listener.
 *
 * <pre>{@code
 * ForeignCode.run(() -> listener.changed(entry)).inspectError(log::error);
 * }</pre>
 *
 * <p>In contrast to {@link Result#attempt(ThrowingSupplier)}, it also catches runtime exceptions and errors such as
 * a missing class. That hides bugs, so it is only for code the caller does not own, and every failure must be
 * reported.
 *
 * <p>Only a {@link VirtualMachineError} such as {@link OutOfMemoryError} reaches the caller. A
 * {@link StackOverflowError} is a failure, because a method of a mod that calls itself without end causes one.
 * After an {@link InterruptedException} the interrupt flag of the thread is set again.
 *
 * <p>If something was thrown, the message of the failure is the one of {@link Error#of(Throwable)}.
 */
@ApiStatus.Internal
public final class ForeignCode {

    private ForeignCode() {
    }

    /**
     * Runs code of a mod that returns a value, and turns everything it throws into a failure.
     *
     * @param code the code to run; if it returns {@code null}, that is a failure too, whose message says so and
     *             which has no cause
     * @param <V>  the type of the value
     * @return the value, or a failure with the code {@link StandardErrorCode#EXCEPTION} and what was thrown as cause
     */
    public static <V> Result<V> run(ThrowingSupplier<? extends V, ?> code) {
        Checks.checkParameterNotNull(code, "code");
        V value;
        try {
            value = code.get();
        } catch (Throwable thrown) {
            letFatalThrough(thrown);
            return Result.failure(Error.of(thrown));
        }
        return value != null ? Result.success(value)
                : Result.failure(Error.of(StandardErrorCode.EXCEPTION, "The code returned null"));
    }

    /**
     * Runs code of a mod that returns nothing, and turns everything it throws into a failure.
     *
     * @param code the code to run
     * @return {@link Result#unit()}, or a failure with the code {@link StandardErrorCode#EXCEPTION} and what was
     *         thrown as cause
     */
    public static Result<Unit> run(ThrowingRunnable<?> code) {
        Checks.checkParameterNotNull(code, "code");
        return run(() -> {
            code.run();
            return Unit.INSTANCE;
        });
    }

    /**
     * Gets the exception that code of a mod threw out of the failure that {@code run} returned for it, for example
     * {@link #run(ThrowingRunnable)}.
     *
     * @param failure the error of the result
     * @return what the code threw, or nothing if the code returned {@code null} instead
     */
    public static Uncertain<Throwable> thrown(Error failure) {
        Checks.checkParameterNotNull(failure, "failure");
        return failure.errors().first().flatMap(Error.Single::cause);
    }

    /**
     * Does what has to be done before something that was thrown is turned into an error: passes a
     * {@link VirtualMachineError} on, except a {@link StackOverflowError}, and sets the interrupt flag of the thread
     * again after an {@link InterruptedException}.
     *
     * @param thrown what was caught
     */
    public static void letFatalThrough(Throwable thrown) {
        if (thrown instanceof VirtualMachineError fatal && !(thrown instanceof StackOverflowError)) {
            throw fatal;
        }
        if (thrown instanceof InterruptedException) {
            Thread.currentThread().interrupt();
        }
    }
}
