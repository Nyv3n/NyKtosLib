package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import org.jetbrains.annotations.Nullable;

/**
 * The place of a problem inside of nested data such as a config, printed as {@code rewards[2].item}.
 *
 * <p>It is built from the inside to the outside: every caller puts its own part in front. Usually
 * {@link Error#atPath(String)} does that and nobody creates a path by hand.
 *
 * <p>It cannot be changed. Two paths are equal if their parts are equal.
 */
public final class ErrorPath {

    private final ImmutableList<Segment> segments;

    private ErrorPath(ImmutableList<Segment> segments) {
        this.segments = segments;
    }

    private static ErrorPath of(Segment segment) {
        return new ErrorPath(Lists.immutableOf(segment));
    }

    private ErrorPath behind(Segment segment) {
        return new ErrorPath(Lists.of(segment).addAll(segments).immutable());
    }

    /**
     * Creates a path that consists of one key.
     *
     * @param key the key
     * @return the path
     * @throws IllegalArgumentException if {@code key} is empty
     */
    public static ErrorPath key(String key) {
        return of(new Segment.Key(key));
    }

    /**
     * Creates a path that consists of one position in a list.
     *
     * @param index the position, starting at 0
     * @return the path
     * @throws IllegalArgumentException if {@code index} is negative
     */
    public static ErrorPath index(int index) {
        return of(new Segment.Index(index));
    }

    /**
     * Puts a key in front of this path.
     *
     * @param key the key
     * @return the longer path
     * @throws IllegalArgumentException if {@code key} is empty
     */
    public ErrorPath atPath(String key) {
        return behind(new Segment.Key(key));
    }

    /**
     * Puts a position in a list in front of this path.
     *
     * @param index the position, starting at 0
     * @return the longer path
     * @throws IllegalArgumentException if {@code index} is negative
     */
    public ErrorPath atPath(int index) {
        return behind(new Segment.Index(index));
    }

    /**
     * Returns the parts of the path, for code that wants to find the place in the data.
     *
     * @return the parts from the outside to the inside, at least one
     */
    public ImmutableList<Segment> segments() {
        return segments;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof ErrorPath path && segments.equals(path.segments);
    }

    @Override
    public int hashCode() {
        return segments.hashCode();
    }

    /**
     * Returns the path as text, for example {@code rewards[2].item}.
     *
     * <p>A key with characters other than ASCII letters, digits, {@code _} and {@code -} is put in quotes:
     * {@code rewards["my key"]}. Double quotes and backslashes in it get a backslash
     * in front.
     *
     * @return the text
     */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder();
        for (Segment segment : segments) {
            switch (segment) {
                case Segment.Index(int index) -> text.append('[').append(index).append(']');
                case Segment.Key(String name) when isSimple(name) ->
                        text.append(text.isEmpty() ? "" : ".").append(name);
                case Segment.Key(String name) ->
                        text.append("[\"").append(name.replace("\\", "\\\\").replace("\"", "\\\"")).append("\"]");
            }
        }
        return text.toString();
    }

    private static boolean isSimple(String key) {
        return key.chars().allMatch(c -> c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9'
                || c == '_' || c == '-');
    }

    /** One part of a path: a key or a position in a list. */
    public sealed interface Segment {

        /**
         * The key of an entry.
         *
         * @param name the key
         */
        record Key(String name) implements Segment {

            /**
             * Creates a part from a key.
             *
             * @throws IllegalArgumentException if the key is empty
             */
            public Key {
                Checks.checkParameterNotEmpty(name, "name");
            }
        }

        /**
         * The position of an entry in a list.
         *
         * @param index the position, starting at 0
         */
        record Index(int index) implements Segment {

            /**
             * Creates a part from a position.
             *
             * @throws IllegalArgumentException if the position is negative
             */
            public Index {
                Checks.checkParameterNotNegative(index, "index");
            }
        }
    }
}
