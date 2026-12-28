package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.result.Uncertain;
import java.lang.reflect.Array;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import org.jetbrains.annotations.Nullable;

/**
 * Brings types into one canonical form and does everything with them that needs no supertypes.
 *
 * <p>Canonical means: the same type always looks the same, so {@code equals} decides whether two types are the same.
 * A class is its {@link Class}, also an array of a class. Other arrays, types with arguments and wildcards are the
 * classes of this package. A type variable is the object of the JDK, which is equal to no other implementation.
 *
 * <p>Except for {@link #canonical(Type)}, every method expects canonical types and does not check that.
 */
final class Types {

    private Types() {
    }

    /**
     * Brings a type and all its parts into the canonical form. Checks, at every depth, the kind of the type, the
     * number of type arguments, that no argument or bound is primitive, that no bound is a wildcard, and that no array
     * is one of {@code void} or of a wildcard. A type variable has to be the object of the JDK.
     *
     * @param type the type, for example from reflection
     * @return the canonical type
     * @throws IllegalArgumentException if it is not built like the types of the JDK
     */
    static Type canonical(Type type) {
        TypeChecks.checkParameterKnownTypeKind(type, "type");
        if (type instanceof ParameterizedType parameterized) {
            Type owner = parameterized.getOwnerType();
            return parameterized(
                    TypeChecks.checkParameterClass(parameterized.getRawType(), "type"),
                    canonicalParts(parameterized.getActualTypeArguments()),
                    owner == null ? null : canonical(owner));
        }
        if (type instanceof GenericArrayType array) {
            Type component = canonical(array.getGenericComponentType());
            if (component == void.class || component instanceof WildcardType) {
                throw new IllegalArgumentException(
                        "Parameter 'type' must not be an array of " + component.getTypeName());
            }
            return arrayOf(component);
        }
        if (type instanceof WildcardType wildcard) {
            return new CanonicalWildcardType(
                    canonicalBounds(wildcard.getUpperBounds()), canonicalBounds(wildcard.getLowerBounds()));
        }
        if (type instanceof TypeVariable<?> variable && !isFromJdk(variable)) {
            throw new IllegalArgumentException("Parameter 'type' must not contain a type variable that is not from "
                    + "the JDK: " + variable.getName());
        }
        return type;
    }

    /**
     * Builds a generic class with type arguments.
     *
     * @param rawType   the generic class
     * @param arguments the canonical type arguments
     * @param owner     the type around a nested class; {@code null} takes the declaring class, as the JDK does
     * @return the type; {@code rawType} itself if there are no arguments and no owner
     * @throws IllegalArgumentException if the number of arguments is wrong
     */
    static Type parameterized(Class<?> rawType, Type[] arguments, @Nullable Type owner) {
        TypeChecks.checkParameterTypeArgumentCount(arguments.length, rawType, "arguments");
        if (arguments.length == 0 && owner == null) {
            return rawType;
        }
        return new CanonicalParameterizedType(rawType, arguments, owner == null ? rawType.getDeclaringClass() : owner);
    }

    /**
     * Builds the array type of an element type.
     *
     * @param component the type of the elements
     * @return a class for a class, otherwise a {@link CanonicalArrayType}
     */
    static Type arrayOf(Type component) {
        return component instanceof Class<?> type ? arrayClass(type) : new CanonicalArrayType(component);
    }

    /**
     * Returns the type of the elements of an array.
     *
     * @param type an array type
     * @return the type of the elements
     */
    static Type componentOf(Type type) {
        if (type instanceof GenericArrayType array) {
            return array.getGenericComponentType();
        }
        return ((Class<?>) type).getComponentType();
    }

    /**
     * Checks whether a type is an array of any kind.
     *
     * @param type the type
     * @return whether it is an array
     */
    static boolean isArray(Type type) {
        return type instanceof GenericArrayType || type instanceof Class<?> array && array.isArray();
    }

    /**
     * Checks whether a type is primitive or {@code void}.
     *
     * @param type the type
     * @return whether it is primitive
     */
    static boolean isPrimitive(Type type) {
        return type instanceof Class<?> primitive && primitive.isPrimitive();
    }

    /**
     * Returns the class without type arguments.
     *
     * @param type the type
     * @return the class; for a wildcard or type variable, the class of its first upper bound
     */
    static Class<?> rawType(Type type) {
        if (type instanceof Class<?> raw) {
            return raw;
        }
        if (type instanceof ParameterizedType parameterized) {
            return (Class<?>) parameterized.getRawType();
        }
        if (type instanceof GenericArrayType array) {
            return arrayClass(rawType(array.getGenericComponentType()));
        }
        return rawType(upperBounds(type)[0]);
    }

    /**
     * Returns the upper bounds of a wildcard or type variable.
     *
     * @param type a wildcard or type variable
     * @return the canonical bounds, at least one
     */
    static Type[] upperBounds(Type type) {
        if (type instanceof TypeVariable<?> variable) {
            return canonicalBounds(variable.getBounds());
        }
        return ((WildcardType) type).getUpperBounds();
    }

    /**
     * Looks for a type variable in a type, at any depth: also in arguments, bounds, arrays and enclosing types.
     *
     * @param type the type
     * @return the first variable, or empty if the type is complete
     */
    static Uncertain<TypeVariable<?>> findVariable(Type type) {
        if (type instanceof TypeVariable<?> variable) {
            return Uncertain.of(variable);
        }
        if (type instanceof ParameterizedType parameterized) {
            Type owner = parameterized.getOwnerType();
            return findVariable(parameterized.getActualTypeArguments())
                    .or(() -> owner == null ? Uncertain.empty() : findVariable(owner));
        }
        if (type instanceof GenericArrayType array) {
            return findVariable(array.getGenericComponentType());
        }
        if (type instanceof WildcardType wildcard) {
            return findVariable(wildcard.getUpperBounds()).or(() -> findVariable(wildcard.getLowerBounds()));
        }
        return Uncertain.empty();
    }

    /** Asks the variables of the JDK, because a foreign one may claim to be equal to them. */
    private static boolean isFromJdk(TypeVariable<?> variable) {
        return Lists.<Type>immutableOf(variable.getGenericDeclaration().getTypeParameters())
                .any(declared -> declared.equals(variable));
    }

    private static Uncertain<TypeVariable<?>> findVariable(Type[] types) {
        for (Type type : types) {
            Uncertain<TypeVariable<?>> found = findVariable(type);
            if (found.present()) {
                return found;
            }
        }
        return Uncertain.empty();
    }

    /** What can stand between angle brackets: anything but a primitive type. */
    private static Type[] canonicalParts(Type[] types) {
        Type[] result = new Type[types.length];
        for (int i = 0; i < types.length; i++) {
            result[i] = TypeChecks.checkParameterNotPrimitive(canonical(types[i]), "type");
        }
        return result;
    }

    private static Type[] canonicalBounds(Type[] bounds) {
        Type[] result = canonicalParts(bounds);
        for (Type bound : result) {
            if (bound instanceof WildcardType) {
                throw new IllegalArgumentException(
                        "Parameter 'type' must not have a wildcard as bound: " + bound.getTypeName());
            }
        }
        return result;
    }

    /** {@code Class.arrayType()} does not exist on Java 11. */
    private static Class<?> arrayClass(Class<?> component) {
        return Array.newInstance(component, 0).getClass();
    }
}
