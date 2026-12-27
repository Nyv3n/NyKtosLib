package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingBiFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.HashMap;
import java.util.Iterator;

/**
 * A mutable map on top of a {@link HashMap}. The default.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class HashMutableMap<K, V> extends AbstractMutableMap<K, V> {

    private int writes;

    /**
     * Creates the map.
     *
     * @param entries the entries, without {@code null}; the map keeps this object
     */
    HashMutableMap(HashMap<K, V> entries) {
        super(entries);
    }

    @Override
    public MutableMap<K, V> putAll(Iterable<? extends Map.Entry<? extends K, ? extends V>> entries) {
        List<Map.Entry<K, V>> added = new ArrayImmutableList<>(Collections.copied(entries, "entries"));
        for (Map.Entry<K, V> entry : added) {
            put(entry.key(), entry.value());
        }
        return this;
    }

    @Override
    public <X extends Exception> boolean removeIf(ThrowingBiPredicate<? super K, ? super V, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        int before = writes;
        ArrayList<K> matches = new ArrayList<>();
        for (java.util.Map.Entry<K, V> entry : content.entrySet()) {
            if (filter.test(entry.getKey(), entry.getValue())) {
                matches.add(entry.getKey());
            }
        }
        checkUnchanged(before);
        matches.forEach(this::remove);
        return !matches.isEmpty();
    }

    @Override
    public <X extends Exception> MutableMap<K, V> replaceAll(
            ThrowingBiFunction<? super K, ? super V, ? extends V, X> function) throws X {
        Checks.checkParameterNotNull(function, "function");
        int before = writes;
        ArrayList<V> values = new ArrayList<>();
        for (java.util.Map.Entry<K, V> entry : content.entrySet()) {
            values.add(Checks.checkReturnedNotNull(function.apply(entry.getKey(), entry.getValue()), "function"));
        }
        checkUnchanged(before);
        Iterator<V> next = values.iterator();
        content.entrySet().forEach(entry -> entry.setValue(next.next()));
        if (!values.isEmpty()) {
            written();
        }
        return this;
    }

    @Override
    public MutableMap<K, V> clear() {
        if (!content.isEmpty()) {
            content.clear();
            written();
        }
        return this;
    }

    @Override
    public MutableMap<K, V> copy() {
        return new HashMutableMap<>(new HashMap<>(content));
    }

    @Override
    public java.util.Map<K, V> java() {
        return new JavaMapView<>(this);
    }

    @Override
    public Iterator<Map.Entry<K, V>> iterator() {
        Iterator<Map.Entry<K, V>> entries = super.iterator();
        return new Iterator<>() {
            @Override
            public boolean hasNext() {
                return entries.hasNext();
            }

            @Override
            public Map.Entry<K, V> next() {
                return entries.next();
            }

            @Override
            public void remove() {
                entries.remove();
                written();
            }
        };
    }

    @Override
    void written() {
        writes++;
    }

    private void checkUnchanged(int before) {
        if (writes != before) {
            throw new ConcurrentModificationException("The function changed the map it is used on");
        }
    }
}
