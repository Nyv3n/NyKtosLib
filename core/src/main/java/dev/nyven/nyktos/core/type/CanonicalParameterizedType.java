package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.collections.Lists;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * A generic class with type arguments, such as {@code List<String>}.
 *
 * <p>{@code equals}, {@code hashCode} and {@code toString} work as in the JDK, so it is equal to the object that
 * reflection returns for the same type, in both directions.
 */
final class CanonicalParameterizedType implements ParameterizedType {

    private final Class<?> rawType;
    private final Type[] arguments;
    private final @Nullable Type owner;

    /**
     * Creates the type. The number of arguments has been checked by {@link Types}.
     *
     * @param rawType   the generic class
     * @param arguments the canonical type arguments; copied
     * @param owner     the type around a nested class, or {@code null} for a top-level class
     */
    CanonicalParameterizedType(Class<?> rawType, Type[] arguments, @Nullable Type owner) {
        this.rawType = rawType;
        this.arguments = arguments.clone();
        this.owner = owner;
    }

    @Override
    public Type[] getActualTypeArguments() {
        return arguments.clone();
    }

    @Override
    public Class<?> getRawType() {
        return rawType;
    }

    @Override
    public @Nullable Type getOwnerType() {
        return owner;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof ParameterizedType type
                && rawType.equals(type.getRawType())
                && Objects.equals(owner, type.getOwnerType())
                && Arrays.equals(arguments, type.getActualTypeArguments());
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(arguments) ^ Objects.hashCode(owner) ^ rawType.hashCode();
    }

    @Override
    public String toString() {
        String name = owner == null ? rawType.getName() : owner.getTypeName() + "$" + rawType.getSimpleName();
        if (arguments.length == 0) {
            return name;
        }
        return name + "<" + Lists.immutableOf(arguments).map(Type::getTypeName).join(", ") + ">";
    }
}
