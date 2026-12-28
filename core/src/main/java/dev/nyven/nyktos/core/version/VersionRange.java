package dev.nyven.nyktos.core.version;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.text.TextScanner;
import dev.nyven.nyktos.core.version.VersionCondition.Operator;
import org.jetbrains.annotations.Nullable;

/**
 * Says which versions are accepted, for example the versions of the game a mod runs on.
 *
 * <ul>
 *   <li>{@code >=1.16.5} is one condition. The others are {@code >}, {@code <=}, {@code <} and {@code =}.
 *   <li>{@code >=1.16.5 <1.17}: with a space between them, all conditions must be met.
 *   <li>{@code >=1.16.5 <1.17 || >=1.21 <1.22}: one of the alternatives must be met.
 *   <li>{@code *} accepts every version, also a pre-release.
 * </ul>
 *
 * <p>A version without an operator is an error, because it could mean "exactly" or "at least". How a pre-release is
 * treated is described at {@link VersionCondition#matches(Version)}.
 */
public final class VersionRange {

    private static final VersionErrorCode CODE = VersionErrorCode.INVALID_RANGE;

    /** The only range with an alternative that has no condition. */
    private static final VersionRange ANY = new VersionRange(Lists.immutableOf(Lists.immutableOf()));

    private final ImmutableList<ImmutableList<VersionCondition>> alternatives;

    private VersionRange(ImmutableList<ImmutableList<VersionCondition>> alternatives) {
        this.alternatives = alternatives;
    }

    /**
     * Reads a range from text, for example from a mod descriptor.
     *
     * <p>Conditions need a space between them, {@code ||} needs none around it. Additional spaces are accepted, also
     * between an operator and its version. Other white space, such as a tab, is not. {@code *} must be the whole range,
     * so {@code >=1 || *} is an error.
     *
     * @param text the text
     * @return the range, or a failure with the code {@link VersionErrorCode#INVALID_RANGE} that names the text and the
     *         position in it, as described at {@link Version#parse(String)}; accepted spaces are skipped before
     */
    public static Result<VersionRange> parse(String text) {
        TextScanner scanner = new TextScanner(text);
        skipSpaces(scanner);
        if (scanner.accept("*")) {
            skipSpaces(scanner);
            return scanner.atEnd()
                    ? Result.success(ANY)
                    : Result.failure(scanner.expected(CODE, "the end of the range"));
        }
        MutableList<ImmutableList<VersionCondition>> alternatives = Lists.of();
        do {
            Result<ImmutableList<VersionCondition>> conditions = readConditions(scanner);
            if (conditions instanceof Result.Failure<ImmutableList<VersionCondition>> failure) {
                return Result.failure(failure.error());
            }
            alternatives.add(conditions.orElseThrow());
        } while (scanner.accept("||"));
        return scanner.atEnd()
                ? Result.success(new VersionRange(alternatives.immutable()))
                : Result.failure(scanner.expected(CODE, "||"));
    }

    /** Reads the conditions of one alternative, up to a {@code |} or the end of the text. */
    private static Result<ImmutableList<VersionCondition>> readConditions(TextScanner scanner) {
        MutableList<VersionCondition> conditions = Lists.of();
        skipSpaces(scanner);
        while (true) {
            Result<VersionCondition> condition = readCondition(scanner);
            if (condition instanceof Result.Failure<VersionCondition> failure) {
                return Result.failure(failure.error());
            }
            conditions.add(condition.orElseThrow());
            boolean separated = skipSpaces(scanner);
            if (scanner.atEnd() || scanner.peek().orElseThrow() == '|') {
                return Result.success(conditions.immutable());
            }
            if (!separated) {
                return Result.failure(scanner.expected(CODE, "a space or ||"));
            }
        }
    }

    private static Result<VersionCondition> readCondition(TextScanner scanner) {
        Uncertain<Operator> operator = readOperator(scanner);
        if (operator.absent()) {
            return Result.failure(scanner.expected(CODE, "an operator such as >="));
        }
        skipSpaces(scanner);
        return Version.read(scanner, CODE).map(version -> new VersionCondition(operator.orElseThrow(), version));
    }

    private static Uncertain<Operator> readOperator(TextScanner scanner) {
        // The order of the constants matters: >= is tried before >, and <= before <.
        for (Operator operator : Operator.values()) {
            if (scanner.accept(operator.symbol())) {
                return Uncertain.of(operator);
            }
        }
        return Uncertain.empty();
    }

    /** Says whether there was a space. */
    private static boolean skipSpaces(TextScanner scanner) {
        return !scanner.takeWhile(c -> c == ' ').isEmpty();
    }

    /**
     * Returns the range that accepts every version.
     *
     * @return the range {@code *}
     */
    public static VersionRange any() {
        return ANY;
    }

    /**
     * Returns the versions that should work for something that was built against a certain version: this one and
     * higher ones, up to the next version that may break it.
     *
     * <p>A new first number may break things; as long as it is 0, a new second number may. {@code 1.4.2} gives
     * {@code >=1.4.2 <2}, and {@code 0.3.1} gives {@code >=0.3.1 <0.4}. If that number is {@link Integer#MAX_VALUE}
     * and cannot be raised, {@code 0.2147483647} ends before 1, and {@code 2147483647} has no upper end.
     *
     * @param builtAgainst the version it was built against; its build is left out
     * @return the range
     */
    public static VersionRange compatibleWith(Version builtAgainst) {
        Checks.checkParameterNotNull(builtAgainst, "builtAgainst");
        VersionCondition start = new VersionCondition(Operator.AT_LEAST, builtAgainst.withoutBuild());
        int first = builtAgainst.number(0);
        int second = builtAgainst.number(1);
        if (first == Integer.MAX_VALUE) {
            return new VersionRange(Lists.immutableOf(Lists.immutableOf(start)));
        }
        Version end = first > 0 || second == Integer.MAX_VALUE ? Version.of(first + 1) : Version.of(0, second + 1);
        return new VersionRange(Lists.immutableOf(
                Lists.immutableOf(start, new VersionCondition(Operator.BELOW, end))));
    }

    /**
     * Checks whether a version is accepted.
     *
     * @param version the version to check
     * @return whether it meets all conditions of at least one alternative
     */
    public boolean contains(Version version) {
        Checks.checkParameterNotNull(version, "version");
        return alternatives.any(conditions -> conditions.all(condition -> condition.matches(version)));
    }

    /**
     * Lists the conditions, for code that has to translate the range into another notation.
     *
     * @return the alternatives in the written order, each with its conditions; for {@code *} one alternative without
     *         a condition
     */
    public ImmutableList<ImmutableList<VersionCondition>> alternatives() {
        return alternatives;
    }

    /**
     * Checks whether both have the same conditions in the same order. Ranges that accept the same versions with
     * other conditions or in another order are not equal, for example {@code >=1 <2} and {@code <2 >=1}. How a version
     * is written does not count: {@code >=1.21} equals {@code >=1.21.0}.
     *
     * @param other the object to compare with
     * @return whether it is a range with equal {@link #alternatives()}
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof VersionRange range && alternatives.equals(range.alternatives);
    }

    /**
     * Returns a hash code that fits to {@link #equals(Object)}.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return alternatives.hashCode();
    }

    /**
     * Returns the range as text that {@link #parse(String)} can read.
     *
     * @return the conditions with single spaces, for example {@code >=1.16.5 <1.17 || >=1.21 <1.22}
     */
    @Override
    public String toString() {
        return equals(ANY) ? "*" : alternatives.map(conditions -> conditions.join(" ")).join(" || ");
    }
}
