package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.collections.Lists;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.util.Arrays;
import org.jetbrains.annotations.Nullable;

/**
 * A wildcard between angle brackets, such as {@code ? extends Number}.
 *
 * <p>{@code equals}, {@code hashCode} and {@code toString} work as in the JDK, so it is equal to the object that
 * reflection returns for the same type, in both directions.
 */
final class CanonicalWildcardType implements WildcardType {

    private final Type[] upperBounds;
    private final Type[] lowerBounds;

    /**
     * Creates the wildcard.
     *
     * @param upperBounds the canonical upper bounds; none means {@code Object}; copied
     * @param lowerBounds the canonical lower bounds, possibly none; copied
     */
    CanonicalWildcardType(Type[] upperBounds, Type[] lowerBounds) {
        this.upperBounds = upperBounds.length == 0 ? new Type[] {Object.class} : upperBounds.clone();
        this.lowerBounds = lowerBounds.clone();
    }

    @Override
    public Type[] getUpperBounds() {
        return upperBounds.clone();
    }

    @Override
    public Type[] getLowerBounds() {
        return lowerBounds.clone();
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof WildcardType type
                && Arrays.equals(upperBounds, type.getUpperBounds())
                && Arrays.equals(lowerBounds, type.getLowerBounds());
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(lowerBounds) ^ Arrays.hashCode(upperBounds);
    }

    @Override
    public String toString() {
        if (lowerBounds.length > 0) {
            return "? super " + join(lowerBounds);
        }
        return upperBounds[0].equals(Object.class) ? "?" : "? extends " + join(upperBounds);
    }

    private static String join(Type[] bounds) {
        return Lists.immutableOf(bounds).map(Type::getTypeName).join(" & ");
    }
}
