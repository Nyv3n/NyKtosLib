package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;
import dev.nyven.nyktos.core.type.TypeToken;
import java.lang.invoke.MethodHandle;
import java.lang.reflect.Field;
import org.jetbrains.annotations.Nullable;

/**
 * A field that was found and made accessible. {@link FieldHandle} and {@link StaticFieldHandle} add the types.
 *
 * @param info   describes the field
 * @param getter see {@link Unreflection#getter(MemberInfo)}
 * @param setter see {@link Unreflection#setter(MemberInfo)}; empty if the field cannot be written
 */
record FieldTarget(MemberInfo info, MethodHandle getter, Uncertain<MethodHandle> setter) {

    /**
     * Finds a field by its name, checks its kind and type, and makes it accessible.
     *
     * @param owner    the type to search in
     * @param names    translates the name
     * @param name     the name of the field
     * @param isStatic whether the field has to be static
     * @param type     the type it has to have
     * @return the field, or a failure with one of the codes for the search
     */
    static Result<FieldTarget> named(TypeToken<?> owner, MemberNames names, String name, boolean isStatic,
            RequestedType type) {
        return MemberSearch.field(owner.rawType(), names, name)
                .flatMap(field -> MemberSearch.fitting(field, owner, isStatic, type, type::acceptsField))
                .flatMap(FieldTarget::open);
    }

    /**
     * Makes a field accessible that {@link Members#fields()} listed.
     *
     * @param owner    the type it must have been listed for
     * @param field    describes the field
     * @param isStatic whether the field has to be static
     * @return the field, or a failure with {@link ReflectErrorCode#INACCESSIBLE}
     * @throws IllegalArgumentException if it is no field, was listed for another type, or is of the wrong kind
     */
    static Result<FieldTarget> listed(TypeToken<?> owner, MemberInfo field, boolean isStatic) {
        boolean listed = field.member() instanceof Field member
                && member.getDeclaringClass().isAssignableFrom(owner.rawType())
                && field.equals(MemberInfo.of(member, owner));
        if (!listed || field.isStatic() != isStatic) {
            throw new IllegalArgumentException("Parameter 'field' must be a field listed for " + owner + " that is "
                    + (isStatic ? "static: " : "not static: ") + field);
        }
        return open(field);
    }

    /**
     * Reads the field.
     *
     * @param object the object that has the field; ignored for a static one
     * @return the value, or empty if it is {@code null}
     */
    Uncertain<Object> read(@Nullable Object object) {
        try {
            return Uncertain.of((Object) getter.invokeExact(object));
        } catch (Throwable thrown) {
            throw unexpected(thrown);
        }
    }

    /**
     * Reads the field and rejects {@code null}.
     *
     * @param object the object that has the field; ignored for a static one
     * @return the value, or a failure with {@link ReflectErrorCode#NULL_VALUE}
     */
    Result<Object> required(@Nullable Object object) {
        Uncertain<Object> value = read(object);
        return value.present() ? value.result()
                : Result.failure(Error.of(ReflectErrorCode.NULL_VALUE, "'" + info + "' is null"));
    }

    /**
     * Writes the field.
     *
     * @param object the object that has the field; ignored for a static one
     * @param value  the new value, also {@code null}
     * @return success, or a failure with {@link ReflectErrorCode#NULL_VALUE} for {@code null} in a primitive field,
     *         otherwise with {@link ReflectErrorCode#READ_ONLY}
     */
    Result<Unit> write(@Nullable Object object, @Nullable Object value) {
        if (value == null && info.type().isPrimitive()) {
            return Result.failure(Error.of(ReflectErrorCode.NULL_VALUE,
                    "'" + info + "' is primitive and cannot be null"));
        }
        if (setter.absent()) {
            return Result.failure(Error.of(ReflectErrorCode.READ_ONLY, "'" + info + "' cannot be written"));
        }
        try {
            setter.orElseThrow().invokeExact(object, value);
        } catch (Throwable thrown) {
            throw unexpected(thrown);
        }
        return Result.unit();
    }

    private static Result<FieldTarget> open(MemberInfo info) {
        return Unreflection.getter(info)
                .map(getter -> new FieldTarget(info, getter, Unreflection.setter(info)));
    }

    /** Passes on what a wrong object, a wrong value or the initialization of the class causes. */
    private static AssertionError unexpected(Throwable thrown) {
        Unreflection.throwUnchecked(thrown);
        return new AssertionError("A field cannot throw a checked exception", thrown);
    }
}
