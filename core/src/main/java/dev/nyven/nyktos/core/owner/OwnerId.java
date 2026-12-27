package dev.nyven.nyktos.core.owner;

import dev.nyven.nyktos.core.Checks;

/**
 * The id of the mod that something belongs to, for example an error, a registry entry or a log message.
 *
 * <p>It holds only text and no reference to the mod, so it may be kept after the mod is unloaded. Two ids
 * with the same text are equal, also before and after a reload.
 *
 * <p>An id has 1 to 64 characters: lower-case ASCII letters, ASCII digits, {@code _} and {@code -}. It starts
 * with a letter.
 *
 * @param value the text of the id, for example {@code my-shop}
 */
public record OwnerId(String value) {

    private static final int MAX_LENGTH = 64;

    /**
     * Creates an id from its text.
     *
     * @throws IllegalArgumentException if the text is not a valid id; the message contains the text
     * @see #isValid(String)
     */
    public OwnerId {
        if (!isValid(value)) {
            throw new IllegalArgumentException("Not a valid id: '" + value + "'");
        }
    }

    /**
     * Checks whether a text can be used as an id. For text from outside, such as a mod descriptor.
     *
     * @param value the text to check
     * @return whether {@link #OwnerId(String)} accepts the text
     */
    public static boolean isValid(String value) {
        Checks.checkParameterNotNull(value, "value");
        if (value.isEmpty() || value.length() > MAX_LENGTH || !isLetter(value.charAt(0))) {
            return false;
        }
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!isLetter(c) && (c < '0' || c > '9') && c != '_' && c != '-') {
                return false;
            }
        }
        return true;
    }

    private static boolean isLetter(char c) {
        return c >= 'a' && c <= 'z';
    }

    /**
     * Returns the text of the id, without the type name.
     *
     * @return the same as {@link #value()}
     */
    @Override
    public String toString() {
        return value;
    }
}
