package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A concurrent map on top of a {@link ConcurrentHashMap}.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class HashConcurrentMap<K, V> extends AbstractMutableMap<K, V> implements ConcurrentMap<K, V> {

    private final ConcurrentHashMap<K, V> view;

    /**
     * Creates the map.
     *
     * @param entries the entries; the map keeps this object
     */
    HashConcurrentMap(ConcurrentHashMap<K, V> entries) {
        super(entries);
        this.view = entries;
    }

    @Override
    public ConcurrentMap<K, V> putAll(Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        List<Map.Entry<K, V>> added = new ArrayImmutableList<>(Collections.copied(entries, "entries"));
        for (Map.Entry<K, V> entry : added) {
            put(entry.key(), entry.value());
        }
        return this;
    }

    @Override
    public <X extends Exception> boolean removeIf(ThrowingBiPredicate<? super K, ? super V, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        boolean changed = false;
        for (java.util.Map.Entry<K, V> entry : content.entrySet()) {
            K key = entry.getKey();
            V value = entry.getValue();
            if (filter.test(key, value)) {
                changed |= content.remove(key, value);
            }
        }
        return changed;
    }

    @Override
    public <X extends Exception> ConcurrentMap<K, V> replaceAll(
            ThrowingBiFunction<? super K, ? super V, ? extends V, X> function) throws X {
        Checks.checkParameterNotNull(function, "function");
        for (java.util.Map.Entry<K, V> entry : content.entrySet()) {
            K key = entry.getKey();
            V old = entry.getValue();
            while (old != null && !content.replace(
                    key, old, Checks.checkReturnedNotNull(function.apply(key, old), "function"))) {
                old = content.get(key);
            }
        }
        return this;
    }

    @Override
    public ConcurrentMap<K, V> clear() {
        content.clear();
        return this;
    }

    @Override
    public ConcurrentMap<K, V> copy() {
        return Maps.concurrentFrom(this);
    }

    @Override
    public java.util.concurrent.ConcurrentMap<K, V> java() {
        return view;
    }
}
