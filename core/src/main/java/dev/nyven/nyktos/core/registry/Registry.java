package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.functional.consumer.Consumer;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;

/**
 * Values under unique keys, each with the mod that added it. This type can only read.
 *
 * <p>{@link Use} can also add entries for one mod, and {@link Managed} can do everything. All of them show the same
 * entries at once. None can be cast to one with more rights.
 *
 * <p>Reading never waits. Entries of another mod can disappear at any time, because that mod can be reloaded. So use
 * {@link #find(Object)} for them, and do not keep their values.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 * @see Registries#create(OwnerId, String)
 */
public sealed interface Registry<K, V> permits Registry.Use, Registry.Managed, ReadView {

    /**
     * Returns the name of the registry, as used in messages.
     *
     * @return the name
     */
    String name();

    /**
     * Returns the value of a key that must be there, for example one the same mod has added.
     *
     * @param key the key
     * @return the value
     * @throws java.util.NoSuchElementException if the key is not registered. This also happens after the mod that
     *                                          added it was removed; for keys of other mods use {@link #find(Object)}
     */
    V get(K key);

    /**
     * Looks up the value of a key that may be missing.
     *
     * @param key the key
     * @return the value, or empty if the key is not registered
     */
    Uncertain<V> find(K key);

    /**
     * Looks up the value of a key that a person wrote, for example in a config.
     *
     * @param key the key
     * @return the value, or a failure with the code {@link RegistryErrorCode#UNKNOWN_KEY} whose message lists the
     *         valid keys, sorted by their text
     */
    Result<V> resolve(K key);

    /**
     * Returns the mod that added a key which must be there.
     *
     * @param key the key
     * @return the id of the mod
     * @throws java.util.NoSuchElementException if the key is not registered. This also happens after the mod that
     *                                          added it was removed; use {@link #find(Object)} to check
     */
    OwnerId owner(K key);

    /**
     * Returns all keys at this moment.
     *
     * @return a copy
     */
    ImmutableSet<K> keys();

    /**
     * Returns the keys a mod has added.
     *
     * @param owner the mod
     * @return a copy; empty if the mod has added none
     */
    ImmutableSet<K> keys(OwnerId owner);

    /**
     * Returns all entries at this moment, in the order they were added. A replaced entry keeps its place.
     *
     * @return a copy
     */
    ImmutableList<Entry<K, V>> entries();

    /**
     * Returns the name and the number of entries.
     *
     * @return the text, for example {@code Registry[rewards, 3 entries]}
     */
    @Override
    String toString();

    /**
     * The access of one mod: it reads all entries, and adds and changes only its own.
     *
     * <p>It is closed when the mod is removed. A closed access can still read. Every write that returns a result fails
     * with {@link RegistryErrorCode#CLOSED} then, also where another code would fit. Create it once when the mod is
     * loaded and keep it with the mod. Created anew for every call, it would let a late thread of a removed mod add
     * entries again.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     */
    sealed interface Use<K, V> extends Registry<K, V> permits BoundUse {

        /**
         * Returns the mod this access belongs to.
         *
         * @return the id of the mod
         */
        OwnerId owner();

        /**
         * Adds a value under a new key.
         *
         * @param key   the key
         * @param value the value
         * @return success, or a failure with the code {@link RegistryErrorCode#DUPLICATE_KEY}, which names the mod that
         *         has the key, or {@link RegistryErrorCode#CLOSED}
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        Result<Unit> register(K key, V value);

        /**
         * Exchanges the value of an own key. Readers see the old value or the new one, never none.
         *
         * @param key   the key
         * @param value the new value
         * @return the old value, or a failure with the code {@link RegistryErrorCode#UNKNOWN_KEY},
         *         {@link RegistryErrorCode#NOT_OWNER} or {@link RegistryErrorCode#CLOSED}
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        Result<V> replace(K key, V value);

        /**
         * Removes one own key.
         *
         * @param key the key
         * @return the removed value, or a failure with the code {@link RegistryErrorCode#UNKNOWN_KEY},
         *         {@link RegistryErrorCode#NOT_OWNER} or {@link RegistryErrorCode#CLOSED}
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        Result<V> remove(K key);

        /**
         * Removes all entries of this mod one by one, the newest first. Its listeners stay, and it can add entries
         * again. Does nothing if this access is closed, so it cannot hit the entries of the reloaded mod.
         *
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        void removeOwn();

        /**
         * Calls a listener for every change from now on, by any mod, until this mod is removed.
         *
         * <p>The listener runs on the thread that makes the change, before that call returns, and in the order of the
         * changes. Until it returns, all writes to any registry of the same {@link Registries} wait. So it must be
         * fast, and it must not wait for another thread. It must not write to this registry, but it may write to
         * others. If it throws, the change stays and the other listeners are still called. Only a
         * {@link VirtualMachineError} such as {@link OutOfMemoryError} reaches the caller, except a
         * {@link StackOverflowError}. The change stays then too, but the listeners that were not called yet never
         * hear of it.
         *
         * <p>A listener that is added by a listener hears only the next change. One that is added twice is called
         * twice.
         *
         * <p>Entries that are already there are not reported. To miss none, call this first and read
         * {@link #entries()} afterwards; an entry added in between is then seen twice.
         *
         * @param listener the listener; it must not keep values of other mods after their removal
         * @return success, or a failure with the code {@link RegistryErrorCode#CLOSED}
         */
        Result<Unit> observe(Consumer<? super Change<K, V>> listener);
    }

    /**
     * The access of the code that created the registry. Do not hand it out: use {@link #registration(OwnerId)} or
     * {@link #view()} for others, and also to add own entries.
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     */
    sealed interface Managed<K, V> extends Registry<K, V> permits ConcurrentRegistry {

        /**
         * Creates the access for one mod.
         *
         * @param owner the mod
         * @return a new access; already closed if the registry itself is closed
         */
        Use<K, V> registration(OwnerId owner);

        /**
         * Returns access that can only read.
         *
         * @return always the same object
         */
        Registry<K, V> view();

        /**
         * Removes a mod from this registry only: closes its access and removes its listeners, then removes its entries
         * one by one, the newest first. When a mod is unloaded, {@link Registries#removeAll(OwnerId)} does this for all
         * registries. Does nothing if the registry itself is closed.
         *
         * @param owner the mod
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        void removeAll(OwnerId owner);

        /**
         * Removes the entries of all mods one by one, the newest first. Listeners stay, and new entries can be added.
         * Does nothing if the registry itself is closed.
         *
         * @throws IllegalStateException if it is called by a listener of this registry
         */
        void clear();
    }

    /**
     * One key with its value and the mod that added it.
     *
     * @param key   the key
     * @param value the value
     * @param owner the mod
     * @param <K>   the type of the key
     * @param <V>   the type of the value
     */
    record Entry<K, V>(K key, V value, OwnerId owner) {

        /**
         * Creates an entry.
         *
         * @throws NullPointerException if the key, the value or the mod is {@code null}
         */
        public Entry {
            Checks.checkParameterNotNull(key, "key");
            Checks.checkParameterNotNull(value, "value");
            Checks.checkParameterNotNull(owner, "owner");
        }

        /**
         * Returns the entry as text.
         *
         * @return the text, for example {@code key=value (my-shop)}
         */
        @Override
        public String toString() {
            return key + "=" + value + " (" + owner + ")";
        }
    }

    /**
     * What has happened to an entry. Unpack it with a {@code switch}:
     *
     * <pre>{@code
     * switch (change) {
     *     case Change.Added(var entry) -> show(entry);
     *     case Change.Replaced(var before, var after) -> show(after);
     *     case Change.Removed(var entry) -> hide(entry.key());
     * }
     * }</pre>
     *
     * @param <K> the type of the keys
     * @param <V> the type of the values
     */
    sealed interface Change<K, V> {

        /**
         * A new entry. It can already be found.
         *
         * @param entry the new entry
         * @param <K>   the type of the key
         * @param <V>   the type of the value
         */
        record Added<K, V>(Entry<K, V> entry) implements Change<K, V> {

            /**
             * Creates the news about a new entry.
             *
             * @throws NullPointerException if the entry is {@code null}
             */
            public Added {
                Checks.checkParameterNotNull(entry, "entry");
            }
        }

        /**
         * The value of a key was exchanged. The new one can already be found.
         *
         * @param before the old entry
         * @param after  the new entry, with the same key and owner
         * @param <K>    the type of the key
         * @param <V>    the type of the value
         */
        record Replaced<K, V>(Entry<K, V> before, Entry<K, V> after) implements Change<K, V> {

            /**
             * Creates the news about an exchanged value.
             *
             * @throws NullPointerException if one of the entries is {@code null}
             */
            public Replaced {
                Checks.checkParameterNotNull(before, "before");
                Checks.checkParameterNotNull(after, "after");
            }
        }

        /**
         * An entry is gone. It can no longer be found.
         *
         * @param entry the old entry
         * @param <K>   the type of the key
         * @param <V>   the type of the value
         */
        record Removed<K, V>(Entry<K, V> entry) implements Change<K, V> {

            /**
             * Creates the news about an entry that is gone.
             *
             * @throws NullPointerException if the entry is {@code null}
             */
            public Removed {
                Checks.checkParameterNotNull(entry, "entry");
            }
        }
    }
}
