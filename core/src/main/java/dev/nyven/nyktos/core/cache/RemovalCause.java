package dev.nyven.nyktos.core.cache;

/**
 * Says why an entry left a {@link Cache}.
 *
 * @see Cache.Builder#onRemoval
 */
public enum RemovalCause {

    /** Somebody removed it, for example with {@link Cache#remove(Object)} or {@link Cache#clear()}. */
    REMOVED,

    /** Its key got a new value. */
    REPLACED,

    /** It was too old, also if it was removed or replaced before the cache had cleaned it up. */
    EXPIRED,

    /** The cache was full. */
    LIMIT;

    /**
     * Checks whether the cache itself decided to drop the entry.
     *
     * @return true for {@link #EXPIRED} and {@link #LIMIT}
     */
    public boolean evicted() {
        return this == EXPIRED || this == LIMIT;
    }
}
