package dev.nyven.nyktos.core.collections;

import java.util.Comparator;
import java.util.Iterator;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a list as a list of the JDK. Every call goes on to the list, which rejects {@code null}. If the list is
 * immutable, every write throws an {@link UnsupportedOperationException}.
 *
 * @param <T> the type of the elements
 */
final class JavaListView<T> extends java.util.AbstractList<T> implements java.util.RandomAccess {

    private final List<T> list;

    /**
     * Creates the view.
     *
     * @param list the list to show
     */
    JavaListView(List<T> list) {
        this.list = list;
    }

    @Override
    public T get(int index) {
        return list.get(index);
    }

    @Override
    public int size() {
        return list.size();
    }

    @Override
    public T set(int index, T element) {
        return writable().set(index, element);
    }

    @Override
    public boolean add(T element) {
        writable().add(element);
        return true;
    }

    @Override
    public void add(int index, T element) {
        writable().add(index, element);
    }

    @Override
    public boolean addAll(java.util.Collection<? extends T> elements) {
        ImmutableList<T> added = Lists.immutableFrom(elements);
        writable().addAll(added);
        return !added.isEmpty();
    }

    @Override
    public boolean addAll(int index, java.util.Collection<? extends T> elements) {
        ImmutableList<T> added = Lists.immutableFrom(elements);
        writable().addAll(index, added);
        return !added.isEmpty();
    }

    @Override
    public T remove(int index) {
        return writable().removeAt(index);
    }

    @Override
    public boolean remove(@Nullable Object element) {
        return writable().remove(Collections.searched(element, "element"));
    }

    @Override
    public boolean removeAll(java.util.Collection<?> elements) {
        @SuppressWarnings("unchecked") // the elements are only compared
        java.util.Collection<T> removed = (java.util.Collection<T>) elements;
        return writable().removeAll(removed);
    }

    @Override
    public boolean retainAll(java.util.Collection<?> elements) {
        @SuppressWarnings("unchecked") // the elements are only compared
        java.util.Collection<T> kept = (java.util.Collection<T>) elements;
        return writable().retainAll(kept);
    }

    @Override
    public boolean removeIf(Predicate<? super T> filter) {
        return writable().removeIf(filter::test);
    }

    @Override
    public void replaceAll(UnaryOperator<T> operator) {
        writable().replaceAll(operator::apply);
    }

    @Override
    public void sort(@Nullable Comparator<? super T> comparator) {
        @SuppressWarnings("unchecked") // as in the JDK, elements that cannot be compared throw a ClassCastException
        Comparator<T> natural = (a, b) -> ((Comparable<T>) a).compareTo(b);
        writable().sort(comparator == null ? natural : comparator);
    }

    @Override
    public void clear() {
        writable().clear();
    }

    @Override
    public boolean contains(@Nullable Object element) {
        return list.contains(Collections.searched(element, "element"));
    }

    @Override
    public boolean containsAll(java.util.Collection<?> elements) {
        @SuppressWarnings("unchecked") // the elements are only compared
        java.util.Collection<T> searched = (java.util.Collection<T>) elements;
        return list.containsAll(searched);
    }

    @Override
    public int indexOf(@Nullable Object element) {
        return list.indexOf(Collections.searched(element, "element"));
    }

    @Override
    public int lastIndexOf(@Nullable Object element) {
        return list.lastIndexOf(Collections.searched(element, "element"));
    }

    @Override
    public Iterator<T> iterator() {
        return list.iterator();
    }

    @Override
    public Spliterator<T> spliterator() {
        return Spliterators.spliteratorUnknownSize(list.iterator(), Spliterator.ORDERED | Spliterator.NONNULL);
    }

    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof java.util.List<?> elements)) {
            return false;
        }
        Iterator<T> mine = iterator();
        Iterator<?> theirs = elements.iterator();
        while (mine.hasNext() && theirs.hasNext()) {
            if (!mine.next().equals(theirs.next())) {
                return false;
            }
        }
        return !mine.hasNext() && !theirs.hasNext();
    }

    @Override
    public int hashCode() {
        return list.hashCode();
    }

    private MutableList<T> writable() {
        if (list instanceof MutableList<T> mutable) {
            return mutable;
        }
        throw new UnsupportedOperationException("This list is immutable");
    }
}
