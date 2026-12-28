package dev.nyven.nyktos.core.text;

/**
 * Checks whether a character is an ASCII digit or letter. For ids, numbers and other text whose format allows only
 * ASCII.
 *
 * <p>In contrast to {@link Character#isLetter(char)} and {@link Character#isDigit(char)}, letters and digits of other
 * scripts do not count, for example {@code ä} or the Arabic-Indic digits.
 *
 * <p>Every method takes a {@code char} or a code point, so it also fits {@link String#chars()}. For any other number
 * the answer is {@code false}.
 */
public final class Ascii {

    private Ascii() {
    }

    /**
     * Checks whether a character is a digit from {@code 0} to {@code 9}.
     *
     * @param character the character or code point
     * @return whether it is an ASCII digit
     */
    public static boolean isDigit(int character) {
        return character >= '0' && character <= '9';
    }

    /**
     * Checks whether a character is a letter from {@code a} to {@code z}, in lower or upper case.
     *
     * @param character the character or code point
     * @return whether it is an ASCII letter
     */
    public static boolean isLetter(int character) {
        return isLowerCaseLetter(character) || character >= 'A' && character <= 'Z';
    }

    /**
     * Checks whether a character is a lower-case letter from {@code a} to {@code z}.
     *
     * @param character the character or code point
     * @return whether it is a lower-case ASCII letter
     */
    public static boolean isLowerCaseLetter(int character) {
        return character >= 'a' && character <= 'z';
    }
}
