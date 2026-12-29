package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.Map;
import dev.nyven.nyktos.core.collections.Maps;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.collections.MutableMap;
import dev.nyven.nyktos.core.result.Uncertain;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;

/**
 * Finds the supertypes of a type and replaces type variables by the types they stand for.
 *
 * <p>Expects and returns canonical types, see {@link Types}. A raw class says nothing about its variables, and its
 * supertypes are raw too.
 */
final class TypeResolver {

    /** What each known variable stands for. */
    private final Map<TypeVariable<?>, Type> variables;

    private TypeResolver(Map<TypeVariable<?>, Type> variables) {
        this.variables = variables;
    }

    /**
     * Collects what the type variables of a type and all its supertypes stand for: on {@code ArrayList<String>}, the
     * {@code E} of {@code ArrayList}, {@code List} and {@code Collection} is {@code String}.
     *
     * @param subject the type
     * @return a resolver for the types used in its members
     */
    static TypeResolver of(Type subject) {
        MutableMap<TypeVariable<?>, Type> variables = Maps.of();
        collect(subject, variables);
        return new TypeResolver(variables);
    }

    /**
     * Finds the supertype with a certain class: {@code List<String>} for {@code ArrayList<String>} and {@code List}.
     *
     * @param subject the type
     * @param target  the class of the supertype
     * @return the supertype with its type arguments, or empty if the class is not a supertype
     */
    static Uncertain<Type> supertype(Type subject, Class<?> target) {
        if (subject instanceof TypeVariable || subject instanceof WildcardType) {
            return firstSupertype(Types.upperBounds(subject), target);
        }
        if (Types.isArray(subject)) {
            return supertypeOfArray(subject, target);
        }
        Class<?> rawType = Types.rawType(subject);
        if (!target.isAssignableFrom(rawType)) {
            return Uncertain.empty();
        }
        if (rawType == target) {
            return Uncertain.of(subject);
        }
        // An interface does not list Object as its supertype.
        if (target == Object.class || isRaw(subject)) {
            return Uncertain.of(target);
        }
        MutableMap<TypeVariable<?>, Type> variables = Maps.of();
        addArguments(subject, variables);
        return firstSupertype(new TypeResolver(variables).directSupertypes(rawType), target);
    }

    /**
     * Replaces a wildcard by its upper bound, because a wildcard is only possible between angle brackets.
     *
     * @param type a type that is not a type argument
     * @return the upper bound of a wildcard; any other type unchanged
     */
    static Type outsideArgument(Type type) {
        return type instanceof WildcardType wildcard ? wildcard.getUpperBounds()[0] : type;
    }

    /**
     * Replaces the type variables in a type.
     *
     * @param type the type
     * @return the type; variables that are not known stay
     */
    Type substitute(Type type) {
        if (type instanceof TypeVariable<?> variable) {
            return variables.getOrDefault(variable, variable);
        }
        if (type instanceof ParameterizedType parameterized) {
            Type owner = parameterized.getOwnerType();
            Type[] arguments = parameterized.getActualTypeArguments();
            for (int i = 0; i < arguments.length; i++) {
                arguments[i] = substitute(arguments[i]);
            }
            return Types.parameterized(
                    (Class<?>) parameterized.getRawType(), arguments, owner == null ? null : substitute(owner));
        }
        if (type instanceof GenericArrayType array) {
            return Types.arrayOf(outsideArgument(substitute(array.getGenericComponentType())));
        }
        if (type instanceof WildcardType wildcard) {
            return new CanonicalWildcardType(
                    substituteBounds(wildcard.getUpperBounds()), substituteBounds(wildcard.getLowerBounds()));
        }
        return type;
    }

    private Type[] substituteBounds(Type[] bounds) {
        Type[] result = new Type[bounds.length];
        for (int i = 0; i < bounds.length; i++) {
            result[i] = outsideArgument(substitute(bounds[i]));
        }
        return result;
    }

    /** The superclass and the interfaces, with the variables of the class replaced. */
    private Type[] directSupertypes(Class<?> type) {
        MutableList<Type> supertypes = Lists.of(type.getGenericInterfaces());
        Type superclass = type.getGenericSuperclass();
        if (superclass != null) {
            supertypes.add(superclass);
        }
        return supertypes.map(supertype -> substitute(Types.canonical(supertype))).java().toArray(new Type[0]);
    }

    private static Uncertain<Type> firstSupertype(Type[] subjects, Class<?> target) {
        for (Type subject : subjects) {
            Uncertain<Type> found = supertype(subject, target);
            if (found.present()) {
                return found;
            }
        }
        return Uncertain.empty();
    }

    private static Uncertain<Type> supertypeOfArray(Type subject, Class<?> target) {
        if (!target.isArray()) {
            return target.isAssignableFrom(Object[].class) ? Uncertain.of(target) : Uncertain.empty();
        }
        return supertype(Types.componentOf(subject), target.getComponentType()).map(Types::arrayOf);
    }

    /** Whether type arguments are missing: those of the class itself, or of a class around it that it can use. */
    private static boolean isRaw(Type type) {
        if (!(type instanceof Class<?> raw)) {
            return false;
        }
        // Static first: on Java 11, isMemberClass fails if another nested class does not exist on this server.
        return raw.getTypeParameters().length > 0
                || !Modifier.isStatic(raw.getModifiers()) && raw.isMemberClass() && isRaw(raw.getDeclaringClass());
    }

    /** Adds what the variables of a class stand for, and those of the classes around it. */
    private static void addArguments(Type type, MutableMap<TypeVariable<?>, Type> variables) {
        if (type instanceof ParameterizedType parameterized) {
            TypeVariable<?>[] parameters = ((Class<?>) parameterized.getRawType()).getTypeParameters();
            Type[] arguments = parameterized.getActualTypeArguments();
            for (int i = 0; i < parameters.length; i++) {
                variables.put(parameters[i], arguments[i]);
            }
            Type owner = parameterized.getOwnerType();
            if (owner != null) {
                addArguments(owner, variables);
            }
        }
    }

    /** Adds what the variables of a type and all its supertypes stand for. */
    private static void collect(Type type, MutableMap<TypeVariable<?>, Type> variables) {
        if (type instanceof TypeVariable || type instanceof WildcardType) {
            for (Type bound : Types.upperBounds(type)) {
                collect(bound, variables);
            }
        } else if (!Types.isArray(type) && !isRaw(type)) {
            MutableMap<TypeVariable<?>, Type> own = Maps.of();
            addArguments(type, own);
            variables.putAll(own);
            for (Type supertype : new TypeResolver(own).directSupertypes(Types.rawType(type))) {
                collect(supertype, variables);
            }
        }
    }
}
