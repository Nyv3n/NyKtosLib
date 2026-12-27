package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.Iterator;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a map as a map of the JDK. Every call goes on to the map, which rejects {@code null}. If the map is
 * immutable, every write throws an {@link UnsupportedOperationException}; its {@code keySet()}, {@code values()} and
 * {@code entrySet()} do so only if something would change. A concurrent map needs no view, because the map of the JDK
 * below it rejects {@code null} itself, except in {@code remove(key, null)}.
 *
 * @param <K> the type of the keys
 * @param <V> the type of the values
 */
final class JavaMapView<K, V> extends java.util.AbstractMap<K, V> {

    private final Map<K, V> map;

    /**
     * Creates the view.
     *
     * @param map the map to show
     */
    JavaMapView(Map<K, V> map) {
        this.map = map;
    }

    @Override
    public int size() {
        return map.size();
    }

    @Override
    public boolean containsKey(@Nullable Object key) {
        return map.containsKey(Collections.searched(key, "key"));
    }

    @Override
    public boolean containsValue(@Nullable Object value) {
        return map.containsValue(Collections.searched(value, "value"));
    }

    @Override
    public @Nullable V get(@Nullable Object key) {
        return map.find(Collections.searched(key, "key")).orNull();
    }

    @Override
    public @Nullable V put(K key, V value) {
        return writable().put(key, value).orNull();
    }

    @Override
    public void putAll(java.util.Map<? extends K, ? extends V> entries) {
        MutableMap<K, V> target = writable();
        MutableList<Map.Entry<K, V>> added = Lists.of();
        entries.forEach((key, value) -> added.add(new Map.Entry<>(key, value)));
        target.putAll(added);
    }

    @Override
    public @Nullable V remove(@Nullable Object key) {
        return writable().remove(Collections.<K>searched(key, "key")).orNull();
    }

    @Override
    public @Nullable V putIfAbsent(K key, V value) {
        return writable().putIfAbsent(key, value).orNull();
    }

    @Override
    public @Nullable V replace(K key, V value) {
        return writable().replace(key, value).orNull();
    }

    @Override
    public boolean replace(K key, V expected, V value) {
        return writable().replace(key, expected, value);
    }

    @Override
    public boolean remove(@Nullable Object key, @Nullable Object expected) {
        return writable().remove(
                Collections.<K>searched(key, "key"), Collections.<V>searched(expected, "expected"));
    }

    @Override
    public @Nullable V computeIfAbsent(K key, Function<? super K, ? extends @Nullable V> function) {
        Checks.checkParameterNotNull(function, "function");
        MutableMap<K, V> target = writable();
        Uncertain<V> existing = target.find(key);
        if (existing.present()) {
            return existing.orNull();
        }
        return target.compute(key, (same, value) -> Uncertain.of(function.apply(same))).orNull();
    }

    @Override
    public @Nullable V computeIfPresent(K key, BiFunction<? super K, ? super V, ? extends @Nullable V> function) {
        Checks.checkParameterNotNull(function, "function");
        return writable().compute(
                key, (same, value) -> value.flatMap(old -> Uncertain.of(function.apply(same, old)))).orNull();
    }

    @Override
    public @Nullable V compute(K key, BiFunction<? super K, ? super @Nullable V, ? extends @Nullable V> function) {
        Checks.checkParameterNotNull(function, "function");
        return writable().compute(
                key, (same, value) -> Uncertain.of(function.apply(same, value.orNull()))).orNull();
    }

    @Override
    public @Nullable V merge(K key, V value, BiFunction<? super V, ? super V, ? extends @Nullable V> function) {
        Checks.checkParameterNotNull(function, "function");
        Checks.checkParameterNotNull(value, "value");
        return writable().compute(key, (same, old) -> old instanceof Uncertain.Present<V>(V current)
                ? Uncertain.of(function.apply(current, value)) : Uncertain.of(value)).orNull();
    }

    @Override
    public void replaceAll(BiFunction<? super K, ? super V, ? extends V> function) {
        writable().replaceAll(function::apply);
    }

    @Override
    public void clear() {
        writable().clear();
    }

    @Override
    public java.util.Set<java.util.Map.Entry<K, V>> entrySet() {
        return new Entries();
    }

    private MutableMap<K, V> writable() {
        if (map instanceof MutableMap<K, V> mutable) {
            return mutable;
        }
        throw new UnsupportedOperationException("This map is immutable");
    }

    /** The entries as a live set. The keys and values of the view are built on it by the class of the JDK. */
    private final class Entries extends java.util.AbstractSet<java.util.Map.Entry<K, V>> {

        @Override
        public int size() {
            return map.size();
        }

        @Override
        public boolean contains(@Nullable Object object) {
            if (!(object instanceof java.util.Map.Entry<?, ?> entry) || entry.getKey() == null) {
                return false;
            }
            V value = map.find(Collections.<K>searched(entry.getKey(), "key")).orNull();
            return value != null && value.equals(entry.getValue());
        }

        @Override
        public boolean remove(@Nullable Object object) {
            return contains(object) && object instanceof java.util.Map.Entry<?, ?> entry
                    && writable().remove(Collections.<K>searched(entry.getKey(), "key")).present();
        }

        @Override
        public Iterator<java.util.Map.Entry<K, V>> iterator() {
            Iterator<Map.Entry<K, V>> entries = map.iterator();
            return new Iterator<>() {
                @Override
                public boolean hasNext() {
                    return entries.hasNext();
                }

                @Override
                public java.util.Map.Entry<K, V> next() {
                    Map.Entry<K, V> entry = entries.next();
                    return new WritableEntry(entry.key(), entry.value());
                }

                @Override
                public void remove() {
                    entries.remove();
                }
            };
        }
    }

    /** An entry whose {@code setValue} writes to the map, unless its key is gone. */
    private final class WritableEntry extends java.util.AbstractMap.SimpleEntry<K, V> {

        private static final long serialVersionUID = 1L;

        private WritableEntry(K key, V value) {
            super(key, value);
        }

        @Override
        public V setValue(V value) {
            writable().replace(getKey(), value);
            return super.setValue(value);
        }
    }
}
