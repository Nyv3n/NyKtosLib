package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.Checks;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import org.jetbrains.annotations.Nullable;

/**
 * Checks for wrong use by the programmer that are about types. The others are in {@link Checks}.
 *
 * <p>Messages have the same form: {@code Parameter '<name>' must ...}. Types are written as
 * {@link Type#getTypeName()} does it. As in {@code Checks}, a {@code name} that is {@code null} is not rejected.
 */
public final class TypeChecks {

    private TypeChecks() {
    }

    /**
     * Checks that there is one type argument for each type parameter of a class.
     *
     * @param count   the number of type arguments
     * @param rawType the generic class
     * @param name    the name of the parameter with the type arguments, for the message
     * @return {@code count}
     * @throws IllegalArgumentException if the numbers differ, with the message
     *                                  {@code Parameter '<name>' must hold <expected> type arguments for
     *                                  <rawType>: <count>}
     */
    public static int checkParameterTypeArgumentCount(int count, Class<?> rawType, String name) {
        int expected = rawType.getTypeParameters().length;
        if (count != expected) {
            throw new IllegalArgumentException("Parameter '" + name + "' must hold " + expected + " type arguments for "
                    + rawType.getTypeName() + ": " + count);
        }
        return count;
    }

    /**
     * Checks that a type is not primitive. {@code void} counts as primitive.
     *
     * @param value the type
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if it is primitive, with the message
     *                                  {@code Parameter '<name>' must not be a primitive type: <value>}
     */
    public static Type checkParameterNotPrimitive(@Nullable Type value, String name) {
        Type checked = Checks.checkParameterNotNull(value, name);
        if (Types.isPrimitive(checked)) {
            throw new IllegalArgumentException(
                    "Parameter '" + name + "' must not be a primitive type: " + checked.getTypeName());
        }
        return checked;
    }

    /**
     * Checks that a type is one of the five kinds the JDK defines. {@link Type} is an open interface, so any object
     * could implement it. Only the type itself is checked, not its parts.
     *
     * @param value the type
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if it is of another kind, with a message that lists the five and names the class
     *                                  of {@code value}
     */
    public static Type checkParameterKnownTypeKind(@Nullable Type value, String name) {
        Type checked = Checks.checkParameterNotNull(value, name);
        if (checked instanceof Class || checked instanceof ParameterizedType || checked instanceof GenericArrayType
                || checked instanceof WildcardType || checked instanceof TypeVariable) {
            return checked;
        }
        throw new IllegalArgumentException("Parameter '" + name + "' must be a Class, ParameterizedType, "
                + "GenericArrayType, WildcardType or TypeVariable: " + checked.getClass().getTypeName());
    }

    /**
     * Checks that a type is a class, without type arguments.
     *
     * @param value the type
     * @param name  the name of the parameter, for the message
     * @return {@code value} as a class
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if it is not a class, with the message
     *                                  {@code Parameter '<name>' must be a Class: <class of value>}
     */
    public static Class<?> checkParameterClass(@Nullable Type value, String name) {
        Type checked = Checks.checkParameterNotNull(value, name);
        if (checked instanceof Class<?> type) {
            return type;
        }
        throw new IllegalArgumentException(
                "Parameter '" + name + "' must be a Class: " + checked.getClass().getTypeName());
    }

    /**
     * Checks that a class is a superclass or interface of a type, or the type itself.
     *
     * @param value   the class
     * @param subtype the type that must be below it
     * @param name    the name of the parameter, for the message
     * @param <T>     the type of the class
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if it is not a supertype, with the message
     *                                  {@code Parameter '<name>' must be a supertype of <subtype>: <value>}
     */
    public static <T> Class<T> checkParameterSupertype(@Nullable Class<T> value, TypeToken<?> subtype, String name) {
        Class<T> checked = Checks.checkParameterNotNull(value, name);
        if (TypeResolver.supertype(subtype.type(), checked).absent()) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be a supertype of " + subtype + ": "
                    + checked.getTypeName());
        }
        return checked;
    }
}
