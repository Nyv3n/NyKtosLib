package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.type.TypeToken;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import org.jetbrains.annotations.Nullable;

/**
 * A method or constructor that was found and made accessible. {@link Invoker0} to {@link Invoker6} add the types and
 * the call itself, which Java needs to be written once per number of arguments; everything around it is here.
 *
 * @param info   describes the method or constructor
 * @param handle see {@link Unreflection#call(MemberInfo)}
 */
record CallTarget(MemberInfo info, MethodHandle handle) {

    /**
     * Finds a method, checks its kind and return type, and makes it accessible.
     *
     * @param owner      the type to search in
     * @param names      translates the name
     * @param name       the name of the method
     * @param isStatic   whether the method has to be static
     * @param returns    the type it has to return
     * @param parameters the parameter classes
     * @return the method, or a failure with one of the codes for the search
     */
    static Result<CallTarget> method(TypeToken<?> owner, MemberNames names, String name, boolean isStatic,
            RequestedType returns, ImmutableList<Class<?>> parameters) {
        return MemberSearch.method(owner.rawType(), names, name, parameters)
                .flatMap(method -> MemberSearch.fitting(method, owner, isStatic, returns, returns::acceptsReturn))
                .flatMap(CallTarget::openCall);
    }

    /**
     * Finds a constructor and makes it accessible.
     *
     * @param owner      the type to create objects of
     * @param parameters the parameter classes
     * @return the constructor, or a failure with one of the codes for the search
     */
    static Result<CallTarget> constructor(TypeToken<?> owner, ImmutableList<Class<?>> parameters) {
        Class<?> type = owner.rawType();
        return MemberSearch.constructor(type, parameters)
                .flatMap(constructor -> MemberSearch.read(owner.toString(), () -> MemberInfo.of(constructor, owner)))
                .flatMap(info -> Modifier.isAbstract(type.getModifiers()) || Enum.class.isAssignableFrom(type)
                        ? Result.failure(Error.of(ReflectErrorCode.NOT_INSTANTIABLE,
                                "'" + info + "' cannot create an object, because the class is abstract or an enum"))
                        : openCall(info));
    }

    /**
     * Wraps what a call returned.
     *
     * @param value the returned value
     * @param <R>   the type the caller asked for; it was checked when the method was searched
     * @return the value, or empty if it is {@code null}
     */
    <R> Result<Uncertain<R>> returned(@Nullable Object value) {
        @SuppressWarnings("unchecked") // the type was checked when the method was searched
        R result = (R) value;
        return Result.success(Uncertain.of(result));
    }

    /**
     * Rejects {@code null} as the value of a call.
     *
     * @param returned the result of the call
     * @param <R>      the type the caller asked for
     * @return the value, the same failure, or a failure with {@link ReflectErrorCode#NULL_VALUE}
     */
    <R> Result<R> required(Result<Uncertain<R>> returned) {
        return returned.flatMap(value -> value.present() ? value.result()
                : Result.failure(Error.of(ReflectErrorCode.NULL_VALUE, "'" + info + "' returned null")));
    }

    /**
     * Handles what a call threw: a checked exception becomes a failure, everything else is thrown again.
     *
     * <p>Also finds out whether {@code null} was passed where it is not possible. That is only checked here, so that a
     * call that succeeds does not pay for it.
     *
     * @param thrown    what was thrown
     * @param arguments the arguments of the call
     * @param <R>       the type the caller asked for
     * @return a failure with {@link ReflectErrorCode#MEMBER_FAILED}, or with {@link ReflectErrorCode#NULL_VALUE} if a
     *         parameter of a primitive type got {@code null}
     * @throws NullPointerException if the object of a method that is not static is {@code null}
     */
    <R> Result<Uncertain<R>> thrown(Throwable thrown, @Nullable Object... arguments) {
        if (thrown instanceof NullPointerException) {
            boolean hasObject = info.member() instanceof Method && !info.isStatic();
            if (hasObject && arguments[0] == null) {
                throw new NullPointerException("The object to call '" + info + "' on must not be null");
            }
            if (hasNullForPrimitive(hasObject ? 1 : 0, arguments)) {
                return Result.failure(Error.of(ReflectErrorCode.NULL_VALUE,
                        "null was passed for a primitive parameter of '" + info + "'"));
            }
        }
        Unreflection.throwUnchecked(thrown);
        ForeignCode.letFatalThrough(thrown);
        return Result.failure(Error.of(ReflectErrorCode.MEMBER_FAILED,
                "'" + info + "' failed: " + Error.of(thrown).message(), thrown));
    }

    private static Result<CallTarget> openCall(MemberInfo info) {
        return Unreflection.call(info).map(handle -> new CallTarget(info, handle));
    }

    /** Whether an argument is {@code null} whose parameter is primitive; the first ones may belong to no parameter. */
    private boolean hasNullForPrimitive(int firstParameter, @Nullable Object... arguments) {
        ImmutableList<Class<?>> parameters = info.parameterClasses();
        for (int i = 0; i < parameters.size(); i++) {
            if (parameters.get(i).isPrimitive() && arguments[firstParameter + i] == null) {
                return true;
            }
        }
        return false;
    }
}
