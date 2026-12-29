package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.type.TypeToken;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Type;
import org.jetbrains.annotations.Nullable;

/**
 * Describes a field, method or constructor: its name, types and annotations.
 *
 * <p>Types are seen from the class the member was searched in: for {@code Members} of {@code Box<String>}, a field
 * {@code T value} has the type {@code String}. If the type arguments are unknown, as for {@code Box.class}, it stays
 * {@code T}.
 *
 * <p>Two descriptions are equal if they are about the same member, searched in the same type. Like a handle, it keeps
 * the class in memory, see {@link Members}.
 */
public final class MemberInfo {

    private final Member member;
    private final TypeToken<?> owner;
    private final TypeToken<?> declaringType;
    private final TypeToken<?> type;
    private final ImmutableList<TypeToken<?>> parameterTypes;

    private MemberInfo(Member member, TypeToken<?> owner, TypeToken<?> declaringType, TypeToken<?> type,
            ImmutableList<TypeToken<?>> parameterTypes) {
        this.member = member;
        this.owner = owner;
        this.declaringType = declaringType;
        this.type = type;
        this.parameterTypes = parameterTypes;
    }

    /**
     * Describes a member as it is seen from the type it was searched in.
     *
     * @param member a {@link java.lang.reflect.Field}, {@link java.lang.reflect.Method} or
     *               {@link java.lang.reflect.Constructor}
     * @param owner  the type it was searched in, the same as the declaring class or a subtype
     * @return the description
     * @throws TypeNotPresentException if the generic type of the member names a class that does not exist
     */
    static MemberInfo of(Member member, TypeToken<?> owner) {
        @SuppressWarnings({"unchecked", "rawtypes"}) // the compiler does not know that the class is a supertype
        TypeToken<?> declaringType = ((TypeToken) owner).supertype(member.getDeclaringClass());
        TypeToken<?> type = member instanceof Field field ? declaringType.resolve(field.getGenericType())
                : member instanceof Method method ? declaringType.resolve(method.getGenericReturnType())
                : declaringType;
        ImmutableList<TypeToken<?>> parameterTypes = member instanceof Executable executable
                ? parameterTypes(executable).map(declaringType::resolve) : Lists.immutableOf();
        return new MemberInfo(member, owner, declaringType, type, parameterTypes);
    }

    /** The generic types, or the classes if the JDK leaves out the surrounding object of an inner class. */
    private static ImmutableList<Type> parameterTypes(Executable executable) {
        Type[] generic = executable.getGenericParameterTypes();
        Class<?>[] classes = executable.getParameterTypes();
        return Lists.immutableOf(generic.length == classes.length ? generic : classes);
    }

    /**
     * Returns the name of the member on this server. With {@link MemberNames} it can differ from the one the mod wrote.
     *
     * @return the name; {@code <init>} for a constructor
     */
    public String name() {
        return member instanceof Constructor ? "<init>" : member.getName();
    }

    /**
     * Returns the class that declares the member, with its type arguments if they are known.
     *
     * @return the type that was searched, or one of its supertypes; for {@code Members} of {@code Box.class} it is
     *         {@code Box} without type arguments
     */
    public TypeToken<?> declaringType() {
        return declaringType;
    }

    /**
     * Returns the type of a field or the return type of a method.
     *
     * @return the type, {@code int} and {@code void} as they are; for a constructor the type of the new object
     */
    public TypeToken<?> type() {
        return type;
    }

    /**
     * Returns the types of the parameters, with their type arguments.
     *
     * <p>The constructor of an inner class that is not static has the surrounding object as its first parameter. If the
     * JDK does not report the generic types of all parameters, which can happen there, the classes are returned
     * instead.
     *
     * @return one type per parameter, in the same order as {@link #parameterClasses()}; empty for a field
     */
    public ImmutableList<TypeToken<?>> parameterTypes() {
        return parameterTypes;
    }

    /**
     * Returns the classes of the parameters as they are declared. With them, {@link Members} finds a method by its
     * name, see {@link Members#methods()}.
     *
     * <p>They can differ from {@link #parameterTypes()}: for {@code Box<String>}, a parameter {@code T} has the type
     * {@code String} but the class {@code Object}.
     *
     * @return one class per parameter; empty for a field
     */
    public ImmutableList<Class<?>> parameterClasses() {
        return member instanceof Executable executable
                ? Lists.immutableOf(executable.getParameterTypes()) : Lists.immutableOf();
    }

    /**
     * Checks whether the member belongs to the class and not to an object.
     *
     * @return whether it is static; {@code false} for a constructor
     */
    public boolean isStatic() {
        return Modifier.isStatic(member.getModifiers());
    }

    /**
     * Checks whether the member is declared as {@code final}. Some of these fields can be written anyway, see
     * {@link FieldHandle#isWritable()}.
     *
     * @return whether it is final
     */
    public boolean isFinal() {
        return Modifier.isFinal(member.getModifiers());
    }

    /**
     * Returns the annotation of a certain type.
     *
     * @param type the annotation; Java only keeps those with {@link java.lang.annotation.RetentionPolicy#RUNTIME}
     * @param <A>  the type of the annotation
     * @return the annotation, or empty if the member does not have it
     */
    public <A extends Annotation> Uncertain<A> annotation(Class<A> type) {
        Checks.checkParameterNotNull(type, "type");
        return Uncertain.of(((AnnotatedElement) member).getAnnotation(type));
    }

    /**
     * Returns all annotations, for a caller that does not know in advance which there are.
     *
     * @return the annotations with {@link java.lang.annotation.RetentionPolicy#RUNTIME}; an annotation whose class does
     *         not exist on this server is missing, because Java leaves it out
     */
    public ImmutableList<Annotation> annotations() {
        return Lists.immutableOf(((AnnotatedElement) member).getAnnotations());
    }

    /**
     * Returns the object of the JDK, for everything that is not offered here.
     *
     * @return a {@link java.lang.reflect.Field}, {@link java.lang.reflect.Method} or
     *         {@link java.lang.reflect.Constructor}; whether it is accessible is not defined
     */
    public Member member() {
        return member;
    }

    /**
     * Compares the member and the type it was searched in.
     *
     * @param other the object to compare with
     * @return whether it describes the same member in the same way
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof MemberInfo info && member.equals(info.member) && owner.equals(info.owner);
    }

    /**
     * Returns a hash code that fits {@link #equals(Object)}.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return 31 * member.hashCode() + owner.hashCode();
    }

    /**
     * Returns the member as the {@code toString()} of the JDK writes it, without type arguments.
     *
     * @return the text, for example {@code private int com.example.Shop.nextId}
     */
    @Override
    public String toString() {
        return member.toString();
    }
}
