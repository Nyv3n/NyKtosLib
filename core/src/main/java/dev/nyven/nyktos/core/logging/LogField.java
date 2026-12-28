package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.collections.Sets;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.jetbrains.annotations.Nullable;

/**
 * A name and a value that belong to a log message, for example {@code player=Steve}.
 *
 * <p>The value is text, so a field can be kept and holds no classes of a mod. {@link #kind()} says what it was before,
 * so that a listener can write {@code 42} as a number and {@code "42"} as a text, for example in JSON.
 *
 * @see Log#with(String, Object)
 */
public final class LogField {

    private static final ImmutableSet<Class<?>> NUMBERS = Sets.immutableOf(Byte.class, Short.class, Integer.class,
            Long.class, Float.class, Double.class, BigInteger.class, BigDecimal.class, AtomicInteger.class,
            AtomicLong.class);

    private final String key;
    private final String value;
    private final Kind kind;

    private LogField(String key, String value, Kind kind) {
        this.key = key;
        this.value = value;
        this.kind = kind;
    }

    /**
     * Creates a field. The value is turned into text now, and its kind is found out. Only exactly the classes named
     * here count, not their subclasses:
     *
     * <ul>
     *   <li>{@link Kind#NUMBER} for {@link Byte}, {@link Short}, {@link Integer}, {@link Long}, {@link Float},
     *       {@link Double}, {@link BigInteger}, {@link BigDecimal},
     *       {@link AtomicInteger} and {@link AtomicLong}
     *   <li>{@link Kind#BOOLEAN} for {@link Boolean}
     *   <li>{@link Kind#TEXT} for everything else, also for other subclasses of {@link Number}, because nobody knows
     *       what their text looks like
     * </ul>
     *
     * <p>{@link Double#NaN} and the infinite values of {@link Double} and {@link Float} are {@link Kind#TEXT}, for
     * example {@code NaN}, because JSON and most databases have no such number.
     *
     * @param key   the name
     * @param value the value; an array is written with its elements, and if {@code toString} throws, the text is
     *              {@code [toString threw <exception class>]}
     * @return the field
     * @throws IllegalArgumentException if {@code key} is empty
     */
    public static LogField of(String key, Object value) {
        Checks.checkParameterNotEmpty(key, "key");
        Checks.checkParameterNotNull(value, "value");
        return new LogField(key, MessageFormatter.render(value), kindOf(value));
    }

    private static Kind kindOf(Object value) {
        if (value instanceof Boolean) {
            return Kind.BOOLEAN;
        }
        boolean infinite = value instanceof Double number && !Double.isFinite(number)
                || value instanceof Float other && !Float.isFinite(other);
        return !infinite && NUMBERS.contains(value.getClass()) ? Kind.NUMBER : Kind.TEXT;
    }

    /**
     * Adds a field to others, or replaces the one with the same name at its place.
     *
     * @param fields the other fields, each name once
     * @param field  the field to add
     * @return the new list
     */
    static ImmutableList<LogField> put(ImmutableList<LogField> fields, LogField field) {
        MutableList<LogField> changed = fields.mutable();
        for (int i = 0; i < changed.size(); i++) {
            if (changed.get(i).key.equals(field.key)) {
                changed.set(i, field);
                return changed.immutable();
            }
        }
        return changed.add(field).immutable();
    }

    /**
     * Writes fields the way they stand in front of a message.
     *
     * @param fields the fields
     * @return the text, for example {@code [player=Steve, shop=3]}, or an empty one without fields
     */
    static String join(ImmutableList<LogField> fields) {
        return fields.isEmpty() ? "" : "[" + fields.join(", ") + "]";
    }

    /**
     * Returns the name.
     *
     * @return the name, not empty
     */
    public String key() {
        return key;
    }

    /**
     * Returns the value as text.
     *
     * @return the text; for {@link Kind#NUMBER} a valid number in JSON, such as {@code 42} or {@code 1.5E10}, and for
     *         {@link Kind#BOOLEAN} either {@code true} or {@code false}
     */
    public String value() {
        return value;
    }

    /**
     * Returns what the value was before it became text.
     *
     * @return the kind
     */
    public Kind kind() {
        return kind;
    }

    /**
     * Checks whether another field has the same name, text and kind. So {@code 42} and {@code "42"} are not equal.
     *
     * @param other the object to compare with
     * @return whether it is an equal field
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof LogField field
                && key.equals(field.key)
                && value.equals(field.value)
                && kind == field.kind;
    }

    /**
     * Returns the hash code of name, text and kind.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Objects.hash(key, value, kind);
    }

    /**
     * Returns the field as text.
     *
     * @return {@code <key>=<value>}
     */
    @Override
    public String toString() {
        return key + "=" + value;
    }

    /** What the value of a field is. More kinds may be added, so handle an unknown one like {@link #TEXT}. */
    public enum Kind {

        /** A text, or any object that became one. */
        TEXT,

        /** A finite number. */
        NUMBER,

        /** {@code true} or {@code false}. */
        BOOLEAN
    }
}
