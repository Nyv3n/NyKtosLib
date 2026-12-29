package dev.nyven.nyktos.core.reflect;

/** What all handles have in common: they know their member. Two handles are equal only if they are the same object. */
abstract class AbstractHandle {

    private final MemberInfo info;

    /**
     * Creates a handle.
     *
     * @param info describes the member
     */
    AbstractHandle(MemberInfo info) {
        this.info = info;
    }

    /**
     * Returns the description of the member this handle belongs to.
     *
     * @return the description
     */
    public final MemberInfo info() {
        return info;
    }

    /**
     * Returns the member as the JDK writes it.
     *
     * @return the same as {@link MemberInfo#toString()}
     */
    @Override
    public final String toString() {
        return info.toString();
    }
}
