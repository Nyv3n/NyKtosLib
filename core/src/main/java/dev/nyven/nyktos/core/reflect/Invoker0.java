package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * Calls a static method or a constructor without arguments, also a private one. Created by {@link Members}.
 *
 * <p>What the member throws:
 *
 * <ul>
 *   <li>A checked exception is a failure with {@link ReflectErrorCode#MEMBER_FAILED}. After an
 *       {@link InterruptedException} the interrupt flag of the thread is set again.
 *   <li>A {@link RuntimeException} or {@link Error} reaches the caller unchanged, as for
 *       {@link Result#attempt(dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier)}.
 * </ul>
 *
 * <p>The first call initializes the class that declares the member, as in Java.
 *
 * @param <R> the type of the result; {@link dev.nyven.nyktos.core.result.Unit} for a {@code void} method
 */
public final class Invoker0<R> extends AbstractHandle {

    private final CallTarget target;

    /**
     * Creates the handle.
     *
     * @param target a method or constructor without arguments
     */
    Invoker0(CallTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Calls the member, if {@code null} as its result would be a problem.
     *
     * @return the result, or a failure with {@link ReflectErrorCode#NULL_VALUE} if it is {@code null}, or with
     *         {@link ReflectErrorCode#MEMBER_FAILED} for a checked exception
     */
    public Result<R> invoke() {
        return target.required(invokeUncertain());
    }

    /**
     * Calls the member, if {@code null} is a normal result.
     *
     * @return the result, empty if it is {@code null}, or a failure with {@link ReflectErrorCode#MEMBER_FAILED} for a
     *         checked exception
     */
    public Result<Uncertain<R>> invokeUncertain() {
        Object value;
        try {
            value = (Object) target.handle().invokeExact();
        } catch (Throwable thrown) {
            return target.thrown(thrown);
        }
        return target.returned(value);
    }
}
