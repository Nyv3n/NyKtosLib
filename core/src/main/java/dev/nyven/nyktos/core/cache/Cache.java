package dev.nyven.nyktos.core.cache;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.github.benmanes.caffeine.cache.stats.StatsCounter;
import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableMap;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.collections.Map;
import dev.nyven.nyktos.core.collections.Maps;
import dev.nyven.nyktos.core.collections.MutableMap;
import dev.nyven.nyktos.core.collections.MutableSet;
import dev.nyven.nyktos.core.collections.Sets;
import dev.nyven.nyktos.core.functional.consumer.TriConsumer;
import dev.nyven.nyktos.core.functional.function.BiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.LongSupplier;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps values for their keys, for a limited time and in limited number. Safe for many threads.
 *
 * <pre>{@code
 * private final Cache<UUID, Stats> stats = Cache.of(500, Duration.ofMinutes(10));
 * ...
 * Stats found = stats.get(playerId, id -> database.loadStats(id));
 * }</pre>
 *
 * <p>It also serves as a map that forgets, for example for commands that wait for a confirmation:
 * {@link #put} and {@link #remove}, without a loader.
 *
 * <p><b>Loading.</b> A loader runs on the calling thread, so a slow one does not belong on the server thread. Each
 * key is loaded by one thread at a time. Others who ask for it wait; an interrupt does not end the wait, but the
 * interrupt flag is set again afterwards. Other keys are not blocked. If the load fails, nothing is stored, its caller
 * gets the exception, and the waiting callers try again: one runs its own loader, the others wait for it. A loader may
 * ask this cache for other keys. If it asks for its own key, it gets an {@link IllegalStateException}. Two loaders that
 * ask for each other's key at the same moment wait forever.
 *
 * <p><b>Writing during a load.</b> {@link #put}, {@link #remove}, {@link #removeKeysIf} and {@link #clear} do not
 * wait for a load and win against it: its value goes to those who already wait for it, but is not stored.
 *
 * <p><b>Limit.</b> The maximum is a target. While many threads write, the cache can be larger for a moment. A full
 * cache prefers entries that are used often, so an entry that has just been added can be dropped first. Choose a
 * generous maximum for entries that must stay until they are too old.
 *
 * <p><b>Age.</b> An entry that is too old is never returned. The cache has no thread of its own: old entries are
 * cleaned up while others are written, and in a cache that is at least half full also while they are read. A cache that
 * nobody uses keeps its entries until {@link #removeExpired()} is called. Times are exact to about a second: a read
 * less than a second after the last use may not extend {@link Builder#maxIdle}, and {@link #removeExpired()} may leave
 * an entry with an age of its own for up to a second.
 *
 * <p><b>Unloading a mod.</b> A cache disappears together with the mod that holds it. If a cache of another mod or of
 * the library holds keys or values of a mod, they must be removed when that mod is unloaded; otherwise its classes
 * stay in memory. See {@link #removeKeysIf}.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
public final class Cache<K, V> {

    private final AsyncCache<K, V> cache;

    /**
     * Another view of {@link #cache}. Every value is a {@link Load}, and one that failed is removed at once. A type of
     * the JDK, because this is what Caffeine offers.
     */
    private final ConcurrentMap<K, CompletableFuture<V>> loads;

    /** {@code null} if nothing is counted. */
    private final @Nullable Counters counters;

    /** The value that the current thread is putting, for the listener. */
    private final ThreadLocal<V> putting = new ThreadLocal<>();

    private Cache(Builder<K, V> builder) {
        counters = builder.recordStats ? new Counters() : null;
        cache = settings(builder).buildAsync();
        loads = cache.asMap();
    }

    @SuppressWarnings("unchecked") // Without entries, the types of the builder of Caffeine are only a promise.
    private Caffeine<K, V> settings(Builder<K, V> builder) {
        Caffeine<K, V> settings = (Caffeine<K, V>) (Object) Caffeine.newBuilder();
        // Everything on the calling thread, otherwise Caffeine uses the shared pool of the JDK.
        settings.executor(task -> task.run());
        settings.ticker(builder.clock::getAsLong);
        BiFunction<? super K, ? super V, Integer> weigher = builder.weigher;
        if (weigher == null) {
            settings.maximumSize(builder.maximum);
        } else {
            settings.maximumWeight(builder.maximum).weigher(weigher::apply);
        }
        if (builder.maxAge != null) {
            settings.expireAfterWrite(builder.maxAge);
        }
        if (builder.maxIdle != null) {
            settings.expireAfterAccess(builder.maxIdle);
        }
        BiFunction<? super K, ? super V, Duration> ageBy = builder.ageBy;
        if (ageBy != null) {
            settings.expireAfter(Expiry.<K, V>writing(ageBy::apply));
        }
        if (builder.weakKeys) {
            settings.weakKeys();
        }
        TriConsumer<? super K, ? super V, ? super RemovalCause> listener = builder.listener;
        if (listener != null) {
            // Caffeine catches and logs what the listener throws.
            settings.removalListener((key, value, cause) -> {
                boolean sameAgain = cause == com.github.benmanes.caffeine.cache.RemovalCause.REPLACED
                        && value == putting.get();
                if (key != null && value != null && !sameAgain) {
                    listener.accept(key, value, causeOf(cause));
                }
            });
        }
        if (counters != null) {
            settings.recordStats(() -> counters);
        }
        return settings;
    }

    private static RemovalCause causeOf(com.github.benmanes.caffeine.cache.RemovalCause cause) {
        return switch (cause) {
            case EXPLICIT -> RemovalCause.REMOVED;
            case REPLACED -> RemovalCause.REPLACED;
            case EXPIRED -> RemovalCause.EXPIRED;
            case SIZE -> RemovalCause.LIMIT;
            case COLLECTED -> throw new IllegalStateException("A listener excludes weak keys");
        };
    }

    /**
     * Creates a cache with a maximum number of entries and a maximum age.
     *
     * @param maxSize how many entries it keeps
     * @param maxAge  how long it keeps an entry after it was written
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return an empty cache
     * @throws IllegalArgumentException if {@code maxSize} or {@code maxAge} is zero or negative
     * @see #builder(int)
     */
    public static <K, V> Cache<K, V> of(int maxSize, Duration maxAge) {
        return Cache.<K, V>builder(maxSize).maxAge(maxAge).build();
    }

    /**
     * Starts a cache with a maximum number of entries and further settings.
     *
     * <pre>{@code
     * Cache<UUID, Skin> skins = Cache.<UUID, Skin>builder(256).maxIdle(Duration.ofHours(1)).recordStats().build();
     * }</pre>
     *
     * @param maxSize how many entries it keeps
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @return a builder; without further settings, entries do not get too old
     * @throws IllegalArgumentException if {@code maxSize} is zero or negative
     */
    public static <K, V> Builder<K, V> builder(int maxSize) {
        return new Builder<>(Checks.checkParameterPositive(maxSize, "maxSize"), null);
    }

    /**
     * Starts a cache that is limited by the weight of its entries, for entries of very different size.
     *
     * @param maxWeight how much all entries may weigh together
     * @param weigher   computes the weight of an entry when it is written, in any unit, for example bytes. If it
     *                  throws, returns {@code null} or a negative weight, the entry is not stored, the caller still
     *                  gets the value and the exception is written to {@link System.Logger}
     * @param <K>       the type of the keys
     * @param <V>       the type of the values
     * @return a builder; without further settings, entries do not get too old
     * @throws IllegalArgumentException if {@code maxWeight} is zero or negative
     */
    public static <K, V> Builder<K, V> builder(
            long maxWeight, BiFunction<? super K, ? super V, Integer> weigher) {
        return new Builder<>(Checks.checkParameterPositive(maxWeight, "maxWeight"),
                Checks.checkParameterNotNull(weigher, "weigher"));
    }

    /**
     * Returns the value of a key and loads it first if it is missing.
     *
     * @param key    the key
     * @param loader computes the value from the key
     * @param <X>    the exception the loader may throw
     * @return the stored or loaded value
     * @throws X                     if the loader throws it; nothing is stored
     * @throws IllegalStateException if a loader asks for its own key
     * @throws NullPointerException  if the loader returns {@code null}; nothing is stored
     * @see #tryGet
     */
    public <X extends Exception> V get(K key, ThrowingFunction<? super K, ? extends V, X> loader) throws X {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(loader, "loader");
        V present = lookUp(key);
        return present != null ? present : loadOrWait(key, missing ->
                Result.<V>success(Checks.checkReturnedNotNull(loader.apply(missing), "loader"))).orElseThrow();
    }

    /**
     * Returns the value of a key and loads it first if it is missing, with a loader that returns a {@link Result}.
     * Only a success is stored, so a failure is tried again on the next call.
     *
     * <p>To keep failures too, use {@link #get} with a {@code Cache<K, Result<V>>}.
     *
     * @param key    the key
     * @param loader computes the value from the key
     * @param <X>    the exception the loader may throw
     * @return the stored or loaded value, or the failure of the loader
     * @throws X                     if the loader throws it; nothing is stored
     * @throws IllegalStateException if a loader asks for its own key
     * @throws NullPointerException  if the loader returns {@code null}; nothing is stored
     */
    public <X extends Exception> Result<V> tryGet(
            K key, ThrowingFunction<? super K, ? extends Result<? extends V>, X> loader) throws X {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(loader, "loader");
        V present = lookUp(key);
        return present != null ? Result.success(present) : loadOrWait(key, loader);
    }

    /**
     * Returns the values of many keys and loads all missing ones together, for example with one database query.
     *
     * <p>Keys that another caller is loading are not passed to the loader. If such a load fails or gives no value, the
     * loader is called again for these keys together.
     *
     * @param keys   the keys
     * @param loader gets the missing keys and returns their values; it may leave out keys without a value, and keys it
     *               was not asked for are ignored
     * @param <X>    the exception the loader may throw
     * @return the values that were found or loaded; a key without a value is missing
     * @throws X                     if the loader throws it; nothing from this call of the loader is stored
     * @throws IllegalStateException if a loader asks for one of its own keys
     * @throws NullPointerException  if the loader returns {@code null}; nothing is stored
     */
    public <X extends Exception> ImmutableMap<K, V> getAll(
            Iterable<? extends K> keys,
            ThrowingFunction<? super ImmutableSet<K>, ? extends Map<? extends K, ? extends V>, X> loader) throws X {
        Checks.checkParameterNotNull(keys, "keys");
        Checks.checkParameterNotNull(loader, "loader");
        MutableMap<K, V> found = Maps.of();
        MutableSet<K> missing = Sets.of();
        for (K key : Sets.<K>from(keys)) {
            V present = lookUp(key);
            if (present != null) {
                found.put(key, present);
            } else {
                missing.add(key);
            }
        }
        while (!missing.isEmpty()) {
            missing = loadOrWaitForAll(missing, loader, found);
        }
        return found.immutable();
    }

    /**
     * Returns the value of a key only if it is already there. Never loads and never waits.
     *
     * @param key the key
     * @return the value; empty if it is missing, too old or still being loaded
     */
    public Uncertain<V> peek(K key) {
        return Uncertain.of(lookUp(Checks.checkParameterNotNull(key, "key")));
    }

    /**
     * Stores a value, whether the key had one or not. Its age starts anew.
     *
     * @param key   the key
     * @param value the value
     * @return the value it had before; empty if there was none or it was still being loaded
     */
    public Uncertain<V> put(K key, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        // Stored first and finished afterwards. Caffeine does not start the age anew if a finished value is replaced by
        // another one within a second.
        Load<V> load = new Load<>();
        V before;
        putting.set(value);
        try {
            before = valueOf(loads.put(key, load));
        } finally {
            putting.remove();
            load.complete(value);
        }
        return Uncertain.of(before);
    }

    /**
     * Removes the entry of a key.
     *
     * @param key the key
     * @return the removed value; empty if there was none or it was still being loaded
     */
    public Uncertain<V> remove(K key) {
        return Uncertain.of(valueOf(loads.remove(Checks.checkParameterNotNull(key, "key"))));
    }

    /**
     * Removes all entries that match. Entries that are too old are not checked. Entries that are still being loaded are
     * not checked either, because they have no value yet; use {@link #removeKeysIf} if they matter.
     *
     * @param filter says whether an entry is removed
     * @param <X>    the exception the filter may throw
     * @return whether an entry was removed
     * @throws X if the filter throws it; entries that were checked before are removed already
     */
    public <X extends Exception> boolean removeIf(ThrowingBiPredicate<? super K, ? super V, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        boolean removed = false;
        for (java.util.Map.Entry<K, CompletableFuture<V>> entry : loads.entrySet()) {
            V value = valueOf(entry.getValue());
            if (value != null && filter.test(entry.getKey(), value)) {
                removed |= loads.remove(entry.getKey(), entry.getValue());
            }
        }
        return removed;
    }

    /**
     * Removes all entries whose key matches, also those that are still being loaded. Entries that are too old are not
     * checked.
     *
     * @param filter says whether the entry of a key is removed
     * @param <X>    the exception the filter may throw
     * @return whether an entry was removed or a running load was detached from the cache
     * @throws X if the filter throws it; entries that were checked before are removed already
     */
    public <X extends Exception> boolean removeKeysIf(ThrowingPredicate<? super K, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        boolean removed = false;
        for (K key : loads.keySet()) {
            if (filter.test(key)) {
                removed |= loads.remove(key) != null;
            }
        }
        return removed;
    }

    /**
     * Cleans up now what is too old, instead of during the next reads and writes. For a cache that is rarely used but
     * holds large values.
     *
     * @return this cache
     */
    public Cache<K, V> removeExpired() {
        cache.synchronous().cleanUp();
        return this;
    }

    /**
     * Removes all entries.
     *
     * @return this cache
     */
    public Cache<K, V> clear() {
        loads.clear();
        return this;
    }

    /**
     * Returns about how many entries there are. Entries that are too old but not cleaned up yet and entries that are
     * still being loaded may be counted.
     *
     * @return the number of entries
     */
    public int size() {
        return loads.size();
    }

    /**
     * Copies the entries of this moment, without those that are too old or still being loaded. This does not count as
     * a use of them.
     *
     * @return the entries, in no defined order
     */
    public ImmutableSet<Map.Entry<K, V>> entries() {
        MutableSet<Map.Entry<K, V>> entries = Sets.of();
        for (java.util.Map.Entry<K, CompletableFuture<V>> entry : loads.entrySet()) {
            V value = valueOf(entry.getValue());
            if (value != null) {
                entries.add(Maps.entry(entry.getKey(), value));
            }
        }
        return entries.immutable();
    }

    /**
     * Returns what the cache has counted.
     *
     * @return the numbers so far; empty if {@link Builder#recordStats()} was not chosen
     */
    public Uncertain<CacheStats> stats() {
        return Uncertain.of(counters).map(Counters::stats);
    }

    /**
     * Describes the cache for logs, without its content.
     *
     * @return {@code Cache[<size>]}
     */
    @Override
    public String toString() {
        return "Cache[" + size() + "]";
    }

    /** Returns the value if it is there, and counts the lookup. */
    private @Nullable V lookUp(K key) {
        V value = valueOf(loads.get(key));
        if (counters != null) {
            (value != null ? counters.hits : counters.misses).increment();
        }
        return value;
    }

    /** Returns the value of a finished load, {@code null} if there is none yet. */
    private static <V> @Nullable V valueOf(@Nullable CompletableFuture<V> load) {
        return load != null && load.isDone() ? load.join() : null;
    }

    private <X extends Exception> Result<V> loadOrWait(
            K key, ThrowingFunction<? super K, ? extends Result<? extends V>, X> loader) throws X {
        while (true) {
            Load<V> own = new Load<>();
            CompletableFuture<V> other = loads.putIfAbsent(key, own);
            if (other == null) {
                return load(key, own, loader);
            }
            Uncertain<V> value = await(key, other);
            if (value.present()) {
                return Result.success(value.orElseThrow());
            }
        }
    }

    private <X extends Exception> Result<V> load(
            K key, Load<V> load, ThrowingFunction<? super K, ? extends Result<? extends V>, X> loader) throws X {
        V value = null;
        long start = System.nanoTime();
        try {
            Result<V> result = Checks.checkReturnedNotNull(loader.apply(key), "loader").map(loaded -> loaded);
            value = result.uncertain().orNull();
            return result;
        } finally {
            countLoad(value != null, start);
            // Also after an exception, otherwise the others wait forever.
            load.complete(value);
        }
    }

    /**
     * Loads the keys that nobody else is loading, then waits for the others. In this order, because two callers that
     * wait for each other before they load would wait forever.
     *
     * @return the keys for which the load of somebody else gave no value
     */
    private <X extends Exception> MutableSet<K> loadOrWaitForAll(MutableSet<K> keys,
            ThrowingFunction<? super ImmutableSet<K>, ? extends Map<? extends K, ? extends V>, X> loader,
            MutableMap<K, V> found) throws X {
        MutableMap<K, Load<V>> own = Maps.of();
        MutableMap<K, CompletableFuture<V>> others = Maps.of();
        MutableMap<K, V> loaded = Maps.of();
        try {
            for (K key : keys) {
                Load<V> load = new Load<>();
                CompletableFuture<V> other = loads.putIfAbsent(key, load);
                if (other == null) {
                    own.put(key, load);
                } else {
                    others.put(key, other);
                }
            }
            if (!own.isEmpty()) {
                loaded = loadAll(own.keys(), loader);
            }
        } finally {
            for (Map.Entry<K, Load<V>> entry : own) {
                entry.value().complete(loaded.find(entry.key()).orNull());
            }
        }
        found.putAll(loaded);

        MutableSet<K> failed = Sets.of();
        for (Map.Entry<K, CompletableFuture<V>> entry : others) {
            await(entry.key(), entry.value()).ifPresentOrElse(
                    value -> found.put(entry.key(), value), () -> failed.add(entry.key()));
        }
        return failed;
    }

    /** Calls the loader for many keys and leaves out what it was not asked for. */
    private <X extends Exception> MutableMap<K, V> loadAll(ImmutableSet<K> keys,
            ThrowingFunction<? super ImmutableSet<K>, ? extends Map<? extends K, ? extends V>, X> loader) throws X {
        boolean succeeded = false;
        long start = System.nanoTime();
        try {
            MutableMap<K, V> loaded = Maps.of();
            for (Map.Entry<? extends K, ? extends V> entry
                    : Checks.checkReturnedNotNull(loader.apply(keys), "loader")) {
                if (keys.contains(entry.key())) {
                    loaded.put(entry.key(), entry.value());
                }
            }
            succeeded = true;
            return loaded;
        } finally {
            countLoad(succeeded, start);
        }
    }

    /** Waits for the load of somebody else. */
    private Uncertain<V> await(K key, CompletableFuture<V> load) {
        Uncertain<V> value = ((Load<V>) load).await();
        if (value.absent()) {
            // Its own thread removes it too, but perhaps only after the next try.
            loads.remove(key, load);
        }
        return value;
    }

    private void countLoad(boolean succeeded, long start) {
        if (counters != null) {
            (succeeded ? counters.loads : counters.failedLoads).increment();
            counters.loadNanos.add(System.nanoTime() - start);
        }
    }

    /**
     * Counts what happens in a cache. Caffeine reports only the evictions, because it does not see whether somebody
     * waits for a load or how a loader ended.
     */
    private static final class Counters implements StatsCounter {

        private final LongAdder hits = new LongAdder();
        private final LongAdder misses = new LongAdder();
        private final LongAdder loads = new LongAdder();
        private final LongAdder failedLoads = new LongAdder();
        private final LongAdder loadNanos = new LongAdder();
        private final LongAdder evictions = new LongAdder();
        private final LongAdder evictedWeight = new LongAdder();

        /** Not private: on Java 11 a method reference cannot reach a private method of another class. */
        CacheStats stats() {
            return new CacheStats(hits.sum(), misses.sum(), loads.sum(), failedLoads.sum(),
                    Duration.ofNanos(loadNanos.sum()), evictions.sum(), evictedWeight.sum());
        }

        /** Counts an entry that was dropped because it was too old or the cache was full, with its weight. */
        @Override
        public void recordEviction(int weight, com.github.benmanes.caffeine.cache.RemovalCause cause) {
            // A weak key that is gone is no decision of the cache.
            if (cause != com.github.benmanes.caffeine.cache.RemovalCause.COLLECTED) {
                evictions.increment();
                evictedWeight.add(weight);
            }
        }

        /** Ignores the hits that Caffeine sees; they are counted at the lookup. */
        @Override
        public void recordHits(int count) {
        }

        /** Ignores the misses that Caffeine sees; they are counted at the lookup. */
        @Override
        public void recordMisses(int count) {
        }

        /** Ignores the finished loads that Caffeine sees, because a put looks like one. */
        @Override
        public void recordLoadSuccess(long loadTime) {
        }

        /** Ignores the failed loads that Caffeine sees; they are counted after the loader. */
        @Override
        public void recordLoadFailure(long loadTime) {
        }

        /** Returns empty statistics, because nobody asks Caffeine for them. */
        @Override
        public com.github.benmanes.caffeine.cache.stats.CacheStats snapshot() {
            return com.github.benmanes.caffeine.cache.stats.CacheStats.empty();
        }
    }

    /**
     * Collects the settings of a cache. Started with one of the {@code builder} methods of {@link Cache}. For one
     * thread.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     */
    public static final class Builder<K, V> {

        private final long maximum;
        private final @Nullable BiFunction<? super K, ? super V, Integer> weigher;
        private @Nullable Duration maxAge;
        private @Nullable Duration maxIdle;
        private @Nullable BiFunction<? super K, ? super V, Duration> ageBy;
        private @Nullable TriConsumer<? super K, ? super V, ? super RemovalCause> listener;
        private boolean weakKeys;
        private boolean recordStats;
        private LongSupplier clock = System::nanoTime;

        /** Without a weigher, the maximum is a number of entries. */
        private Builder(long maximum, @Nullable BiFunction<? super K, ? super V, Integer> weigher) {
            this.maximum = maximum;
            this.weigher = weigher;
        }

        /**
         * Limits the time since an entry was written. Can be combined with {@link #maxIdle}.
         *
         * @param age how long an entry is kept after it was written
         * @return this builder
         * @throws IllegalArgumentException if {@code age} is zero or negative
         */
        public Builder<K, V> maxAge(Duration age) {
            maxAge = Checks.checkParameterPositive(age, "age");
            return this;
        }

        /**
         * Limits the time since an entry was last read or written. Can be combined with {@link #maxAge}.
         *
         * @param idle how long an entry is kept after its last use
         * @return this builder
         * @throws IllegalArgumentException if {@code idle} is zero or negative
         */
        public Builder<K, V> maxIdle(Duration idle) {
            maxIdle = Checks.checkParameterPositive(idle, "idle");
            return this;
        }

        /**
         * Gives every entry an age of its own, for example a short one for "not found". Cannot be combined with
         * {@link #maxAge} or {@link #maxIdle}.
         *
         * @param age computes, whenever an entry is written, how long it is kept from then on; an entry with zero or
         *            less is too old at once. If it throws or returns {@code null}, the entry is not stored, the caller
         *            still gets the value and the exception is written to {@link System.Logger}
         * @return this builder
         */
        public Builder<K, V> ageBy(BiFunction<? super K, ? super V, Duration> age) {
            ageBy = Checks.checkParameterNotNull(age, "age");
            return this;
        }

        /**
         * Drops an entry once nobody else holds its key. For keys that are objects of the game.
         *
         * <p><b>Keys are then compared with {@code ==}</b> instead of {@code equals}, so this does not work for texts,
         * numbers or records. {@link Cache#getAll} and {@link Cache#entries()} return collections that compare with
         * {@code equals}, so keys that are equal appear once. The value must not refer to the key, otherwise the key is
         * held forever. Cannot be combined with {@link #onRemoval}, because the key is gone by the time the entry is
         * dropped.
         *
         * @return this builder
         */
        public Builder<K, V> weakKeys() {
            weakKeys = true;
            return this;
        }

        /**
         * Sets the action that is told about every entry that leaves the cache, for example to close a file.
         *
         * <p>It runs on the thread that used the cache when the entry was dropped, so it can run later than the entry
         * got too old. It must be short and must not use the cache. If it throws, the caller does not notice; the
         * exception is written to {@link System.Logger}.
         *
         * <p>A loaded value that is not stored is reported too: as {@link RemovalCause#REMOVED} if the key was removed
         * during the load, as {@link RemovalCause#REPLACED} if it got another value. Those who waited for it still use
         * it. Putting the same object again is not reported.
         *
         * @param listener gets the key, the value and the cause; replaces a listener that was set before
         * @return this builder
         */
        public Builder<K, V> onRemoval(TriConsumer<? super K, ? super V, ? super RemovalCause> listener) {
            this.listener = Checks.checkParameterNotNull(listener, "listener");
            return this;
        }

        /**
         * Counts hits, misses and loads, see {@link Cache#stats()}. Off by default, because it costs a little time on
         * every use.
         *
         * @return this builder
         */
        public Builder<K, V> recordStats() {
            recordStats = true;
            return this;
        }

        /**
         * Replaces the clock that ages are measured with, so that a test does not have to wait. The load time in the
         * statistics is always real time.
         *
         * @param nanoTime returns the time in nanoseconds and never goes back, such as {@link System#nanoTime()}, which
         *                 is the default
         * @return this builder
         */
        public Builder<K, V> clock(LongSupplier nanoTime) {
            clock = Checks.checkParameterNotNull(nanoTime, "nanoTime");
            return this;
        }

        /**
         * Creates the cache.
         *
         * @return an empty cache with these settings
         * @throws IllegalStateException if two settings cannot be combined; the message names them
         */
        public Cache<K, V> build() {
            checkNotBoth(ageBy != null && maxAge != null, "ageBy", "maxAge");
            checkNotBoth(ageBy != null && maxIdle != null, "ageBy", "maxIdle");
            checkNotBoth(weakKeys && listener != null, "weakKeys", "onRemoval");
            return new Cache<>(this);
        }

        private static void checkNotBoth(boolean both, String first, String second) {
            if (both) {
                throw new IllegalStateException(first + " and " + second + " cannot be combined");
            }
        }
    }
}
