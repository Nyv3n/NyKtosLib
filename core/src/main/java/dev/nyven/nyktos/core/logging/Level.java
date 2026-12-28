package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;

/** How important a log message is, from the least to the most. The names are those of Log4j. */
public enum Level {

    /** Every step of one flow. */
    TRACE,

    /** Details for finding a problem. */
    DEBUG,

    /** Normal operation that is worth knowing. */
    INFO,

    /** Something unexpected the code could handle. */
    WARN,

    /** A failure the code could not handle. */
    ERROR;

    /**
     * Compares the importance of two levels.
     *
     * @param other the level to compare with
     * @return whether this level is as important as the other one or more
     */
    public boolean isAtLeast(Level other) {
        Checks.checkParameterNotNull(other, "other");
        return compareTo(other) >= 0;
    }
}
