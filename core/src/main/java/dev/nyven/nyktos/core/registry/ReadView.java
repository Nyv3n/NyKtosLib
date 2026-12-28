package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * Passes reading on to a registry and hides everything else, so that a cast gives no more rights.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
sealed class ReadView<K, V> implements Registry<K, V> permits BoundUse {

    /** The registry that does the work. */
    final ConcurrentRegistry<K, V> target;

    /**
     * Creates the view.
     *
     * @param target the registry to read
     */
    ReadView(ConcurrentRegistry<K, V> target) {
        this.target = target;
    }

    @Override
    public final String name() {
        return target.name();
    }

    @Override
    public final V get(K key) {
        return target.get(key);
    }

    @Override
    public final Uncertain<V> find(K key) {
        return target.find(key);
    }

    @Override
    public final Result<V> resolve(K key) {
        return target.resolve(key);
    }

    @Override
    public final OwnerId owner(K key) {
        return target.owner(key);
    }

    @Override
    public final ImmutableSet<K> keys() {
        return target.keys();
    }

    @Override
    public final ImmutableSet<K> keys(OwnerId owner) {
        return target.keys(owner);
    }

    @Override
    public final ImmutableList<Entry<K, V>> entries() {
        return target.entries();
    }

    @Override
    public String toString() {
        return target.toString();
    }
}
