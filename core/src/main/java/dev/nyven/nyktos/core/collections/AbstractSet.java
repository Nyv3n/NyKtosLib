package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import java.util.Iterator;
import org.jetbrains.annotations.Nullable;

/**
 * What all sets have in common: reading, equality and the text form, on top of a set of the JDK.
 *
 * @param <T> the type of the elements
 */
abstract sealed class AbstractSet<T> implements Set<T> permits AbstractMutableSet, HashImmutableSet {

    /** The elements. Without {@code null}. */
    final java.util.Set<T> content;

    /**
     * Creates the set.
     *
     * @param elements the elements, without {@code null}; the set keeps this object
     */
    AbstractSet(java.util.Set<T> elements) {
        this.content = elements;
    }

    @Override
    public int size() {
        return content.size();
    }

    @Override
    public boolean contains(T element) {
        return content.contains(Checks.checkParameterNotNull(element, "element"));
    }

    @Override
    public Iterator<T> iterator() {
        return content.iterator();
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return this == other || other instanceof Set<?> set && content.equals(set.java());
    }

    @Override
    public int hashCode() {
        return content.hashCode();
    }

    /**
     * Returns the content in the form of the JDK, for example {@code [a, b]}.
     *
     * @return the text
     */
    @Override
    public String toString() {
        return content.toString();
    }
}
