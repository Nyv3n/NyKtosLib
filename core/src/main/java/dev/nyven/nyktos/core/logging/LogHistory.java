package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLongArray;

/** The counts and recent errors of one mod. Counting takes no lock. */
final class LogHistory {

    private final int limit;
    private final AtomicLongArray counts = new AtomicLongArray(Level.values().length);

    /** Also the lock for itself. Only warnings and errors need it. */
    private final ArrayDeque<LogRecord> errors = new ArrayDeque<>();

    /**
     * Creates an empty history.
     *
     * @param recentErrors how many errors are kept; 0 keeps none
     */
    LogHistory(int recentErrors) {
        this.limit = recentErrors;
    }

    /**
     * Counts a record and keeps it if it is at least {@link Level#WARN}. The oldest one goes when there is no room.
     *
     * @param record the record
     */
    void add(LogRecord record) {
        counts.incrementAndGet(record.level().ordinal());
        if (limit == 0 || !record.level().isAtLeast(Level.WARN)) {
            return;
        }
        synchronized (errors) {
            if (errors.size() == limit) {
                errors.removeFirst();
            }
            errors.addLast(record);
        }
    }

    /**
     * Returns the errors that are kept.
     *
     * @return a copy, the oldest first
     */
    ImmutableList<LogRecord> recentErrors() {
        synchronized (errors) {
            return Lists.immutableFrom(errors);
        }
    }

    /**
     * Returns the numbers at this moment.
     *
     * @return a copy
     */
    LogCounts counts() {
        long[] copy = new long[counts.length()];
        Arrays.setAll(copy, counts::get);
        return new LogCounts(copy);
    }
}
