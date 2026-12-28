package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.MutableList;
import dev.nyven.nyktos.core.collections.Sets;
import dev.nyven.nyktos.core.functional.consumer.Consumer;
import dev.nyven.nyktos.core.functional.predicate.Predicate;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.NoSuchElementException;
import java.util.concurrent.locks.ReentrantLock;

/**
 * The registry itself. Reading takes no lock; writing and calling the listeners happen under one lock, one change after
 * the other.
 *
 * <p>The methods that take a {@link BoundUse} do the work for it. They check under the lock whether it is closed.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class ConcurrentRegistry<K, V> implements Registry.Managed<K, V> {

    private final OwnerId creator;
    private final String name;
    private final Consumer<? super Error> failureHandler;
    private final ReentrantLock lock;
    private final Registry<K, V> view = new ReadView<>(this);

    /**
     * All entries in the order they were added. A map in here is never changed: every write stores a changed copy, so
     * a reader sees one moment without a lock. It is a map of the JDK, because our own maps have no order.
     */
    private volatile LinkedHashMap<K, Entry<K, V>> entries = new LinkedHashMap<>();

    // The lock guards everything below, for reading too.

    private ImmutableList<Listener<K, V>> listeners = Lists.immutableOf();

    /** Every access that is not closed. */
    private final MutableList<BoundUse<K, V>> uses = Lists.of();

    private boolean closed;

    /** Whether listeners of this registry are being called, by the thread that has the lock. */
    private boolean telling;

    /**
     * Creates an empty registry.
     *
     * @param owner          the mod it belongs to
     * @param name           the name for messages, already checked
     * @param failureHandler gets the errors of listeners
     * @param lock           held while something is written, the same for all registries of a {@link Registries}, so
     *                       that listeners which write to each other's registries cannot block two threads forever
     */
    ConcurrentRegistry(OwnerId owner, String name, Consumer<? super Error> failureHandler, ReentrantLock lock) {
        this.creator = owner;
        this.name = name;
        this.failureHandler = failureHandler;
        this.lock = lock;
    }

    /**
     * Returns the mod that created the registry.
     *
     * @return the id of the mod
     */
    OwnerId creator() {
        return creator;
    }

    /**
     * Removes all entries and listeners and closes the registry for good, with every access to it. The listeners are
     * told about the entries first.
     */
    void close() {
        lockForWriting();
        try {
            closed = true;
            uses.forEach(BoundUse::close);
            uses.clear();
            removeEntriesIf(entry -> true);
            listeners = Lists.immutableOf();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Closes the access of a mod and removes its listeners, but not its entries.
     *
     * @param owner the mod
     */
    void detach(OwnerId owner) {
        lockForWriting();
        try {
            uses.removeIf(use -> {
                boolean own = use.owner().equals(owner);
                if (own) {
                    use.close();
                }
                return own;
            });
            listeners = listeners.filter(listener -> !listener.owner().equals(owner));
        } finally {
            lock.unlock();
        }
    }

    /**
     * Adds an entry, see {@link Registry.Use#register(Object, Object)}.
     *
     * @param use   the access of the mod
     * @param key   the key
     * @param value the value
     * @return success or the reason why not
     */
    Result<Unit> register(BoundUse<K, V> use, K key, V value) {
        Entry<K, V> entry = new Entry<>(key, value, use.owner());
        lockForWriting();
        try {
            if (use.isClosed()) {
                return closedFailure(use);
            }
            Entry<K, V> existing = entries.get(key);
            if (existing != null) {
                return Result.failure(Error.of(RegistryErrorCode.DUPLICATE_KEY,
                        describe(key) + " is already registered by " + existing.owner()));
            }
            store(entry);
            tell(new Change.Added<>(entry));
            return Result.unit();
        } finally {
            lock.unlock();
        }
    }

    /**
     * Exchanges a value, see {@link Registry.Use#replace(Object, Object)}.
     *
     * @param use   the access of the mod
     * @param key   the key
     * @param value the new value
     * @return the old value or the reason why not
     */
    Result<V> replace(BoundUse<K, V> use, K key, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        lockForWriting();
        try {
            return ownEntry(use, key).map(before -> {
                // The old key object stays, as the map keeps it too.
                Entry<K, V> after = new Entry<>(before.key(), value, before.owner());
                store(after);
                tell(new Change.Replaced<>(before, after));
                return before.value();
            });
        } finally {
            lock.unlock();
        }
    }

    /**
     * Removes an entry, see {@link Registry.Use#remove(Object)}.
     *
     * @param use the access of the mod
     * @param key the key
     * @return the removed value or the reason why not
     */
    Result<V> remove(BoundUse<K, V> use, K key) {
        Checks.checkParameterNotNull(key, "key");
        lockForWriting();
        try {
            return ownEntry(use, key).map(entry -> {
                removeEntry(entry);
                return entry.value();
            });
        } finally {
            lock.unlock();
        }
    }

    /**
     * Removes the entries of a mod but not its listeners, see {@link Registry.Use#removeOwn()}.
     *
     * @param use the access of the mod
     */
    void removeEntries(BoundUse<K, V> use) {
        lockForWriting();
        try {
            if (!use.isClosed()) {
                removeEntriesIf(entry -> entry.owner().equals(use.owner()));
            }
        } finally {
            lock.unlock();
        }
    }

    /**
     * Adds a listener, see {@link Registry.Use#observe(Consumer)}.
     *
     * @param use      the access of the mod
     * @param listener the listener
     * @return success or the reason why not
     */
    Result<Unit> observe(BoundUse<K, V> use, Consumer<? super Change<K, V>> listener) {
        Checks.checkParameterNotNull(listener, "listener");
        // Not a write, so a listener may do it too.
        lock.lock();
        try {
            if (use.isClosed()) {
                return closedFailure(use);
            }
            listeners = listeners.mutable().add(new Listener<>(use.owner(), listener)).immutable();
            return Result.unit();
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Use<K, V> registration(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        BoundUse<K, V> use = new BoundUse<>(this, owner);
        lock.lock();
        try {
            if (closed) {
                use.close();
            } else {
                uses.add(use);
            }
            return use;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Registry<K, V> view() {
        return view;
    }

    @Override
    public void removeAll(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        lockForWriting();
        try {
            detach(owner);
            removeEntriesIf(entry -> entry.owner().equals(owner));
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void clear() {
        lockForWriting();
        try {
            removeEntriesIf(entry -> true);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public V get(K key) {
        return existingEntry(key).value();
    }

    @Override
    public Uncertain<V> find(K key) {
        Checks.checkParameterNotNull(key, "key");
        return Uncertain.of(entries.get(key)).map(Entry::value);
    }

    @Override
    public Result<V> resolve(K key) {
        Checks.checkParameterNotNull(key, "key");
        // Read once, so that the message fits the answer.
        LinkedHashMap<K, Entry<K, V>> current = entries;
        Entry<K, V> entry = current.get(key);
        if (entry != null) {
            return Result.success(entry.value());
        }
        String valid = current.isEmpty() ? "there are none yet" : "valid are: " + Lists.immutableFrom(current.keySet())
                .map(String::valueOf).sorted(Comparator.naturalOrder()).join(", ");
        return Result.failure(Error.of(RegistryErrorCode.UNKNOWN_KEY, describe(key) + " is unknown, " + valid));
    }

    @Override
    public OwnerId owner(K key) {
        return existingEntry(key).owner();
    }

    @Override
    public ImmutableSet<K> keys() {
        return Sets.immutableFrom(entries.keySet());
    }

    @Override
    public ImmutableSet<K> keys(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        return Sets.immutableFrom(entries().filter(entry -> entry.owner().equals(owner)).map(Entry::key));
    }

    @Override
    public ImmutableList<Entry<K, V>> entries() {
        return Lists.immutableFrom(entries.values());
    }

    @Override
    public String toString() {
        return "Registry[" + name + ", " + entries.size() + " entries]";
    }

    private Entry<K, V> existingEntry(K key) {
        Checks.checkParameterNotNull(key, "key");
        Entry<K, V> entry = entries.get(key);
        if (entry == null) {
            throw new NoSuchElementException(describe(key) + " is not registered");
        }
        return entry;
    }

    /** Takes the lock, or throws if the caller is a listener or the failure handler of this registry. */
    private void lockForWriting() {
        if (lock.isHeldByCurrentThread() && telling) {
            throw new IllegalStateException("A listener of the registry " + name + " must not write to it");
        }
        lock.lock();
    }

    private Result<Entry<K, V>> ownEntry(BoundUse<K, V> use, K key) {
        if (use.isClosed()) {
            return closedFailure(use);
        }
        Entry<K, V> entry = entries.get(key);
        if (entry == null) {
            return Result.failure(Error.of(RegistryErrorCode.UNKNOWN_KEY, describe(key) + " is not registered"));
        }
        if (!entry.owner().equals(use.owner())) {
            return Result.failure(Error.of(RegistryErrorCode.NOT_OWNER,
                    describe(key) + " belongs to " + entry.owner() + ", not to " + use.owner()));
        }
        return Result.success(entry);
    }

    private <T> Result<T> closedFailure(BoundUse<K, V> use) {
        return Result.failure(Error.of(RegistryErrorCode.CLOSED, closed ? "The registry " + name + " was removed"
                : use.owner() + " was removed and can no longer write to the registry " + name));
    }

    private String describe(K key) {
        return "The key '" + key + "' of the registry " + name;
    }

    /** Adds an entry at the end, or exchanges the one with the same key at its place. */
    private void store(Entry<K, V> entry) {
        LinkedHashMap<K, Entry<K, V>> changed = new LinkedHashMap<>(entries);
        changed.put(entry.key(), entry);
        entries = changed;
    }

    private void removeEntry(Entry<K, V> entry) {
        LinkedHashMap<K, Entry<K, V>> changed = new LinkedHashMap<>(entries);
        changed.remove(entry.key());
        entries = changed;
        tell(new Change.Removed<>(entry));
    }

    /** Removes entries one by one, the newest first. No listener can change this registry meanwhile. */
    private void removeEntriesIf(Predicate<Entry<K, V>> filter) {
        entries().filter(filter).reversed().forEach(this::removeEntry);
    }

    /** Calls the listeners that are there now. One that is added meanwhile hears the next change. */
    private void tell(Change<K, V> change) {
        telling = true;
        try {
            for (Listener<K, V> listener : listeners) {
                ForeignCode.run(() -> listener.code().accept(change))
                        .inspectError(failure -> report(listener.owner(), failure));
            }
        } finally {
            telling = false;
        }
    }

    private void report(OwnerId owner, Error failure) {
        Throwable cause = failure.errors().get(0).cause().orElseThrow();
        Error error = Error.of(RegistryErrorCode.LISTENER_FAILED,
                "A listener of the registry " + name + " failed: " + failure.message(), cause).attributeTo(owner);
        // Nobody is left who could be told that the handler failed too.
        ForeignCode.run(() -> failureHandler.accept(error));
    }

    /**
     * A listener and the mod it belongs to.
     *
     * @param owner the mod
     * @param code  what is called
     * @param <K>   the type of the keys
     * @param <V>   the type of the values
     */
    private record Listener<K, V>(OwnerId owner, Consumer<? super Change<K, V>> code) {
    }
}
