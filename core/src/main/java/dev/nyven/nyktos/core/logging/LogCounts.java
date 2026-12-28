package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.Lists;
import java.util.stream.LongStream;

/** How many records of each level a mod has logged up to one moment. Later records do not change it. */
public final class LogCounts {

    private final long[] counts;

    /**
     * Creates the numbers.
     *
     * @param counts one number for each {@link Level}, in the order of the levels; not copied
     */
    LogCounts(long[] counts) {
        this.counts = counts;
    }

    /**
     * Returns the number for one level.
     *
     * @param level the level
     * @return how many records were logged with exactly this level
     */
    public long count(Level level) {
        return counts[Checks.checkParameterNotNull(level, "level").ordinal()];
    }

    /**
     * Returns the number for all levels.
     *
     * @return the sum
     */
    public long total() {
        return LongStream.of(counts).sum();
    }

    /**
     * Returns all numbers.
     *
     * @return the text, for example {@code LogCounts[TRACE=0, DEBUG=0, INFO=12, WARN=1, ERROR=0]}
     */
    @Override
    public String toString() {
        return "LogCounts["
                + Lists.immutableOf(Level.values()).map(level -> level + "=" + count(level)).join(", ") + "]";
    }
}
