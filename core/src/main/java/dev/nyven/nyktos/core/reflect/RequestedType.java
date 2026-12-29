package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.result.Unit;
import dev.nyven.nyktos.core.type.TypeToken;

/**
 * The type a caller asked for, to be compared with the declared type of a field or method. A primitive type and its
 * wrapper class count as the same.
 *
 * @param type   the requested type
 * @param erased whether it was given as a class, so that type arguments are not compared
 */
record RequestedType(TypeToken<?> type, boolean erased) {

    /**
     * Takes a type that is given as a class: {@code List.class} fits every {@code List<...>}.
     *
     * @param type the class
     * @param name the name of the parameter, for the message
     * @return the requested type
     * @throws IllegalArgumentException if it is {@code void}; the message names {@code Unit}
     */
    static RequestedType of(Class<?> type, String name) {
        Checks.checkParameterNotNull(type, name);
        return new RequestedType(checkParameterNotVoid(TypeToken.of(type), name), true);
    }

    /**
     * Takes a type that is given as a token, whose type arguments have to fit too.
     *
     * @param type the token
     * @param name the name of the parameter, for the message
     * @return the requested type
     * @throws IllegalArgumentException if it is {@code void}; the message names {@code Unit}
     */
    static RequestedType of(TypeToken<?> type, String name) {
        Checks.checkParameterNotNull(type, name);
        return new RequestedType(checkParameterNotVoid(type, name), false);
    }

    /** {@code void} would need a handle without a result, so {@code Unit} stands for it. */
    private static TypeToken<?> checkParameterNotVoid(TypeToken<?> type, String name) {
        if (type.rawType() == void.class) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be void: use Unit.class");
        }
        return type;
    }

    /**
     * Checks whether a field has exactly this type. A supertype is not enough, because the field can also be written.
     *
     * @param declared the type of the field, with its type variables replaced
     * @return whether it is the same type, or the same class if this is {@link #erased()}
     */
    boolean acceptsField(TypeToken<?> declared) {
        return erased ? type.wrap().rawType() == declared.wrap().rawType() : type.wrap().equals(declared.wrap());
    }

    /**
     * Checks whether a method returns this type or a subtype. {@code Unit} stands for {@code void}.
     *
     * @param declared the return type, with its type variables replaced
     * @return whether what the method returns can be used as this type
     */
    boolean acceptsReturn(TypeToken<?> declared) {
        if (declared.rawType() == void.class) {
            return type.rawType() == Unit.class;
        }
        return erased ? type.wrap().rawType().isAssignableFrom(declared.wrap().rawType())
                : declared.wrap().isSubtypeOf(type.wrap());
    }

    /**
     * Returns the type for a message.
     *
     * @return the full name of the type
     */
    @Override
    public String toString() {
        return type.toString();
    }
}
