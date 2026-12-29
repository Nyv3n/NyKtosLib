package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.collections.ImmutableList;

/**
 * Translates the names of classes, fields and methods into those that the running server uses.
 *
 * <p>Minecraft has different names for the same private member, depending on the platform, and on some platforms also
 * in the development environment. A mod writes one name, and the names of the platform are given to
 * {@link Members#of(Class, MemberNames)}.
 *
 * <p>For normal mods this comes from the platform module; only a platform has to implement it. An implementation must
 * be safe for many threads. <b>A name it does not know is returned as it is</b>, because most classes, such as those of
 * a mod, are not renamed. A name that is already translated also stays. What it throws reaches the caller of
 * {@link Members}.
 */
public interface MemberNames {

    /**
     * Translates the name of a class.
     *
     * @param className the full name, with {@code $} in front of a nested class, for example
     *                  {@code com.example.Shop$Item}
     * @return the full name on this server, or the same one if it is unknown
     */
    String type(String className);

    /**
     * Translates the name of a field.
     *
     * <p>Called once for every class that is searched, until the field is found, because a name can stand for different
     * fields in a class and its superclass.
     *
     * @param declaringClass the class that is searched, as it exists on this server
     * @param name           the name the mod uses
     * @return the name on this server, or the same one if this class has no such field
     */
    String field(Class<?> declaringClass, String name);

    /**
     * Translates the name of a method.
     *
     * <p>Called once for every class that is searched, until the method is found.
     *
     * @param declaringClass the class that is searched, as it exists on this server
     * @param name           the name the mod uses
     * @param parameters     the parameter classes, because methods with one name can have different names on the server
     * @return the name on this server, or the same one if this class has no such method
     */
    String method(Class<?> declaringClass, String name, ImmutableList<Class<?>> parameters);
}
