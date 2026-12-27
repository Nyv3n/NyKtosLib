package dev.nyven.nyktos.core.collections;

import java.util.Arrays;
import java.util.Iterator;
import java.util.Objects;

/**
 * An immutable list that keeps its elements in an array.
 *
 * @param <T> the type of the elements
 */
final class ArrayImmutableList<T> extends AbstractList<T> implements ImmutableList<T> {

    private final T[] elements;

    /**
     * Creates the list without copying or checking.
     *
     * @param elements the elements, each of the type {@code T}; the list keeps this array
     */
    @SuppressWarnings("unchecked") // the array has only elements of this type and never leaves this class
    ArrayImmutableList(Object[] elements) {
        this.elements = (T[]) elements;
    }

    @Override
    public T get(int index) {
        return elements[Objects.checkIndex(index, elements.length)];
    }

    @Override
    public int size() {
        return elements.length;
    }

    @Override
    public Iterator<T> iterator() {
        return Arrays.asList(elements).iterator();
    }

    @Override
    public java.util.List<T> java() {
        return new JavaListView<>(this);
    }

    @Override
    public ImmutableList<T> immutable() {
        return this;
    }
}
