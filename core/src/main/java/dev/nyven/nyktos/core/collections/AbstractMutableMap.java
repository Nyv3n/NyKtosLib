package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.result.Uncertain;

/**
 * The writes for one key, which are the same for a map of one thread and of many, on top of a map of the JDK.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
abstract sealed class AbstractMutableMap<K, V> extends AbstractMap<K, V> implements MutableMap<K, V>
        permits HashMutableMap, HashConcurrentMap {

    /**
     * Creates the map.
     *
     * @param entries the entries, without {@code null}; the map keeps this object
     */
    AbstractMutableMap(java.util.Map<K, V> entries) {
        super(entries);
    }

    @Override
    public Uncertain<V> put(K key, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        Uncertain<V> old = Uncertain.of(content.put(key, value));
        written();
        return old;
    }

    @Override
    public Uncertain<V> putIfAbsent(K key, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        Uncertain<V> old = Uncertain.of(content.putIfAbsent(key, value));
        if (old.absent()) {
            written();
        }
        return old;
    }

    @Override
    public Uncertain<V> replace(K key, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        Uncertain<V> old = Uncertain.of(content.replace(key, value));
        if (old.present()) {
            written();
        }
        return old;
    }

    @Override
    public boolean replace(K key, V expected, V value) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(expected, "expected");
        Checks.checkParameterNotNull(value, "value");
        boolean replaced = content.replace(key, expected, value);
        if (replaced) {
            written();
        }
        return replaced;
    }

    @Override
    public Uncertain<V> remove(K key) {
        Checks.checkParameterNotNull(key, "key");
        Uncertain<V> old = Uncertain.of(content.remove(key));
        if (old.present()) {
            written();
        }
        return old;
    }

    @Override
    public boolean remove(K key, V expected) {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(expected, "expected");
        boolean removed = content.remove(key, expected);
        if (removed) {
            written();
        }
        return removed;
    }

    @Override
    public <X extends Exception> V computeIfAbsent(K key, ThrowingFunction<? super K, ? extends V, X> function)
            throws X {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(function, "function");
        @SuppressWarnings("unchecked") // what it throws passes through the map of the JDK; this method declares it
        ThrowingFunction<? super K, ? extends V, RuntimeException> unchecked =
                (ThrowingFunction<? super K, ? extends V, RuntimeException>) function;
        return content.computeIfAbsent(key, missing -> {
            V made = Checks.checkReturnedNotNull(unchecked.apply(missing), "function");
            written();
            return made;
        });
    }

    @Override
    public <X extends Exception> Uncertain<V> compute(
            K key, ThrowingBiFunction<? super K, ? super Uncertain<V>, ? extends Uncertain<? extends V>, X> function)
            throws X {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(function, "function");
        @SuppressWarnings("unchecked") // what it throws passes through the map of the JDK; this method declares it
        ThrowingBiFunction<? super K, ? super Uncertain<V>, ? extends Uncertain<? extends V>, RuntimeException>
                unchecked = (ThrowingBiFunction<
                        ? super K, ? super Uncertain<V>, ? extends Uncertain<? extends V>, RuntimeException>) function;
        return Uncertain.of(content.compute(key, (same, old) -> {
            Uncertain<? extends V> made =
                    Checks.checkReturnedNotNull(unchecked.apply(same, Uncertain.of(old)), "function");
            if (old != null || made.present()) {
                written();
            }
            return made.orNull();
        }));
    }

    @Override
    public <X extends Exception> V merge(
            K key, V value, ThrowingBiFunction<? super V, ? super V, ? extends V, X> function) throws X {
        Checks.checkParameterNotNull(key, "key");
        Checks.checkParameterNotNull(value, "value");
        Checks.checkParameterNotNull(function, "function");
        @SuppressWarnings("unchecked") // what it throws passes through the map of the JDK; this method declares it
        ThrowingBiFunction<? super V, ? super V, ? extends V, RuntimeException> unchecked =
                (ThrowingBiFunction<? super V, ? super V, ? extends V, RuntimeException>) function;
        V merged = content.merge(key, value,
                (old, given) -> Checks.checkReturnedNotNull(unchecked.apply(old, given), "function"));
        written();
        return merged;
    }

    /**
     * Called after every write that stored or removed something, also by an iterator. Does nothing here;
     * {@link HashMutableMap} counts the writes to notice a function that changes the map.
     */
    void written() {
    }
}
