package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.functional.function.Function;
import dev.nyven.nyktos.core.functional.predicate.Predicate;
import dev.nyven.nyktos.core.functional.supplier.ThrowingSupplier;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.type.TypeToken;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

/**
 * Searches the fields, methods and constructors of a class and its supertypes. Members that the compiler added, which
 * are synthetic, are never found.
 *
 * <p>If a class that a member uses does not exist, every method fails with {@link ReflectErrorCode#MISSING_CLASS}.
 */
final class MemberSearch {

    private MemberSearch() {
    }

    /**
     * Finds the first field with a name, in the order of {@link #fields(Class)}.
     *
     * @param owner the class to start with
     * @param names translates the name for each class
     * @param name  the name before the translation
     * @return the field, or a failure with {@link ReflectErrorCode#NO_SUCH_MEMBER}
     */
    static Result<Field> field(Class<?> owner, MemberNames names, String name) {
        return findFirst(fieldOrder(owner), type -> {
            String translated = Checks.checkReturnedNotNull(names.field(type, name), "names");
            return declaredFields(type).map(fields -> fields.find(field -> field.getName().equals(translated)));
        }).flatMap(found -> found.result(() -> noSuchMember(owner, "field '" + name + "'")));
    }

    /**
     * Finds the first method with a name and exactly these parameter classes, in the order of {@link #methods(Class)}.
     *
     * @param owner      the class to start with
     * @param names      translates the name for each class
     * @param name       the name before the translation
     * @param parameters the parameter classes
     * @return the method, or a failure with {@link ReflectErrorCode#NO_SUCH_MEMBER}
     */
    static Result<Method> method(Class<?> owner, MemberNames names, String name, ImmutableList<Class<?>> parameters) {
        return findFirst(methodOrder(owner), type -> {
            String translated = Checks.checkReturnedNotNull(names.method(type, name, parameters), "names");
            return declaredMethods(type, owner).map(methods -> methods.find(method ->
                    method.getName().equals(translated) && hasParameters(method, parameters)));
        }).flatMap(found -> found.result(
                () -> noSuchMember(owner, "method '" + name + parameterText(parameters) + "'")));
    }

    /**
     * Finds the constructor with exactly these parameter classes. Supertypes are not searched.
     *
     * @param owner      the class
     * @param parameters the parameter classes
     * @return the constructor, or a failure with {@link ReflectErrorCode#NO_SUCH_MEMBER}
     */
    static Result<Constructor<?>> constructor(Class<?> owner, ImmutableList<Class<?>> parameters) {
        return constructors(owner)
                .map(all -> all.find(found -> hasParameters(found, parameters)))
                .flatMap(found -> found.result(() -> noSuchMember(owner, "constructor " + parameterText(parameters))));
    }

    /**
     * Lists all fields in the order in which Java looks for a field: the class, then its interfaces with theirs, then
     * the same for its superclass. Each interface is visited once.
     *
     * @param owner the class to start with
     * @return the fields; the order inside of one class is the one of the JDK
     */
    static Result<ImmutableList<Field>> fields(Class<?> owner) {
        return collect(fieldOrder(owner), MemberSearch::declaredFields);
    }

    /**
     * Lists all methods: those of the class, then of its superclasses, then of all interfaces. Each interface is
     * visited once. Static methods of an interface are only listed if it is the class to start with, because Java does
     * not inherit them.
     *
     * @param owner the class to start with
     * @return the methods; the order inside of one class is the one of the JDK
     */
    static Result<ImmutableList<Method>> methods(Class<?> owner) {
        return collect(methodOrder(owner), type -> declaredMethods(type, owner));
    }

    /**
     * Lists the constructors of a class.
     *
     * @param owner the class
     * @return the constructors
     */
    static Result<ImmutableList<Constructor<?>>> constructors(Class<?> owner) {
        return read(owner.getTypeName(), () -> Lists.<Constructor<?>>immutableOf(owner.getDeclaredConstructors())
                .filter(constructor -> !constructor.isSynthetic()));
    }

    /**
     * Describes a member that was found and checks whether it is what the caller asked for.
     *
     * @param member    the field or method
     * @param owner     the type it was searched in
     * @param isStatic  whether it has to be static
     * @param requested the type it has to have
     * @param accepts   whether the declared type fits the requested one
     * @return the description, or a failure with {@link ReflectErrorCode#MISSING_CLASS},
     *         {@link ReflectErrorCode#WRONG_KIND} or {@link ReflectErrorCode#TYPE_MISMATCH}
     */
    static Result<MemberInfo> fitting(Member member, TypeToken<?> owner, boolean isStatic, RequestedType requested,
            Predicate<TypeToken<?>> accepts) {
        return described(member, owner)
                .filter(info -> info.isStatic() == isStatic,
                        info -> Error.of(ReflectErrorCode.WRONG_KIND, "'" + info
                                + (isStatic ? "' is not static, but was searched as static"
                                        : "' is static, but was searched as not static")))
                .filter(info -> accepts.test(info.type()),
                        info -> Error.of(ReflectErrorCode.TYPE_MISMATCH,
                                "'" + info + "' has the type " + info.type() + ", not " + requested));
    }

    /**
     * Describes a member that was found, as it is seen from the type it was searched in.
     *
     * @param member the field, method or constructor
     * @param owner  the type it was searched in
     * @return the description, or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     */
    static Result<MemberInfo> described(Member member, TypeToken<?> owner) {
        return read(owner.toString(), () -> MemberInfo.of(member, owner));
    }

    /**
     * Reads something about a class from the JDK, which fails if another class that is needed for it does not exist.
     *
     * @param subject the class that is read, for the message
     * @param code    reads it
     * @param <V>     the type of the answer
     * @return the answer, or a failure with {@link ReflectErrorCode#MISSING_CLASS}
     */
    static <V> Result<V> read(String subject, ThrowingSupplier<? extends V, ClassNotFoundException> code) {
        try {
            return Result.success(code.get());
        } catch (ClassNotFoundException | NoClassDefFoundError | TypeNotPresentException missing) {
            // The JDK writes some of the names with slashes.
            return Result.failure(Error.of(ReflectErrorCode.MISSING_CLASS, "A class that '" + subject
                    + "' needs does not exist: " + String.valueOf(missing.getMessage()).replace('/', '.'), missing));
        }
    }

    /** The class, then its interfaces, then the same for its superclass. */
    private static ImmutableList<Class<?>> fieldOrder(Class<?> owner) {
        return classes(owner).flatMap(MemberSearch::withInterfaces).distinct();
    }

    /** The class, its superclasses, then all interfaces. */
    private static ImmutableList<Class<?>> methodOrder(Class<?> owner) {
        return classes(owner).mutable().addAll(fieldOrder(owner)).distinct().immutable();
    }

    /** A class and all its superclasses. */
    private static ImmutableList<Class<?>> classes(Class<?> owner) {
        MutableList<Class<?>> classes = Lists.of();
        for (Class<?> type = owner; type != null; type = type.getSuperclass()) {
            classes.add(type);
        }
        return classes.immutable();
    }

    /** A class or interface, then each of its interfaces followed by those it extends. Some can appear twice. */
    private static ImmutableList<Class<?>> withInterfaces(Class<?> type) {
        return Lists.<Class<?>>of(type)
                .addAll(Lists.<Class<?>>immutableOf(type.getInterfaces()).flatMap(MemberSearch::withInterfaces))
                .immutable();
    }

    /** The fields of one class, without those the compiler added. */
    private static Result<ImmutableList<Field>> declaredFields(Class<?> type) {
        return read(type.getTypeName(),
                () -> Lists.immutableOf(type.getDeclaredFields()).filter(field -> !field.isSynthetic()));
    }

    /** The methods of one class that the class to start with has too, without those the compiler added. */
    private static Result<ImmutableList<Method>> declaredMethods(Class<?> type, Class<?> owner) {
        boolean inherits = type == owner || !type.isInterface();
        return read(type.getTypeName(), () -> Lists.immutableOf(type.getDeclaredMethods()).filter(method ->
                !method.isSynthetic() && (inherits || !Modifier.isStatic(method.getModifiers()))));
    }

    /** Whether a method or constructor has exactly these parameter classes. */
    private static boolean hasParameters(Executable executable, ImmutableList<Class<?>> parameters) {
        return Lists.immutableOf(executable.getParameterTypes()).equals(parameters);
    }

    /** Searches one class after the other, and stops at the first one that has the member or cannot be read. */
    private static <M> Result<Uncertain<M>> findFirst(ImmutableList<Class<?>> types,
            Function<Class<?>, Result<Uncertain<M>>> search) {
        for (Class<?> type : types) {
            Result<Uncertain<M>> found = search.apply(type);
            if (!(found instanceof Result.Success<Uncertain<M>> success) || success.value().present()) {
                return found;
            }
        }
        return Result.success(Uncertain.empty());
    }

    /**
     * Puts the members of many classes into one list. Stops at the first class that cannot be read, so that the failure
     * has the code of that class and not the one of a combined error.
     */
    private static <M> Result<ImmutableList<M>> collect(ImmutableList<Class<?>> types,
            Function<Class<?>, Result<ImmutableList<M>>> members) {
        MutableList<M> all = Lists.of();
        for (Class<?> type : types) {
            switch (members.apply(type)) {
                case Result.Success<ImmutableList<M>> success -> all.addAll(success.value());
                case Result.Failure<ImmutableList<M>> failure -> {
                    return failure;
                }
            }
        }
        return Result.success(all.immutable());
    }

    /** The error of a search that found nothing. */
    private static Error noSuchMember(Class<?> owner, String member) {
        return Error.of(ReflectErrorCode.NO_SUCH_MEMBER, "'" + owner.getTypeName() + "' has no " + member);
    }

    /** Parameter classes as they stand behind the name of a method. */
    private static String parameterText(ImmutableList<Class<?>> parameters) {
        return "(" + parameters.map(Class::getTypeName).join(", ") + ")";
    }
}
