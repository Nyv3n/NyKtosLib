package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import org.jetbrains.annotations.Nullable;

/**
 * Calls a method or constructor with five arguments, also a private one. Created by {@link Members}.
 *
 * <p>For a method that is not static, the first argument is the object it is called on, so the method itself has
 * four parameters. See {@link Invoker1} for {@code null} and {@link Invoker0} for exceptions.
 *
 * @param <A1> the type of the first argument; for a primitive type its wrapper class
 * @param <A2> the type of the second argument
 * @param <A3> the type of the third argument
 * @param <A4> the type of the fourth argument
 * @param <A5> the type of the fifth argument
 * @param <R>  the type of the result; {@link dev.nyven.nyktos.core.result.Unit} for a {@code void} method
 */
public final class Invoker5<A1, A2, A3, A4, A5, R> extends AbstractHandle {

    private final CallTarget target;

    /**
     * Creates the handle.
     *
     * @param target a method or constructor with five arguments, the object included
     */
    Invoker5(CallTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Calls the member, if {@code null} as its result would be a problem.
     *
     * @param argument1 the first argument, which is the object for a method that is not static
     * @param argument2 the second argument
     * @param argument3 the third argument
     * @param argument4 the fourth argument
     * @param argument5 the fifth argument
     * @return the result, or a failure with {@link ReflectErrorCode#NULL_VALUE} if it is {@code null} or was passed for
     *         a primitive parameter, or with {@link ReflectErrorCode#MEMBER_FAILED} for a checked exception
     */
    public Result<R> invoke(@Nullable A1 argument1, @Nullable A2 argument2, @Nullable A3 argument3,
            @Nullable A4 argument4, @Nullable A5 argument5) {
        return target.required(invokeUncertain(argument1, argument2, argument3, argument4, argument5));
    }

    /**
     * Calls the member, if {@code null} is a normal result.
     *
     * @param argument1 the first argument, which is the object for a method that is not static
     * @param argument2 the second argument
     * @param argument3 the third argument
     * @param argument4 the fourth argument
     * @param argument5 the fifth argument
     * @return the result, empty if it is {@code null}, or a failure with {@link ReflectErrorCode#MEMBER_FAILED} for a
     *         checked exception, or with {@link ReflectErrorCode#NULL_VALUE} for {@code null} in a primitive parameter
     */
    public Result<Uncertain<R>> invokeUncertain(@Nullable A1 argument1, @Nullable A2 argument2, @Nullable A3 argument3,
            @Nullable A4 argument4, @Nullable A5 argument5) {
        Object value;
        try {
            value = (Object) target.handle().invokeExact((Object) argument1, (Object) argument2, (Object) argument3,
                    (Object) argument4, (Object) argument5);
        } catch (Throwable thrown) {
            return target.thrown(thrown, argument1, argument2, argument3, argument4, argument5);
        }
        return target.returned(value);
    }
}
