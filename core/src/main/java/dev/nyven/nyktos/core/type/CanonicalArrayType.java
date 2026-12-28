package dev.nyven.nyktos.core.type;

import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Type;
import org.jetbrains.annotations.Nullable;

/**
 * An array whose elements are not a class, such as {@code List<String>[]}.
 *
 * <p>{@code equals}, {@code hashCode} and {@code toString} work as in the JDK, so it is equal to the object that
 * reflection returns for the same type, in both directions.
 */
final class CanonicalArrayType implements GenericArrayType {

    private final Type component;

    /**
     * Creates the array type.
     *
     * @param component the canonical type of the elements
     */
    CanonicalArrayType(Type component) {
        this.component = component;
    }

    @Override
    public Type getGenericComponentType() {
        return component;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof GenericArrayType array && component.equals(array.getGenericComponentType());
    }

    @Override
    public int hashCode() {
        return component.hashCode();
    }

    @Override
    public String toString() {
        return component.getTypeName() + "[]";
    }
}
