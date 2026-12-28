package dev.nyven.nyktos.core.text;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ErrorCode;
import dev.nyven.nyktos.core.result.Uncertain;
import org.jetbrains.annotations.ApiStatus;

/**
 * Reads a text from left to right and says where it is wrong. For small hand-written parsers, such as the one for
 * versions.
 *
 * <pre>{@code
 * var scanner = new TextScanner("1..2");
 * scanner.takeWhile(Character::isDigit);                    // "1"
 * scanner.accept(".");                                      // true
 * scanner.takeWhile(Character::isDigit);                    // "", so there is no number
 * scanner.expected(VersionErrorCode.INVALID_VERSION, "a number");
 * // INVALID_VERSION: expected a number at position 3 of '1..2', but found '.'
 * }</pre>
 *
 * <p>At the end of the text, the last part is {@code but found the end of the text}.
 *
 * <p>A scanner is used by one thread and for one text.
 */
@ApiStatus.Internal
public final class TextScanner {

    private final String text;
    private int position;

    /**
     * Creates a scanner that stands in front of the first character.
     *
     * @param text the text to read
     */
    public TextScanner(String text) {
        this.text = Checks.checkParameterNotNull(text, "text");
    }

    /**
     * Returns the next character without moving on.
     *
     * @return the character; empty at the end of the text
     */
    public Uncertain<Character> peek() {
        return atEnd() ? Uncertain.empty() : Uncertain.of(text.charAt(position));
    }

    /**
     * Checks whether the whole text has been read.
     *
     * @return whether no character is left
     */
    public boolean atEnd() {
        return position == text.length();
    }

    /**
     * Moves on if a certain text comes next. Otherwise the scanner stays where it is.
     *
     * @param expected the text to look for, not empty
     * @return whether it came next and was read
     * @throws IllegalArgumentException if {@code expected} is empty
     */
    public boolean accept(String expected) {
        Checks.checkParameterNotEmpty(expected, "expected");
        if (!text.startsWith(expected, position)) {
            return false;
        }
        position += expected.length();
        return true;
    }

    /**
     * Reads characters as long as they match.
     *
     * @param predicate says whether a character belongs to the part that is read
     * @param <X>       the exception the predicate may throw
     * @return the characters that were read; empty if the next one does not match or the text is at its end
     * @throws X if the predicate throws it; the scanner then stays where it was before the call
     */
    public <X extends Exception> String takeWhile(ThrowingPredicate<? super Character, X> predicate) throws X {
        String part = peekWhile(predicate);
        position += part.length();
        return part;
    }

    /**
     * Returns the characters that {@link #takeWhile(ThrowingPredicate)} would read, without moving on. For a part that
     * has to be checked before it is read, so that an error names its beginning.
     *
     * @param predicate says whether a character belongs to the part
     * @param <X>       the exception the predicate may throw
     * @return the characters; empty if the next one does not match or the text is at its end
     * @throws X if the predicate throws it
     */
    public <X extends Exception> String peekWhile(ThrowingPredicate<? super Character, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        int end = position;
        while (end < text.length() && predicate.test(text.charAt(end))) {
            end++;
        }
        return text.substring(position, end);
    }

    /**
     * Creates the error for something that is missing at the current place.
     *
     * @param code what kind of text could not be read
     * @param what what should have come next, for humans, for example {@code a number}
     * @return an error that names {@code what}, the position (the first character is 1), the whole text, and the
     *         character that was found or the end of the text
     */
    public Error expected(ErrorCode code, String what) {
        Checks.checkParameterNotNull(what, "what");
        String found = atEnd() ? "the end of the text" : "'" + text.charAt(position) + "'";
        return Error.of(code, "expected " + what + " at position " + (position + 1) + " of '" + text + "', but found "
                + found);
    }
}
