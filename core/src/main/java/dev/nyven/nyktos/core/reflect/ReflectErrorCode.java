package dev.nyven.nyktos.core.reflect;

import dev.nyven.nyktos.core.result.ErrorCode;

/**
 * The codes of errors about fields, methods and constructors.
 *
 * <p>The first group is about the search, so it is reported by {@link Members}. The second is about a single read,
 * write or call of a handle.
 *
 * <p>Every message names the member and the class that declares it, except for {@link #MISSING_CLASS}. For
 * {@link #NO_SUCH_MEMBER} it is the class that was searched, the name that the mod wrote before {@link MemberNames}
 * translated it, and the parameter classes of a method or constructor.
 *
 * <p>If a found member has several problems, the first of these is reported: {@link #WRONG_KIND},
 * {@link #TYPE_MISMATCH}, {@link #NOT_INSTANTIABLE}, {@link #INACCESSIBLE}.
 */
public enum ReflectErrorCode implements ErrorCode {

    /** Search: there is no member with this name, and for a method or constructor with these parameter classes. */
    NO_SUCH_MEMBER,

    /** Search: the member is static but was requested as one of an object, or the other way round. */
    WRONG_KIND,

    /** Search: the field or the return value has another type than the requested one. The message names both. */
    TYPE_MISMATCH,

    /**
     * Search: Java refuses access, because the class is in a module that does not open its package, for example a class
     * of the JDK. The cause is the exception of the JDK.
     */
    INACCESSIBLE,

    /**
     * Search: a class does not exist on this server. It is the class to search in, or one that a member of it uses, for
     * example a class that only the client has. The message names it, and the cause is the exception of the JDK.
     *
     * <p>Java can then give out no field of the class that is searched, also not the others; the same goes for methods
     * and for constructors. Only what is found before, in a subclass, still works. If only a type argument is missing,
     * as in {@code List<Missing>}, the other members are found by name, but they cannot be listed.
     */
    MISSING_CLASS,

    /** Search: the constructor belongs to an abstract class or an enum, of which no instance can be created. */
    NOT_INSTANTIABLE,

    /** Use: the field cannot be written, see {@link FieldHandle#isWritable()}. Reading it works. */
    READ_ONLY,

    /**
     * Use: a value is {@code null} where that is not possible. It was read by {@link FieldHandle#get(Object)}, returned
     * to {@link Invoker1#invoke(Object)}, passed for a parameter of a primitive type, or a field of a primitive type
     * was cleared.
     */
    NULL_VALUE,

    /** Use: the method or constructor threw a checked exception, which is the cause. */
    MEMBER_FAILED
}
