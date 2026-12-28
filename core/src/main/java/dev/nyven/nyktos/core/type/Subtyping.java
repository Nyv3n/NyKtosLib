package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.collections.Lists;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;

/**
 * Decides whether one type is a subtype of another. The rules are described at {@link TypeToken}.
 *
 * <p>Expects canonical types, see {@link Types}, and does not check that.
 */
final class Subtyping {

    private Subtyping() {
    }

    /**
     * Checks whether one type is the same as another or a subtype of it.
     *
     * @param subtype   the type that should be below
     * @param supertype the type that should be above
     * @return whether it is
     */
    static boolean isSubtype(Type subtype, Type supertype) {
        if (subtype.equals(supertype)) {
            return true;
        }
        if (supertype instanceof WildcardType wildcard) {
            // Only what is below a lower bound is below every type the wildcard may stand for.
            return Lists.immutableOf(wildcard.getLowerBounds()).any(bound -> isSubtype(subtype, bound));
        }
        if (subtype instanceof TypeVariable || subtype instanceof WildcardType) {
            return Lists.immutableOf(Types.upperBounds(subtype)).any(bound -> isSubtype(bound, supertype));
        }
        if (supertype instanceof Class<?> target) {
            return TypeResolver.supertype(subtype, target).present();
        }
        if (supertype instanceof GenericArrayType array) {
            return Types.isArray(subtype) && isSubtype(Types.componentOf(subtype), array.getGenericComponentType());
        }
        if (supertype instanceof ParameterizedType parameterized) {
            return TypeResolver.supertype(subtype, (Class<?>) parameterized.getRawType())
                    .filter(found -> hasMatchingArguments(found, parameterized))
                    .present();
        }
        // Below a type variable is only the variable itself, or another one with it as bound.
        return false;
    }

    /**
     * Checks the arguments of two types with the same class.
     *
     * @param type     the type that should be below; a class if it is raw
     * @param expected the type that should be above
     */
    private static boolean hasMatchingArguments(Type type, ParameterizedType expected) {
        if (!(type instanceof ParameterizedType parameterized)) {
            return hasOnlyUnboundedWildcards(expected);
        }
        Type[] arguments = parameterized.getActualTypeArguments();
        Type[] expectedArguments = expected.getActualTypeArguments();
        for (int i = 0; i < arguments.length; i++) {
            if (!accepts(expectedArguments[i], arguments[i])) {
                return false;
            }
        }
        Type owner = parameterized.getOwnerType();
        return !(expected.getOwnerType() instanceof ParameterizedType expectedOwner)
                || owner != null && isSubtype(owner, expectedOwner);
    }

    /** Also looks at the types around a nested class. */
    private static boolean hasOnlyUnboundedWildcards(ParameterizedType type) {
        return Lists.immutableOf(type.getActualTypeArguments()).all(Subtyping::isUnboundedWildcard)
                && (!(type.getOwnerType() instanceof ParameterizedType owner) || hasOnlyUnboundedWildcards(owner));
    }

    /** Reflection makes no difference between {@code ?} and {@code ? extends Object}. */
    private static boolean isUnboundedWildcard(Type type) {
        return type instanceof WildcardType wildcard
                && wildcard.getLowerBounds().length == 0
                && wildcard.getUpperBounds()[0].equals(Object.class);
    }

    /** Whether a type argument is possible where another one is expected. */
    private static boolean accepts(Type expected, Type argument) {
        if (!(expected instanceof WildcardType wildcard)) {
            return expected.equals(argument);
        }
        // A wildcard as argument is below its upper bounds and above its lower bounds, which isSubtype knows.
        return Lists.immutableOf(wildcard.getUpperBounds()).all(bound -> isSubtype(argument, bound))
                && Lists.immutableOf(wildcard.getLowerBounds()).all(bound -> isSubtype(bound, argument));
    }
}
