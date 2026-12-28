package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableMap;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.Map;
import dev.nyven.nyktos.core.collections.Maps;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import org.jetbrains.annotations.Nullable;

/**
 * Names a Java type at run time, also a generic one such as {@code List<String>}, which a {@link Class} cannot.
 *
 * <p>Write the type between the angle brackets of an empty subclass, or use a factory method:
 *
 * <pre>{@code
 * var names = new TypeToken<List<String>>() {};
 * var number = TypeToken.of(Integer.class);
 * var ofField = TypeToken.of(field.getGenericType());
 * var built = TypeToken.parameterized(Map.class, String.class, Integer.class);
 * }</pre>
 *
 * <p>A token never changes and is safe for many threads. Two tokens are equal if they name the same type, however
 * they were created.
 *
 * <p><b>Whatever keeps a token must belong to a mod and be removed with it</b>, for example an entry of a registry.
 * A token written with <code>{}</code> is a class of the mod, and a token can name a type of the mod. Kept elsewhere,
 * it holds the whole mod in memory after a reload.
 *
 * <p>Subtypes follow the rules of Java: {@code List<String>} is a subtype of {@code Collection<String>} and of
 * {@code List<?>}, but not of {@code List<Object>}. Every type is a subtype of itself. These cases differ from what
 * one may expect:
 *
 * <ul>
 *   <li>A raw {@code ArrayList}, as {@code value.getClass()} gives it, is a subtype of {@code List<?>}, but not of
 *       {@code List<String>}.
 *   <li>A primitive type is a subtype of itself only. {@link #wrap()} turns {@code int} into {@code Integer}.
 *   <li>A wildcard or type variable stands for an unknown type. A type is its subtype only if that is true for every
 *       type it may stand for: {@code String} is a subtype of {@code ? super String}, but not of {@code ?}.
 *   <li>A wildcard does not take over the bound of its type parameter. For {@code class Foo<T extends Number>},
 *       {@code Foo<?>} is not a subtype of {@code Foo<? extends Number>}.
 *   <li>A wildcard goes along to the supertype as it is. For {@code class Rows<E> extends ArrayList<List<E>>},
 *       {@code Rows<?>} is a subtype of {@code List<List<?>>}, which Java rejects. Where a wildcard is not possible,
 *       its upper bound is used, see {@link #resolve(Type)}.
 *   <li>The rule for raw types is also used inside of a type argument: {@code List<ArrayList>} is a subtype of
 *       {@code List<? extends List<?>>}, which Java rejects. It is none of {@code List<List<?>>}, because without a
 *       wildcard the arguments must be the same.
 * </ul>
 *
 * @param <T> the type that is named; for a primitive type its wrapper class
 */
public abstract class TypeToken<T> {

    private static final ImmutableMap<Type, Type> WRAPPERS = Maps.immutableOfEntries(
            Maps.entry(boolean.class, Boolean.class),
            Maps.entry(byte.class, Byte.class),
            Maps.entry(char.class, Character.class),
            Maps.entry(short.class, Short.class),
            Maps.entry(int.class, Integer.class),
            Maps.entry(long.class, Long.class),
            Maps.entry(float.class, Float.class),
            Maps.entry(double.class, Double.class),
            Maps.entry(void.class, Void.class));

    private static final ImmutableMap<Type, Type> PRIMITIVES = WRAPPERS.entries().toMap(
            Map.Entry::value, Map.Entry::key);

    /** In the canonical form, see {@link Types}. */
    private final Type type;

    /**
     * Reads the type from the angle brackets of the subclass: {@code new TypeToken<List<String>>() {}}.
     *
     * <p>The type must be complete. In a method with a type parameter {@code T}, Java does not know at run time what
     * {@code T} is, so {@code T} and {@code List<T>} are rejected. Use {@link #parameterized(Class, TypeToken[])}
     * with a token for {@code T} there.
     *
     * <p>A subclass with a name works too, and so does a subclass of that one. The type is always the one that the
     * class directly below {@code TypeToken} names. So {@code class ListToken<E> extends TypeToken<List<E>>} is
     * rejected, also as {@code new ListToken<String>() {}}.
     *
     * @throws IllegalStateException if the angle brackets are missing or contain a type variable; the message names
     *                               the variable
     */
    protected TypeToken() {
        Class<?> subclass = getClass();
        while (subclass.getSuperclass() != TypeToken.class) {
            subclass = subclass.getSuperclass();
        }
        if (!(subclass.getGenericSuperclass() instanceof ParameterizedType superclass)) {
            throw new IllegalStateException(
                    "A TypeToken needs a type in angle brackets, as in new TypeToken<List<String>>() {}");
        }
        Type argument = Types.canonical(superclass.getActualTypeArguments()[0]);
        if (Types.findVariable(argument) instanceof Uncertain.Present<TypeVariable<?>>(TypeVariable<?> variable)) {
            throw new IllegalStateException("A TypeToken cannot read " + argument.getTypeName()
                    + ", because Java does not know at run time what " + variable.getName()
                    + " is. Use TypeToken.parameterized with a token for it");
        }
        this.type = argument;
    }

    private TypeToken(Type type) {
        this.type = type;
    }

    /**
     * Returns the token of a class.
     *
     * @param type the class; {@code int.class} gives the primitive type
     * @param <T>  the type of the class
     * @return the token
     */
    public static <T> TypeToken<T> of(Class<T> type) {
        return new Detached<>(Checks.checkParameterNotNull(type, "type"));
    }

    /**
     * Returns the token of a type that reflection reported, for example of a field. It may contain type variables,
     * see {@link #resolve(Type)}.
     *
     * <p>The type can also be made by another library. Every method that takes a {@link Type} checks that it is built
     * like the types of the JDK, at every depth: the kind, the number of type arguments, that no argument or bound is
     * primitive, that no bound is a wildcard, and that no array is one of {@code void} or of a wildcard.
     * A type variable has to be the object of the JDK, because it is equal to no other one.
     *
     * @param type the type
     * @return the token
     * @throws IllegalArgumentException if the type is not built like the types of the JDK
     */
    public static TypeToken<?> of(Type type) {
        return new Detached<>(Types.canonical(type));
    }

    /**
     * Builds the token of a generic class with type arguments: {@code Map.class, String.class, Integer.class} gives
     * {@code Map<String, Integer>}. The bounds of the type parameters are not checked.
     *
     * @param rawType   the generic class
     * @param arguments one type for each type parameter of the class
     * @return the token
     * @throws IllegalArgumentException if the number of arguments is wrong, or one is primitive or not built like the
     *                                  types of the JDK
     */
    public static TypeToken<?> parameterized(Class<?> rawType, Type... arguments) {
        Checks.checkParameterNotNull(rawType, "rawType");
        Checks.checkParameterElementsNotNull(arguments, "arguments");
        Type[] canonical = new Type[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            canonical[i] = TypeChecks.checkParameterNotPrimitive(Types.canonical(arguments[i]), "arguments[" + i + "]");
        }
        return new Detached<>(Types.parameterized(rawType, canonical, null));
    }

    /**
     * Builds the token of a generic class with type arguments that are tokens. For generic code that gets the token of
     * an element and needs the one of the list.
     *
     * @param rawType   the generic class
     * @param arguments one token for each type parameter of the class
     * @return the token
     * @throws IllegalArgumentException if the number of arguments is wrong, or one is primitive
     */
    public static TypeToken<?> parameterized(Class<?> rawType, TypeToken<?>... arguments) {
        Checks.checkParameterElementsNotNull(arguments, "arguments");
        Type[] types = new Type[arguments.length];
        for (int i = 0; i < arguments.length; i++) {
            types[i] = arguments[i].type;
        }
        return parameterized(rawType, types);
    }

    /**
     * Returns the type in the form reflection uses.
     *
     * @return the type; equal to the one the JDK returns for the same type
     */
    public Type type() {
        return type;
    }

    /**
     * Returns the class without type arguments: {@code List} for {@code List<String>}.
     *
     * @return the class; for a wildcard or type variable, the class of its first upper bound
     */
    public Class<? super T> rawType() {
        @SuppressWarnings("unchecked") // a type is below its own class
        Class<? super T> rawType = (Class<? super T>) Types.rawType(type);
        return rawType;
    }

    /**
     * Returns the types between the angle brackets: {@code String} and {@code Integer} for
     * {@code Map<String, Integer>}.
     *
     * @return the type arguments in order, without those of a class around this one; empty if there are none, and for
     *         an array
     */
    public ImmutableList<TypeToken<?>> typeArguments() {
        if (type instanceof ParameterizedType parameterized) {
            // Not Detached::new: in the jar for Java 11, a method reference cannot reach what is private in another
            // class, also not in a nested one.
            return Lists.immutableOf(parameterized.getActualTypeArguments()).map(argument -> new Detached<>(argument));
        }
        return Lists.immutableOf();
    }

    /**
     * Returns the type of the elements of an array.
     *
     * @return the type of the elements, or empty if this is not an array
     */
    public Uncertain<TypeToken<?>> componentType() {
        return isArray() ? Uncertain.of(new Detached<>(Types.componentOf(type))) : Uncertain.empty();
    }

    /**
     * Returns the array type with this type as element: {@code String[]} for {@code String}.
     *
     * @return the array type; {@code int[]} for {@code int}
     * @throws IllegalStateException if this is {@code void} or a wildcard
     */
    public TypeToken<T[]> arrayOf() {
        if (type == void.class || type instanceof WildcardType) {
            throw new IllegalStateException("There is no array of " + this);
        }
        return new Detached<>(Types.arrayOf(type));
    }

    /**
     * Checks whether this is an array.
     *
     * @return whether it is an array, also of a generic type; never true for a wildcard, also if its bound is an array
     */
    public boolean isArray() {
        return Types.isArray(type);
    }

    /**
     * Checks whether this is a primitive type such as {@code int}.
     *
     * @return whether it is primitive; also true for {@code void}
     */
    public boolean isPrimitive() {
        return Types.isPrimitive(type);
    }

    /**
     * Turns a primitive type into its wrapper class: {@code int} into {@code Integer}, and {@code void}
     * into {@code Void}.
     *
     * @return the wrapper class, or this token if the type is not primitive
     */
    public TypeToken<T> wrap() {
        return convert(WRAPPERS);
    }

    /**
     * Turns a wrapper class into its primitive type: {@code Integer} into {@code int}, and {@code Void}
     * into {@code void}.
     *
     * @return the primitive type, or this token if the type is not a wrapper class
     */
    public TypeToken<T> unwrap() {
        return convert(PRIMITIVES);
    }

    /**
     * Checks whether a value of this type can be used where another type is expected.
     *
     * @param supertype the expected type
     * @return whether this type is the same or a subtype
     */
    public boolean isSubtypeOf(TypeToken<?> supertype) {
        Checks.checkParameterNotNull(supertype, "supertype");
        return Subtyping.isSubtype(type, supertype.type);
    }

    /**
     * Checks whether a value of this type can be used where another type is expected.
     *
     * @param supertype the expected type
     * @return whether this type is the same or a subtype
     * @throws IllegalArgumentException if the type is not built like the types of the JDK
     */
    public boolean isSubtypeOf(Type supertype) {
        return Subtyping.isSubtype(type, Types.canonical(supertype));
    }

    /**
     * Checks whether a value of another type can be used where this type is expected.
     *
     * @param subtype the other type
     * @return whether the other type is the same or a subtype
     */
    public boolean isSupertypeOf(TypeToken<?> subtype) {
        Checks.checkParameterNotNull(subtype, "subtype");
        return Subtyping.isSubtype(subtype.type, type);
    }

    /**
     * Checks whether a value of another type can be used where this type is expected.
     *
     * @param subtype the other type
     * @return whether the other type is the same or a subtype
     * @throws IllegalArgumentException if the type is not built like the types of the JDK
     */
    public boolean isSupertypeOf(Type subtype) {
        return Subtyping.isSubtype(Types.canonical(subtype), type);
    }

    /**
     * Returns a superclass or interface with its type arguments: {@code List<String>} for {@code ArrayList<String>} and
     * {@code List.class}.
     *
     * @param superclass the superclass or interface
     * @return the supertype; without type arguments if this type is raw
     * @throws IllegalArgumentException if it is not a supertype of this type
     */
    public TypeToken<? super T> supertype(Class<? super T> superclass) {
        TypeChecks.checkParameterSupertype(superclass, this, "superclass");
        return new Detached<>(TypeResolver.supertype(type, superclass).orElseThrow());
    }

    /**
     * Replaces the type variables of a member by what they are in this type: on {@code List<String>}, the return type
     * {@code E} of {@code List.get} becomes {@code String}.
     *
     * <p>Variables this type says nothing about stay, for example those of a generic method. A raw type says
     * nothing about any variable, also not about those of its supertypes.
     *
     * <p>If a variable is a wildcard here, it stays one only where it is a type argument itself. As a bound, as the
     * element of an array and outside of angle brackets it becomes its upper bound: on {@code List<? extends Number>},
     * {@code E} becomes {@code Number}, and {@code Collection<? extends E>} becomes
     * {@code Collection<? extends Number>}.
     *
     * @param type a type used in this class or a supertype, for example of a field
     * @return the type with the variables replaced
     * @throws IllegalArgumentException if the type is not built like the types of the JDK
     */
    public TypeToken<?> resolve(Type type) {
        Type resolved = TypeResolver.of(this.type).substitute(Types.canonical(type));
        return new Detached<>(TypeResolver.outsideArgument(resolved));
    }

    /**
     * Checks whether a value has this type. Type arguments do not exist at run time and are not checked: a
     * {@code List<Integer>} counts as a {@code List<String>}.
     *
     * @param value the value
     * @return whether it has the raw type; {@code 5} has the type {@code int}, and nothing has the type {@code void}
     */
    public boolean isInstance(Object value) {
        Checks.checkParameterNotNull(value, "value");
        // Nothing is a Void, so void needs no case of its own.
        return wrap().rawType().isInstance(value);
    }

    /**
     * Casts a value to this type, for example one that was read from a config. Checks as much as
     * {@link #isInstance(Object)}.
     *
     * @param value the value
     * @return the value, or a failure with the code {@link TypeErrorCode#WRONG_TYPE} that names both types
     */
    public Result<T> cast(Object value) {
        if (!isInstance(value)) {
            return Result.failure(Error.of(TypeErrorCode.WRONG_TYPE,
                    "expected " + this + ", but got " + value.getClass().getTypeName()));
        }
        @SuppressWarnings("unchecked") // checked as far as it is possible at run time
        T result = (T) value;
        return Result.success(result);
    }

    /**
     * Returns an equal token that is not a class of the mod that wrote it.
     *
     * <p>Only needed if the token of a type of the JDK or of this library has to be kept longer than the mod. It does
     * not help if the type itself belongs to the mod.
     *
     * @return the token to keep, or this one if it is already safe
     */
    public TypeToken<T> detached() {
        return this instanceof Detached ? this : new Detached<>(type);
    }

    /**
     * Compares the types that are named.
     *
     * @param other the object to compare with
     * @return whether it is a token of the same type
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof TypeToken<?> token && type.equals(token.type);
    }

    /**
     * Returns the hash code of the type.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return type.hashCode();
    }

    /**
     * Returns the type with full class names.
     *
     * @return the text, for example {@code java.util.List<java.lang.String>}
     */
    @Override
    public String toString() {
        return type.getTypeName();
    }

    private TypeToken<T> convert(ImmutableMap<Type, Type> types) {
        Type converted = types.getOrDefault(type, type);
        return converted == type ? this : new Detached<>(converted);
    }

    /** The token of every factory method. It is a class of the library and holds nothing but the type. */
    private static final class Detached<T> extends TypeToken<T> {

        /** The type has to be canonical. */
        private Detached(Type type) {
            super(type);
        }
    }
}
