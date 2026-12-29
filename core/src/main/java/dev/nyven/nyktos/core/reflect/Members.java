package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.type.TypeToken;
import java.lang.reflect.Member;

/**
 * Finds the fields, methods and constructors of a class, also private ones, and returns handles to use them.
 *
 * <pre>{@code
 * private static final Members<Shop> SHOP = Members.of(Shop.class);
 * private static final FieldHandle<Shop, Integer> NEXT_ID = SHOP.field("nextId", int.class).orElseThrow();
 * private static final Invoker2<Shop, Player, Unit> CLOSE =
 *         SHOP.method("close", Unit.class, Player.class).orElseThrow();
 *
 * Result<Integer> id = NEXT_ID.get(shop);
 * CLOSE.invoke(shop, player);
 * }</pre>
 *
 * <p><b>The search runs at once and is the slow part.</b> Create a handle once and keep it. A member that does not
 * exist is then noticed when the mod starts and not at the first use. What a mod does about it is its decision:
 *
 * <pre>{@code
 * SHOP.field("nextId", int.class).orElseThrow();                                   // the mod cannot run without it
 * SHOP.field("nextId", int.class).recover(e -> SHOP.field("lastId", int.class));   // it may have another name
 * Lazy.of(() -> SHOP.field("nextId", int.class));                                  // searched at the first use
 * }</pre>
 *
 * <p><b>Keep handles in the mod that created them</b>, for example in a static field of it. A handle, its description
 * and this object hold the class they are about. The library itself keeps none of them, so there is no cache to clean
 * when a mod is reloaded. A handle that another mod or a server-wide map keeps holds the whole mod in memory, if the
 * class belongs to it. A handle for a class of the server does not, also not if it was found with a {@link TypeToken}
 * or {@link MemberNames} of the mod. Only this object holds the names it was given.
 *
 * <p><b>Where it searches.</b>
 *
 * <ul>
 *   <li>Fields: in the class, its interfaces, then the same for its superclass.
 *   <li>Methods: in the class, its superclasses, then all interfaces. Name and parameter classes must be exactly the
 *       declared ones: {@code int.class} and {@code Integer.class} are different, and a parameter {@code T} is
 *       {@code Object.class} or its bound. {@code String...} is {@code String[].class} and gets an array. Static
 *       methods of an interface are only found with {@code Members} of that interface, because Java does not inherit
 *       them. For an interface, the methods of {@code Object} are not found.
 *   <li>Constructors: only in the class itself. For an inner class that is not static, the first parameter is the
 *       surrounding class.
 * </ul>
 *
 * <p>Interfaces are searched in the order in which they are declared, each one followed by those it extends. The first
 * field with the name counts, and the first method with the name and parameter classes. If that one has the wrong type,
 * or is static when it should not be, the search fails and does not go on. For a hidden one of a superclass, use
 * {@code Members} of that class. Members that the compiler added are never found or listed, for example the method of
 * a lambda.
 *
 * <p><b>Types.</b> A field must have exactly the requested type, because it can be read and written. A method may
 * return a subtype. A primitive type and its wrapper class are the same here, so {@code int.class} gives a handle for
 * {@code Integer}. A type given as a class is compared without type arguments: {@code List.class} fits a
 * {@code List<String>}, but the elements are then unknown to the compiler. Use a {@link TypeToken} to keep them; it is
 * always compared with type arguments, so for a field {@code TypeToken.of(List.class)} fits only a plain {@code List}.
 * For a method that returns nothing, the type is {@code Unit.class}; {@code Void.class} does not fit.
 *
 * <p><b>Limits.</b> What is not public in the classes of the JDK cannot be opened on newer Java versions, see
 * {@link ReflectErrorCode#INACCESSIBLE}. On Java 11 it works, with a warning in the console. A method can have at most
 * five parameters; for more, use {@link MemberInfo#member()} of the JDK.
 *
 * @param <O> the class whose members are searched
 */
public final class Members<O> {

    private final TypeToken<O> owner;
    private final MemberNames names;

    private Members(TypeToken<O> owner, MemberNames names) {
        // A token made with {} is a class of the mod and would keep it in memory.
        this.owner = Checks.checkParameterNotNull(owner, "owner").detached();
        this.names = Checks.checkParameterNotNull(names, "names");
    }

    /**
     * Gives access to the members of a class. Nothing is searched yet.
     *
     * @param owner the class
     * @param <O>   the type of the class
     * @return the access to its members; names are used as they are written
     */
    public static <O> Members<O> of(Class<O> owner) {
        return of(owner, NamesAsWritten.INSTANCE);
    }

    /**
     * Gives access to the members of a class whose names differ between platforms, for example one of Minecraft.
     *
     * @param owner the class
     * @param names translates every name before it is searched
     * @param <O>   the type of the class
     * @return the access to its members
     */
    public static <O> Members<O> of(Class<O> owner, MemberNames names) {
        return new Members<>(TypeToken.of(owner), names);
    }

    /**
     * Gives access to the members of a type with type arguments. In {@code Box<String>}, a field {@code T value} has
     * the type {@code String}.
     *
     * @param owner the type
     * @param <O>   the type
     * @return the access to its members; names are used as they are written
     */
    public static <O> Members<O> of(TypeToken<O> owner) {
        return of(owner, NamesAsWritten.INSTANCE);
    }

    /**
     * Gives access to the members of a type with type arguments whose names differ between platforms.
     *
     * @param owner the type
     * @param names translates every name before it is searched
     * @param <O>   the type
     * @return the access to its members
     */
    public static <O> Members<O> of(TypeToken<O> owner, MemberNames names) {
        return new Members<>(owner, names);
    }

    /**
     * Gives access to the members of a class that the code cannot name, for example a private nested class. The class
     * is loaded but not initialized.
     *
     * <p>Its type is not known to the compiler, so every object is accepted as one of this class. A wrong one causes a
     * {@link ClassCastException}. As parameter class of a method, use {@code owner().rawType()}.
     *
     * @param className the full name, with {@code $} in front of a nested class, for example
     *                  {@code com.example.Shop$Item}
     * @param loader    the class loader that finds the class; the one of a class next to it is right
     * @return the access to its members, or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     * @throws IllegalArgumentException if {@code className} is empty
     */
    public static Result<Members<Object>> named(String className, ClassLoader loader) {
        return named(className, loader, NamesAsWritten.INSTANCE);
    }

    /**
     * Gives access to the members of a class that the code cannot name and whose names differ between platforms.
     *
     * @param className the full name as in {@link #named(String, ClassLoader)}
     * @param loader    the class loader that finds the class
     * @param names     translates the name of the class and every name that is searched
     * @return the access to its members, or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     * @throws IllegalArgumentException if {@code className} is empty
     */
    public static Result<Members<Object>> named(String className, ClassLoader loader, MemberNames names) {
        Checks.checkParameterNotEmpty(className, "className");
        Checks.checkParameterNotNull(loader, "loader");
        Checks.checkParameterNotNull(names, "names");
        String translated = Checks.checkReturnedNotNull(names.type(className), "names");
        return MemberSearch.read(className, () -> Class.forName(translated, false, loader)).map(type -> {
            @SuppressWarnings("unchecked") // every object is accepted, and the handles check it when they are used
            Class<Object> owner = (Class<Object>) type;
            return of(owner, names);
        });
    }

    /**
     * Returns the type whose members are searched.
     *
     * @return the type
     */
    public TypeToken<O> owner() {
        return owner;
    }

    /**
     * Finds a field that is not static.
     *
     * @param name the name of the field
     * @param type the type of the field, without type arguments
     * @param <V>  the type of the field
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code type} is {@code void}
     */
    public <V> Result<FieldHandle<O, V>> field(String name, Class<V> type) {
        return FieldTarget.named(owner, names, Checks.checkParameterNotEmpty(name, "name"), false,
                RequestedType.of(type, "type")).map(FieldHandle::new);
    }

    /**
     * Finds a field that is not static and whose type has type arguments.
     *
     * @param name the name of the field
     * @param type the type of the field, for example {@code List<String>}
     * @param <V>  the type of the field
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code type} is {@code void}
     */
    public <V> Result<FieldHandle<O, V>> field(String name, TypeToken<V> type) {
        return FieldTarget.named(owner, names, Checks.checkParameterNotEmpty(name, "name"), false,
                RequestedType.of(type, "type")).map(FieldHandle::new);
    }

    /**
     * Returns the handle of a field that {@link #fields()} listed or that another handle of this type describes.
     *
     * <p>Its type is only known at run time, so the compiler lets the field be read but not written. To write it,
     * search it by name with its type.
     *
     * @param field a field of this type that is not static
     * @return the handle, or a failure with {@link ReflectErrorCode#INACCESSIBLE}
     * @throws IllegalArgumentException if it is no field, is static, or was listed for another type
     */
    public Result<FieldHandle<O, ?>> field(MemberInfo field) {
        Checks.checkParameterNotNull(field, "field");
        return FieldTarget.listed(owner, field, false).map(FieldHandle::new);
    }

    /**
     * Finds a static field.
     *
     * @param name the name of the field
     * @param type the type of the field, without type arguments
     * @param <V>  the type of the field
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code type} is {@code void}
     */
    public <V> Result<StaticFieldHandle<V>> staticField(String name, Class<V> type) {
        return FieldTarget.named(owner, names, Checks.checkParameterNotEmpty(name, "name"), true,
                RequestedType.of(type, "type")).map(StaticFieldHandle::new);
    }

    /**
     * Finds a static field whose type has type arguments.
     *
     * @param name the name of the field
     * @param type the type of the field, for example {@code List<String>}
     * @param <V>  the type of the field
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code type} is {@code void}
     */
    public <V> Result<StaticFieldHandle<V>> staticField(String name, TypeToken<V> type) {
        return FieldTarget.named(owner, names, Checks.checkParameterNotEmpty(name, "name"), true,
                RequestedType.of(type, "type")).map(StaticFieldHandle::new);
    }

    /**
     * Returns the handle of a static field that {@link #fields()} listed or that another handle of this type describes.
     *
     * @param field a static field of this type
     * @return the handle, or a failure with {@link ReflectErrorCode#INACCESSIBLE}
     * @throws IllegalArgumentException if it is no field, is not static, or was listed for another type
     */
    public Result<StaticFieldHandle<?>> staticField(MemberInfo field) {
        Checks.checkParameterNotNull(field, "field");
        return FieldTarget.listed(owner, field, true).map(StaticFieldHandle::new);
    }

    /**
     * Finds a method without parameters that is not static.
     *
     * @param name    the name of the method
     * @param returns the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param <R>     the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <R> Result<Invoker1<O, R>> method(String name, Class<R> returns) {
        return call(name, RequestedType.of(returns, "returns"), false).map(Invoker1::new);
    }

    /**
     * Finds a method without parameters that is not static, whose return type has type arguments.
     *
     * @param name    the name of the method
     * @param returns the type it returns, or a supertype, for example {@code List<String>}
     * @param <R>     the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <R> Result<Invoker1<O, R>> method(String name, TypeToken<R> returns) {
        return call(name, RequestedType.of(returns, "returns"), false).map(Invoker1::new);
    }

    /**
     * Finds a method with one parameter that is not static.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param <A1>       the type of the first parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, R> Result<Invoker2<O, A1, R>> method(String name, Class<R> returns, Class<A1> parameter1) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1).map(Invoker2::new);
    }

    /**
     * Finds a method with one parameter that is not static, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param <A1>       the type of the first parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, R> Result<Invoker2<O, A1, R>> method(String name, TypeToken<R> returns, Class<A1> parameter1) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1).map(Invoker2::new);
    }

    /**
     * Finds a method with two parameters that is not static.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, R> Result<Invoker3<O, A1, A2, R>> method(String name, Class<R> returns, Class<A1> parameter1,
            Class<A2> parameter2) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2).map(Invoker3::new);
    }

    /**
     * Finds a method with two parameters that is not static, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, R> Result<Invoker3<O, A1, A2, R>> method(String name, TypeToken<R> returns, Class<A1> parameter1,
            Class<A2> parameter2) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2).map(Invoker3::new);
    }

    /**
     * Finds a method with three parameters that is not static.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, R> Result<Invoker4<O, A1, A2, A3, R>> method(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3)
                .map(Invoker4::new);
    }

    /**
     * Finds a method with three parameters that is not static, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, R> Result<Invoker4<O, A1, A2, A3, R>> method(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3)
                .map(Invoker4::new);
    }

    /**
     * Finds a method with four parameters that is not static.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, R> Result<Invoker5<O, A1, A2, A3, A4, R>> method(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3, parameter4)
                .map(Invoker5::new);
    }

    /**
     * Finds a method with four parameters that is not static, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, R> Result<Invoker5<O, A1, A2, A3, A4, R>> method(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3, parameter4)
                .map(Invoker5::new);
    }

    /**
     * Finds a method with five parameters that is not static.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param parameter5 the class of the fifth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <A5>       the type of the fifth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, A5, R> Result<Invoker6<O, A1, A2, A3, A4, A5, R>> method(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4,
            Class<A5> parameter5) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3, parameter4,
                parameter5).map(Invoker6::new);
    }

    /**
     * Finds a method with five parameters that is not static, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param parameter5 the class of the fifth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <A5>       the type of the fifth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, A5, R> Result<Invoker6<O, A1, A2, A3, A4, A5, R>> method(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4,
            Class<A5> parameter5) {
        return call(name, RequestedType.of(returns, "returns"), false, parameter1, parameter2, parameter3, parameter4,
                parameter5).map(Invoker6::new);
    }

    /**
     * Finds a static method without parameters.
     *
     * @param name    the name of the method
     * @param returns the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param <R>     the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <R> Result<Invoker0<R>> staticMethod(String name, Class<R> returns) {
        return call(name, RequestedType.of(returns, "returns"), true).map(Invoker0::new);
    }

    /**
     * Finds a static method without parameters, whose return type has type arguments.
     *
     * @param name    the name of the method
     * @param returns the type it returns, or a supertype, for example {@code List<String>}
     * @param <R>     the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <R> Result<Invoker0<R>> staticMethod(String name, TypeToken<R> returns) {
        return call(name, RequestedType.of(returns, "returns"), true).map(Invoker0::new);
    }

    /**
     * Finds a static method with one parameter.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param <A1>       the type of the first parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, R> Result<Invoker1<A1, R>> staticMethod(String name, Class<R> returns, Class<A1> parameter1) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1).map(Invoker1::new);
    }

    /**
     * Finds a static method with one parameter, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param <A1>       the type of the first parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, R> Result<Invoker1<A1, R>> staticMethod(String name, TypeToken<R> returns, Class<A1> parameter1) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1).map(Invoker1::new);
    }

    /**
     * Finds a static method with two parameters.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, R> Result<Invoker2<A1, A2, R>> staticMethod(String name, Class<R> returns, Class<A1> parameter1,
            Class<A2> parameter2) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2).map(Invoker2::new);
    }

    /**
     * Finds a static method with two parameters, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, R> Result<Invoker2<A1, A2, R>> staticMethod(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2).map(Invoker2::new);
    }

    /**
     * Finds a static method with three parameters.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, R> Result<Invoker3<A1, A2, A3, R>> staticMethod(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3)
                .map(Invoker3::new);
    }

    /**
     * Finds a static method with three parameters, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, R> Result<Invoker3<A1, A2, A3, R>> staticMethod(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3)
                .map(Invoker3::new);
    }

    /**
     * Finds a static method with four parameters.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, R> Result<Invoker4<A1, A2, A3, A4, R>> staticMethod(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3, parameter4)
                .map(Invoker4::new);
    }

    /**
     * Finds a static method with four parameters, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, R> Result<Invoker4<A1, A2, A3, A4, R>> staticMethod(String name, TypeToken<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3, parameter4)
                .map(Invoker4::new);
    }

    /**
     * Finds a static method with five parameters.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype; {@code Unit.class} for {@code void}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param parameter5 the class of the fifth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <A5>       the type of the fifth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, A5, R> Result<Invoker5<A1, A2, A3, A4, A5, R>> staticMethod(String name, Class<R> returns,
            Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4,
            Class<A5> parameter5) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3, parameter4,
                parameter5).map(Invoker5::new);
    }

    /**
     * Finds a static method with five parameters, whose return type has type arguments.
     *
     * @param name       the name of the method
     * @param returns    the type it returns, or a supertype, for example {@code List<String>}
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param parameter5 the class of the fifth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <A5>       the type of the fifth parameter
     * @param <R>        the type of the result
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     * @throws IllegalArgumentException if {@code name} is empty or {@code returns} is {@code void}
     */
    public <A1, A2, A3, A4, A5, R> Result<Invoker5<A1, A2, A3, A4, A5, R>> staticMethod(String name,
            TypeToken<R> returns, Class<A1> parameter1, Class<A2> parameter2, Class<A3> parameter3,
            Class<A4> parameter4, Class<A5> parameter5) {
        return call(name, RequestedType.of(returns, "returns"), true, parameter1, parameter2, parameter3, parameter4,
                parameter5).map(Invoker5::new);
    }

    /**
     * Finds the constructor without parameters.
     *
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public Result<Invoker0<O>> constructor() {
        return create().map(Invoker0::new);
    }

    /**
     * Finds the constructor with one parameter.
     *
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param <A1>       the type of the first parameter
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public <A1> Result<Invoker1<A1, O>> constructor(Class<A1> parameter1) {
        return create(parameter1).map(Invoker1::new);
    }

    /**
     * Finds the constructor with two parameters.
     *
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public <A1, A2> Result<Invoker2<A1, A2, O>> constructor(Class<A1> parameter1, Class<A2> parameter2) {
        return create(parameter1, parameter2).map(Invoker2::new);
    }

    /**
     * Finds the constructor with three parameters.
     *
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public <A1, A2, A3> Result<Invoker3<A1, A2, A3, O>> constructor(Class<A1> parameter1, Class<A2> parameter2,
            Class<A3> parameter3) {
        return create(parameter1, parameter2, parameter3).map(Invoker3::new);
    }

    /**
     * Finds the constructor with four parameters.
     *
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public <A1, A2, A3, A4> Result<Invoker4<A1, A2, A3, A4, O>> constructor(Class<A1> parameter1, Class<A2> parameter2,
            Class<A3> parameter3, Class<A4> parameter4) {
        return create(parameter1, parameter2, parameter3, parameter4).map(Invoker4::new);
    }

    /**
     * Finds the constructor with five parameters.
     *
     * @param parameter1 the class of the first parameter, exactly as it is declared
     * @param parameter2 the class of the second parameter
     * @param parameter3 the class of the third parameter
     * @param parameter4 the class of the fourth parameter
     * @param parameter5 the class of the fifth parameter
     * @param <A1>       the type of the first parameter
     * @param <A2>       the type of the second parameter
     * @param <A3>       the type of the third parameter
     * @param <A4>       the type of the fourth parameter
     * @param <A5>       the type of the fifth parameter
     * @return the handle, or a failure with one of the codes for the search, see {@link ReflectErrorCode}
     */
    public <A1, A2, A3, A4, A5> Result<Invoker5<A1, A2, A3, A4, A5, O>> constructor(Class<A1> parameter1,
            Class<A2> parameter2, Class<A3> parameter3, Class<A4> parameter4, Class<A5> parameter5) {
        return create(parameter1, parameter2, parameter3, parameter4, parameter5).map(Invoker5::new);
    }

    /**
     * Lists all fields, for example to find those with an annotation:
     *
     * <pre>{@code
     * for (MemberInfo info : members.fields().orElseThrow()) {
     *     if (info.annotation(Range.class).present()) {
     *         Result<FieldHandle<Settings, ?>> field = members.field(info);
     *     }
     * }
     * }</pre>
     *
     * @return the static and other fields of the class and all supertypes, in the order in which they are searched,
     *         also those that are hidden by another one with the same name; the order inside of one class is not
     *         defined; or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     */
    public Result<ImmutableList<MemberInfo>> fields() {
        return describe(MemberSearch.fields(owner.rawType()));
    }

    /**
     * Lists all methods, for example to find those with an annotation. For a handle, search the method with its
     * {@link MemberInfo#name()} and {@link MemberInfo#parameterClasses()}. If a subclass declares the same method, that
     * one is found; {@code Members} of the declaring class finds the other one.
     *
     * @return the static and other methods of the class and all supertypes, in the order in which they are searched,
     *         also those that a subclass overrides, but no static ones of an interface that is a supertype; the order
     *         inside of one class is not defined; or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     */
    public Result<ImmutableList<MemberInfo>> methods() {
        return describe(MemberSearch.methods(owner.rawType()));
    }

    /**
     * Lists the constructors of the class.
     *
     * @return the constructors, in no defined order, or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     */
    public Result<ImmutableList<MemberInfo>> constructors() {
        return describe(MemberSearch.constructors(owner.rawType()));
    }

    private Result<CallTarget> call(String name, RequestedType returns, boolean isStatic, Class<?>... parameters) {
        Checks.checkParameterNotEmpty(name, "name");
        Checks.checkParameterElementsNotNull(parameters, "parameters");
        return CallTarget.method(owner, names, name, isStatic, returns, Lists.immutableOf(parameters));
    }

    private Result<CallTarget> create(Class<?>... parameters) {
        Checks.checkParameterElementsNotNull(parameters, "parameters");
        return CallTarget.constructor(owner, Lists.immutableOf(parameters));
    }

    /** Describes members as they are seen from the owner. */
    private Result<ImmutableList<MemberInfo>> describe(Result<? extends ImmutableList<? extends Member>> members) {
        return members.flatMap(found -> MemberSearch.read(owner.toString(),
                () -> found.map(member -> MemberInfo.of(member, owner))));
    }

    /** For classes whose names are the same everywhere. */
    private static final class NamesAsWritten implements MemberNames {

        private static final MemberNames INSTANCE = new NamesAsWritten();

        /** Returns the name unchanged. */
        @Override
        public String type(String className) {
            return className;
        }

        /** Returns the name unchanged. */
        @Override
        public String field(Class<?> declaringClass, String name) {
            return name;
        }

        /** Returns the name unchanged. */
        @Override
        public String method(Class<?> declaringClass, String name, ImmutableList<Class<?>> parameters) {
            return name;
        }
    }
}
