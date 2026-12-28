package dev.nyven.nyktos.core.version;

import dev.nyven.nyktos.core.Checks;

/**
 * One condition of a {@link VersionRange}, for example {@code >=1.16.5}.
 *
 * <p>Mods write ranges as text. This type is for code that has to translate a range, for example into the notation of
 * Forge.
 *
 * @param operator how a version is compared
 * @param version  the version it is compared with
 */
public record VersionCondition(Operator operator, Version version) {

    /** Creates a condition. */
    public VersionCondition {
        Checks.checkParameterNotNull(operator, "operator");
        Checks.checkParameterNotNull(version, "version");
    }

    /**
     * Checks whether a version meets the condition.
     *
     * <p>{@code <2} is not met by a pre-release of 2, such as {@code 2.0.0-beta.1}, although it comes before 2. It is
     * met if the condition itself names a pre-release: {@code <2.0.0-rc.1}. All other operators follow the plain order
     * of {@link Version}.
     *
     * @param candidate the version to check
     * @return whether it meets the condition
     */
    public boolean matches(Version candidate) {
        Checks.checkParameterNotNull(candidate, "candidate");
        int order = candidate.compareTo(version);
        return switch (operator) {
            case AT_LEAST -> order >= 0;
            case ABOVE -> order > 0;
            case AT_MOST -> order <= 0;
            case BELOW -> order < 0
                    && (version.preRelease().present() || !candidate.release().equals(version.release()));
            case EXACTLY -> order == 0;
        };
    }

    /**
     * Returns the condition as it is written in a range.
     *
     * @return the operator and the version without a space, for example {@code >=1.16.5}
     */
    @Override
    public String toString() {
        return operator.symbol() + version;
    }

    /** How a version is compared. */
    public enum Operator {

        /** {@code >=}: the version or a higher one. */
        AT_LEAST(">="),

        /** {@code >}: a higher version. */
        ABOVE(">"),

        /** {@code <=}: the version or a lower one. */
        AT_MOST("<="),

        /** {@code <}: a lower version, but no pre-release of it. */
        BELOW("<"),

        /** {@code =}: exactly the version. {@code =1.21} does not include {@code 1.21.1}. */
        EXACTLY("=");

        private final String symbol;

        Operator(String symbol) {
            this.symbol = symbol;
        }

        /**
         * Returns the operator as it is written in a range.
         *
         * @return the symbol, for example {@code >=}
         */
        public String symbol() {
                return symbol;
        }
    }
}
