package dev.nyven.nyktos.core.collections;

import java.util.HashSet;

/**
 * An immutable set on top of a {@link HashSet}.
 *
 * @param <T> the type of the elements
 */
final class HashImmutableSet<T> extends AbstractSet<T> implements ImmutableSet<T> {

    /**
     * Creates the set.
     *
     * @param elements the elements, without {@code null}; the set keeps this object
     */
    HashImmutableSet(HashSet<T> elements) {
        super(java.util.Collections.unmodifiableSet(elements));
    }

    @Override
    public ImmutableSet<T> immutable() {
        return this;
    }

    @Override
    public java.util.Set<T> java() {
        return new JavaSetView<>(this);
    }
}
