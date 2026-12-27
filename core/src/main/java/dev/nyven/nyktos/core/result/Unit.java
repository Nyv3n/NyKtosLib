package dev.nyven.nyktos.core.result;

/**
 * The value of work that has no value: a method that can fail but returns nothing has the type
 * {@code Result<Unit>}.
 *
 * <p>{@code Result<Void>} is not possible, because it would have to hold {@code null}.
 *
 * @see Result#unit()
 */
public final class Unit {

    /** The only instance. */
    public static final Unit INSTANCE = new Unit();

    private Unit() {
    }

    /**
     * Returns the name of the type.
     *
     * @return {@code Unit}
     */
    @Override
    public String toString() {
        return "Unit";
    }
}
