package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A concurrent set on top of the keys of a {@link ConcurrentHashMap}.
 *
 * @param <T> the type of the elements
 */
final class HashConcurrentSet<T> extends AbstractMutableSet<T> implements ConcurrentSet<T> {

    /**
     * Creates the set.
     *
     * @param elements the elements; the set keeps this object
     */
    HashConcurrentSet(ConcurrentHashMap.KeySetView<T, Boolean> elements) {
        super(elements);
    }

    @Override
    public <X extends Exception> boolean removeIf(ThrowingPredicate<? super T, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        boolean changed = false;
        for (T element : content) {
            if (filter.test(element)) {
                changed |= content.remove(element);
            }
        }
        return changed;
    }

    @Override
    public ConcurrentSet<T> clear() {
        content.clear();
        return this;
    }

    @Override
    public ConcurrentSet<T> copy() {
        return Sets.concurrentFrom(this);
    }

    /** Works on a copy, because the iterator can return an element twice that is removed and added again meanwhile. */
    @Override
    public <K, V, X extends Exception, Y extends Exception> MutableMap<K, V> toMap(
            ThrowingFunction<? super T, ? extends K, X> keyFunction,
            ThrowingFunction<? super T, ? extends V, Y> valueFunction) throws X, Y {
        return mutable().toMap(keyFunction, valueFunction);
    }

    @Override
    public java.util.Set<T> java() {
        return content;
    }
}
