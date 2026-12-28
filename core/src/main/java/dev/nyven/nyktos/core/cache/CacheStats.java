package dev.nyven.nyktos.core.cache;

import dev.nyven.nyktos.core.Checks;
import java.time.Duration;

/**
 * What a {@link Cache} has counted since it was created. The numbers of one moment; they do not change later.
 *
 * @param hits          how often a value was found
 * @param misses        how often no value was found, also if the caller then waited for the load of another one
 * @param loads         how many calls of a loader ended normally; one call for many keys is one load
 * @param failedLoads   how many calls of a loader threw, returned {@code null}, or returned a failure to
 *                      {@link Cache#tryGet}
 * @param loadTime      how long all loads took together
 * @param evictions     how many entries the cache dropped because they were too old or because it was full
 * @param evictedWeight the weight of these entries; the same as {@code evictions} for a cache limited by number
 * @see Cache.Builder#recordStats()
 */
public record CacheStats(long hits, long misses, long loads, long failedLoads, Duration loadTime, long evictions,
        long evictedWeight) {

    /** Creates the numbers of one moment. */
    public CacheStats {
        Checks.checkParameterNotNull(loadTime, "loadTime");
    }

    /**
     * Returns which share of the lookups found a value. A low rate means that the cache is too small, forgets too
     * early or is not worth it.
     *
     * @return a number from 0 to 1; 1 if there was no lookup yet
     */
    public double hitRate() {
        // As a floating point number, because the sum can be too large for a long.
        double lookups = (double) hits + misses;
        return lookups == 0 ? 1 : hits / lookups;
    }
}
