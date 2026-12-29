package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.Method;

/**
 * Makes members accessible and turns them into method handles.
 *
 * <p>All of these have only parameters and a result of the type {@link Object}, so that they can be called with
 * {@code invokeExact} without knowing the member. A method handle that has to pack its arguments first is many times
 * slower.
 */
final class Unreflection {

    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    /** What the handle of a {@code void} method returns. */
    private static final MethodHandle UNIT = MethodHandles.constant(Object.class, Unit.INSTANCE);

    private Unreflection() {
    }

    /**
     * Creates the method handle that reads a field.
     *
     * @param field the field
     * @return the handle {@code (Object) -> Object}, which ignores its argument if the field is static; or a failure
     *         with {@link ReflectErrorCode#INACCESSIBLE}
     */
    static Result<MethodHandle> getter(MemberInfo field) {
        return opened(field, () -> LOOKUP.unreflectGetter((Field) field.member()))
                .map(getter -> ignoringObject(getter, field).asType(MethodType.genericMethodType(1)));
    }

    /**
     * Creates the method handle that writes a field.
     *
     * @param field a field that {@link #getter(MemberInfo)} has made accessible
     * @return the handle {@code (Object, Object) -> void}, which ignores its first argument if the field is static; or
     *         empty if the field is static and final or the JDK refuses to write it
     */
    static Uncertain<MethodHandle> setter(MemberInfo field) {
        if (field.isStatic() && field.isFinal()) {
            // Java 11 would write it, but newer versions do not.
            return Uncertain.empty();
        }
        try {
            MethodHandle setter = LOOKUP.unreflectSetter((Field) field.member());
            return Uncertain.of(ignoringObject(setter, field)
                    .asType(MethodType.methodType(void.class, Object.class, Object.class)));
        } catch (IllegalAccessException refused) {
            return Uncertain.empty();
        }
    }

    /**
     * Creates the method handle that calls a method or constructor.
     *
     * @param member the method or constructor
     * @return the handle with one {@code Object} per argument, first the object for a method that is not static; it
     *         returns {@code Unit} for a {@code void} method; or a failure with {@link ReflectErrorCode#INACCESSIBLE}
     */
    static Result<MethodHandle> call(MemberInfo member) {
        return opened(member, () -> member.member() instanceof Constructor<?> constructor
                ? LOOKUP.unreflectConstructor(constructor) : LOOKUP.unreflect((Method) member.member())).map(found -> {
                    // Otherwise the handle of a method with String... packs the given array into another one.
                    MethodHandle handle = found.asFixedArity();
                    MethodHandle returning = handle.type().returnType() == void.class
                            ? MethodHandles.filterReturnValue(handle, UNIT) : handle;
                    return returning.asType(MethodType.genericMethodType(handle.type().parameterCount()));
                });
    }

    /**
     * Throws an exception again, if a method can throw it without declaring it. A call of a method handle declares
     * {@link Throwable}, so the compiler does not know what is possible.
     *
     * @param thrown what a method handle threw; if it is a checked exception, nothing happens
     */
    static void throwUnchecked(Throwable thrown) {
        if (thrown instanceof RuntimeException exception) {
            throw exception;
        }
        if (thrown instanceof Error error) {
            throw error;
        }
    }

    /** Makes a member accessible and creates its method handle. */
    private static Result<MethodHandle> opened(MemberInfo member,
            ThrowingSupplier<MethodHandle, IllegalAccessException> unreflect) {
        try {
            ((AccessibleObject) member.member()).setAccessible(true);
            return Result.success(unreflect.get());
        } catch (InaccessibleObjectException | IllegalAccessException refused) {
            return Result.failure(dev.nyven.nyktos.core.result.Error.of(ReflectErrorCode.INACCESSIBLE,
                    "Java refuses access to '" + member + "': " + refused.getMessage(), refused));
        }
    }

    /** Adds a first parameter for the object to the handle of a static field, so that both kinds are called alike. */
    private static MethodHandle ignoringObject(MethodHandle handle, MemberInfo field) {
        return field.isStatic() ? MethodHandles.dropArguments(handle, 0, Object.class) : handle;
    }
}
