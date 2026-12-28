package dev.nyven.nyktos.core.version;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.text.TextScanner;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * A version that can be read from text and compared, for example {@code 1.21}, {@code 36.2.39} or
 * {@code 2.0.0-rc.1+3f9c2ab}.
 *
 * <p>The format is Semantic Versioning, but with one or more numbers instead of exactly three:
 *
 * <pre>
 * 2.0.0            numbers, separated by dots
 *      -rc.1       pre-release (optional): comes before the version without it
 *           +3f9c  build (optional): is ignored when versions are compared
 * </pre>
 *
 * <p><b>Order.</b> Numbers are compared from left to right, and missing ones count as 0: {@code 1.21} equals
 * {@code 1.21.0} and comes before {@code 1.21.1}. Pre-releases are compared part by part: numbers by value, text by
 * its ASCII codes (upper case before lower case), and a number before text. If all parts that both have are equal, the
 * one with fewer parts comes first. So {@code 1.0-beta.2} comes before {@code 1.0-beta.10}, and that before
 * {@code 1.0}.
 *
 * <p><b>Characters.</b> The parts of a pre-release and of a build are made of ASCII letters, ASCII digits and
 * {@code -}.
 *
 * <p><b>Versions of others.</b> {@code 1.3.0-mc1.21.1} is read as a pre-release of {@code 1.3.0}, although its author
 * meant the version of the game. The text does not show the difference. Never read the game version out of the
 * version of a mod.
 *
 * <p>{@link #equals(Object)}, {@link #hashCode()} and {@link #compareTo(Version)} agree with each other, so versions
 * can be the keys of a map.
 */
public final class Version implements Comparable<Version> {

    private static final String HIGHEST_NUMBER = String.valueOf(Integer.MAX_VALUE);

    private final ImmutableList<Integer> numbers;
    private final Uncertain<String> preRelease;
    private final Uncertain<String> build;

    private Version(ImmutableList<Integer> numbers, Uncertain<String> preRelease, Uncertain<String> build) {
        this.numbers = numbers;
        this.preRelease = preRelease;
        this.build = build;
    }

    /**
     * Reads a version from text, for example from a file or a mod descriptor.
     *
     * <p>Not accepted are a prefix such as in {@code v1.2}, spaces, an empty part as in {@code 1..2}, a leading zero as
     * in {@code 1.02} or {@code 1.0-rc.01}, a number above {@link Integer#MAX_VALUE}, and names such as
     * {@code 21w14a}. In a pre-release, a number may have any length. In a build, leading zeros are accepted.
     *
     * @param text the text
     * @return the version, or a failure with the code {@link VersionErrorCode#INVALID_VERSION} that names the text and
     *         the position of the first character that does not fit (the first character of the text is 1); for a
     *         number with a leading zero or above the limit, this is its first digit
     */
    public static Result<Version> parse(String text) {
        TextScanner scanner = new TextScanner(text);
        VersionErrorCode code = VersionErrorCode.INVALID_VERSION;
        return read(scanner, code)
                .filter(version -> scanner.atEnd(), version -> scanner.expected(code, "the end of the version"));
    }

    /**
     * Reads the version that comes next in a longer text, such as a range. Stops at the first character that cannot
     * belong to it.
     *
     * @param scanner stands in front of the version, and behind it if it could be read
     * @param code    the code for the error, because the whole text may be something else than a version
     * @return the version, or a failure as described at {@link #parse(String)}
     */
    static Result<Version> read(TextScanner scanner, VersionErrorCode code) {
        return readNumbers(scanner, code)
                .flatMap(numbers -> readSuffix(scanner, code, "-", false)
                        .flatMap(preRelease -> readSuffix(scanner, code, "+", true)
                                .map(build -> new Version(numbers, preRelease, build))));
    }

    private static Result<ImmutableList<Integer>> readNumbers(TextScanner scanner, VersionErrorCode code) {
        MutableList<Integer> numbers = Lists.of();
        do {
            String digits = scanner.peekWhile(Version::isDigit);
            if (digits.isEmpty()) {
                return Result.failure(scanner.expected(code, "a number"));
            }
            if (hasLeadingZero(digits)) {
                return Result.failure(scanner.expected(code, "a number without a leading zero"));
            }
            if (compareNumbers(digits, HIGHEST_NUMBER) > 0) {
                return Result.failure(scanner.expected(code, "a number up to " + HIGHEST_NUMBER));
            }
            scanner.accept(digits);
            numbers.add(Integer.parseInt(digits));
        } while (scanner.accept("."));
        return Result.success(numbers.immutable());
    }

    /** Reads the pre-release or the build. Without its mark there is none, which is no failure. */
    private static Result<Uncertain<String>> readSuffix(
            TextScanner scanner, VersionErrorCode code, String mark, boolean leadingZeros) {
        if (!scanner.accept(mark)) {
            return Result.success(Uncertain.empty());
        }
        MutableList<String> parts = Lists.of();
        do {
            String part = scanner.peekWhile(Version::isPartOfSuffix);
            if (part.isEmpty()) {
                return Result.failure(scanner.expected(code, "a letter, a digit or '-'"));
            }
            if (!leadingZeros && isNumber(part) && hasLeadingZero(part)) {
                return Result.failure(scanner.expected(code, "a number without a leading zero"));
            }
            scanner.accept(part);
            parts.add(part);
        } while (scanner.accept("."));
        return Result.success(Uncertain.of(parts.join(".")));
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static boolean isPartOfSuffix(char c) {
        return isDigit(c) || c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c == '-';
    }

    private static boolean isNumber(String part) {
        return part.chars().allMatch(c -> isDigit((char) c));
    }

    private static boolean hasLeadingZero(String digits) {
        return digits.length() > 1 && digits.charAt(0) == '0';
    }

    /** Compares numbers of any length by value. Without leading zeros, the longer one is higher. */
    private static int compareNumbers(String first, String second) {
        int order = Integer.compare(first.length(), second.length());
        return order != 0 ? order : first.compareTo(second);
    }

    private static int comparePreReleases(String first, String second) {
        String[] firstParts = first.split("\\.");
        String[] secondParts = second.split("\\.");
        int shared = Math.min(firstParts.length, secondParts.length);
        for (int i = 0; i < shared; i++) {
            int order = compareParts(firstParts[i], secondParts[i]);
            if (order != 0) {
                return order;
            }
        }
        return Integer.compare(firstParts.length, secondParts.length);
    }

    private static int compareParts(String first, String second) {
        boolean firstIsNumber = isNumber(first);
        boolean secondIsNumber = isNumber(second);
        if (firstIsNumber && secondIsNumber) {
            return compareNumbers(first, second);
        }
        if (firstIsNumber || secondIsNumber) {
            return firstIsNumber ? -1 : 1;
        }
        return first.compareTo(second);
    }

    /**
     * Creates a version from its numbers, for constants in code: {@code Version.of(1, 20, 5)}.
     *
     * @param first the first number
     * @param more  the numbers after it
     * @return the version, without a pre-release and a build
     * @throws IllegalArgumentException if a number is negative
     */
    public static Version of(int first, int... more) {
        Checks.checkParameterNotNull(more, "more");
        MutableList<Integer> numbers = Lists.of(Checks.checkParameterNotNegative(first, "first"));
        for (int number : more) {
            numbers.add(Checks.checkParameterNotNegative(number, "more"));
        }
        return new Version(numbers.immutable(), Uncertain.empty(), Uncertain.empty());
    }

    /**
     * Returns all numbers as they were written.
     *
     * @return the numbers, at least one; {@code [1, 21]} for {@code 1.21}
     * @see #number(int)
     */
    public ImmutableList<Integer> numbers() {
        return numbers;
    }

    /**
     * Returns one of the numbers, also if it was not written.
     *
     * @param index the position, starting at 0
     * @return the number; 0 if the version has fewer numbers
     * @throws IllegalArgumentException if {@code index} is negative
     */
    public int number(int index) {
        Checks.checkParameterNotNegative(index, "index");
        return index < numbers.size() ? numbers.get(index) : 0;
    }

    /**
     * Returns what follows the {@code -}.
     *
     * @return the pre-release without the {@code -}, for example {@code rc.1}; empty if this is no pre-release
     */
    public Uncertain<String> preRelease() {
        return preRelease;
    }

    /**
     * Returns what follows the {@code +}.
     *
     * @return the build without the {@code +}, for example {@code 3f9c2ab}; empty if there is none
     */
    public Uncertain<String> build() {
        return build;
    }

    /**
     * Returns the version without its pre-release and its build.
     *
     * @return only the numbers: {@code 2.0.0} for {@code 2.0.0-rc.1+3f9c2ab}
     */
    public Version release() {
        return new Version(numbers, Uncertain.empty(), Uncertain.empty());
    }

    /**
     * Returns the version without its build.
     *
     * @return the numbers and the pre-release: {@code 2.0.0-rc.1} for {@code 2.0.0-rc.1+3f9c2ab}
     */
    Version withoutBuild() {
        return new Version(numbers, preRelease, Uncertain.empty());
    }

    /**
     * Checks whether this version is the same as another one or comes after it.
     *
     * <pre>{@code
     * if (gameVersion.atLeast(Version.of(1, 20, 5))) { ... }
     * }</pre>
     *
     * @param other the lowest version that is accepted
     * @return whether this version is not lower
     * @see VersionRange
     */
    public boolean atLeast(Version other) {
        return compareTo(other) >= 0;
    }

    /**
     * Compares by the order described above. The build is ignored.
     *
     * @param other the version to compare with
     * @return a negative number, 0 or a positive number if this version is lower, equal or higher
     */
    @Override
    public int compareTo(Version other) {
        Checks.checkParameterNotNull(other, "other");
        int count = Math.max(numbers.size(), other.numbers.size());
        for (int i = 0; i < count; i++) {
            int order = Integer.compare(number(i), other.number(i));
            if (order != 0) {
                return order;
            }
        }
        if (preRelease.absent() || other.preRelease.absent()) {
            // The one without a pre-release is higher.
            return Boolean.compare(preRelease.absent(), other.preRelease.absent());
        }
        return comparePreReleases(preRelease.orElseThrow(), other.preRelease.orElseThrow());
    }

    /**
     * Checks whether both are the same version, even if they are written differently.
     *
     * @param other the object to compare with
     * @return whether it is a version and {@link #compareTo(Version)} returns 0; true for {@code 1.21} and
     *         {@code 1.21.0+a}
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof Version version && compareTo(version) == 0;
    }

    /**
     * Returns a hash code that fits to {@link #equals(Object)}.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        // Zeros at the end do not count, because 1.21 equals 1.21.0.
        int count = numbers.size();
        while (count > 0 && numbers.get(count - 1) == 0) {
            count--;
        }
        return Objects.hash(numbers.take(count), preRelease);
    }

    /**
     * Returns the version as text that {@link #parse(String)} can read.
     *
     * @return the text it was read from, with the build; for a version made by {@link #of(int, int...)} or
     *         {@link #release()}, its numbers with dots between them
     */
    @Override
    public String toString() {
        return numbers.join(".")
                + preRelease.map(text -> "-" + text).orElse("")
                + build.map(text -> "+" + text).orElse("");
    }
}
