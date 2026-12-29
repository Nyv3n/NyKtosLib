package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import org.jetbrains.annotations.Nullable;

/**
 * Calls a method or constructor with six arguments, also a private one. Created by {@link Members}.
 *
 * <p>The first argument is the object the method is called on, so the method itself has five parameters. See
 * {@link Invoker1} for {@code null} and {@link Invoker0} for exceptions.
 *
 * @param <A1> the type of the first argument; for a primitive type its wrapper class
 * @param <A2> the type of the second argument
 * @param <A3> the type of the third argument
 * @param <A4> the type of the fourth argument
 * @param <A5> the type of the fifth argument
 * @param <A6> the type of the sixth argument
 * @param <R>  the type of the result; {@link dev.nyven.nyktos.core.result.Unit} for a {@code void} method
 */
public final class Invoker6<A1, A2, A3, A4, A5, A6, R> extends AbstractHandle {

    private final CallTarget target;

    /**
     * Creates the handle.
     *
     * @param target a method or constructor with six arguments, the object included
     */
    Invoker6(CallTarget target) {
        super(target.info());
        this.target = target;
    }

    /**
     * Calls the member, if {@code null} as its result would be a problem.
     *
     * @param argument1 the first argument, which is the object
     * @param argument2 the second argument
     * @param argument3 the third argument
     * @param argument4 the fourth argument
     * @param argument5 the fifth argument
     * @param argument6 the sixth argument
     * @return the result, or a failure with {@link ReflectErrorCode#NULL_VALUE} if it is {@code null} or was passed for
     *         a primitive parameter, or with {@link ReflectErrorCode#MEMBER_FAILED} for a checked exception
     */
    public Result<R> invoke(@Nullable A1 argument1, @Nullable A2 argument2, @Nullable A3 argument3,
            @Nullable A4 argument4, @Nullable A5 argument5, @Nullable A6 argument6) {
        return target.required(invokeUncertain(argument1, argument2, argument3, argument4, argument5, argument6));
    }

    /**
     * Calls the member, if {@code null} is a normal result.
     *
     * @param argument1 the first argument, which is the object
     * @param argument2 the second argument
     * @param argument3 the third argument
     * @param argument4 the fourth argument
     * @param argument5 the fifth argument
     * @param argument6 the sixth argument
     * @return the result, empty if it is {@code null}, or a failure with {@link ReflectErrorCode#MEMBER_FAILED} for a
     *         checked exception, or with {@link ReflectErrorCode#NULL_VALUE} for {@code null} in a primitive parameter
     */
    public Result<Uncertain<R>> invokeUncertain(@Nullable A1 argument1, @Nullable A2 argument2, @Nullable A3 argument3,
            @Nullable A4 argument4, @Nullable A5 argument5, @Nullable A6 argument6) {
        Object value;
        try {
            value = (Object) target.handle().invokeExact((Object) argument1, (Object) argument2, (Object) argument3,
                    (Object) argument4, (Object) argument5, (Object) argument6);
        } catch (Throwable thrown) {
            return target.thrown(thrown, argument1, argument2, argument3, argument4, argument5, argument6);
        }
        return target.returned(value);
    }
}
