package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.functional.consumer.Consumer;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Unit;

/**
 * Passes reading and writing on to a registry, always for the same mod, until it is closed.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class BoundUse<K, V> extends ReadView<K, V> implements Registry.Use<K, V> {

    private final OwnerId owner;

    /** Guarded by the lock of the registry. */
    private boolean closed;

    /**
     * Creates the access of a mod.
     *
     * @param target the registry
     * @param owner  the mod
     */
    BoundUse(ConcurrentRegistry<K, V> target, OwnerId owner) {
        super(target);
        this.owner = owner;
    }

    /**
     * Makes every later write fail with {@link RegistryErrorCode#CLOSED}. Called by the registry while it holds its
     * lock, so no write can slip through.
     */
    void close() {
        closed = true;
    }

    /**
     * Tells whether the mod was removed. Called by the registry while it holds its lock.
     *
     * @return whether writes fail
     */
    boolean isClosed() {
        return closed;
    }

    @Override
    public OwnerId owner() {
        return owner;
    }

    @Override
    public Result<Unit> register(K key, V value) {
        return target.register(this, key, value);
    }

    @Override
    public Result<V> replace(K key, V value) {
        return target.replace(this, key, value);
    }

    @Override
    public Result<V> remove(K key) {
        return target.remove(this, key);
    }

    @Override
    public void removeOwn() {
        target.removeEntries(this);
    }

    @Override
    public Result<Unit> observe(Consumer<? super Change<K, V>> listener) {
        return target.observe(this, listener);
    }
}
