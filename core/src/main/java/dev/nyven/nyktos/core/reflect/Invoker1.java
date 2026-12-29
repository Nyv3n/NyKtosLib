package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import org.jetbrains.annotations.Nullable;

/**
 * Calls a method or constructor with one argument, also a private one. Created by {@link Members}.
 *
 * <p><b>For a method that is not static, the first argument is the object it is called on.</b> So this type also
 * stands for a method without parameters:
 *
 * <pre>{@code
 * Invoker1<Shop, Integer> countItems = Members.of(Shop.class).method("countItems", int.class).orElseThrow();
 * Result<Integer> count = countItems.invoke(shop);
 * }</pre>
 *
 * <p>If a subclass overrides the method, its version runs, as in Java.
 *
 * <p>An argument may be {@code null}; the member decides what that means. Two cases are different: {@code null} for
 * a primitive parameter is a failure with {@link ReflectErrorCode#NULL_VALUE}, and {@code null} for the object is a
 * {@link NullPointerException}. An argument of a wrong type, passed with an unchecked cast, causes a
 * {@link ClassCastException}, except for a number that Java converts itself, such as a {@link Short} for an
 * {@code int}.
 *
 * <p>What the member throws is handled as described at {@link Invoker0}.
 *
 * @param <A1> the type of the first argument; for a primitive type its wrapper class
 * @param <R>  the type of the result; {@link dev.nyven.nyktos.core.result.Unit} for a {@code void} method
 */
public final class Invoker1<A1, R> extends AbstractHandle {

    private final CallTarget target;

    /**
     * Creates the handle.
     *
     * @param target a method or constructor with one argument, the object included
     */
    Invoker1(CallTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Calls the member, if {@code null} as its result would be a problem.
     *
     * @param argument1 the first argument, which is the object for a method that is not static
     * @return the result, or a failure with {@link ReflectErrorCode#NULL_VALUE} if it is {@code null} or was passed for
     *         a primitive parameter, or with {@link ReflectErrorCode#MEMBER_FAILED} for a checked exception
     */
    public Result<R> invoke(@Nullable A1 argument1) {
        return target.required(invokeUncertain(argument1));
    }

    /**
     * Calls the member, if {@code null} is a normal result.
     *
     * @param argument1 the first argument, which is the object for a method that is not static
     * @return the result, empty if it is {@code null}, or a failure with {@link ReflectErrorCode#MEMBER_FAILED} for a
     *         checked exception, or with {@link ReflectErrorCode#NULL_VALUE} for {@code null} in a primitive parameter
     */
    public Result<Uncertain<R>> invokeUncertain(@Nullable A1 argument1) {
        Object value;
        try {
            value = (Object) target.handle().invokeExact((Object) argument1);
        } catch (Throwable thrown) {
            return target.thrown(thrown, argument1);
        }
        return target.returned(value);
    }
}
