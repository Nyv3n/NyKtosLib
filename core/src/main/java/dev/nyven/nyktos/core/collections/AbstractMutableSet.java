package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;

/**
 * The writes that are the same for a set of one thread and of many, on top of a set of the JDK.
 *
 * @param <T> the type of the elements
 */
abstract sealed class AbstractMutableSet<T> extends AbstractSet<T> implements MutableSet<T>
        permits HashMutableSet, HashConcurrentSet {

    /**
     * Creates the set.
     *
     * @param elements the elements, without {@code null}; the set keeps this object
     */
    AbstractMutableSet(java.util.Set<T> elements) {
        super(elements);
    }

    @Override
    public boolean add(T element) {
        return content.add(Checks.checkParameterNotNull(element, "element"));
    }

    @Override
    public boolean addAll(Iterable<? extends T> elements) {
        boolean changed = false;
        for (T element : Lists.<T>immutableFrom(elements)) {
            changed |= content.add(element);
        }
        return changed;
    }

    @Override
    public boolean remove(T element) {
        return content.remove(Checks.checkParameterNotNull(element, "element"));
    }

    @Override
    public boolean removeAll(Iterable<? extends T> elements) {
        boolean changed = false;
        for (T element : Lists.<T>immutableFrom(elements)) {
            changed |= content.remove(element);
        }
        return changed;
    }

    @Override
    public boolean retainAll(Iterable<? extends T> elements) {
        Set<T> kept = Sets.immutableFrom(elements);
        return removeIf(element -> !kept.contains(element));
    }
}
