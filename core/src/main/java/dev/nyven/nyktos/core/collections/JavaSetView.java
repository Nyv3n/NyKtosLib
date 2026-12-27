package dev.nyven.nyktos.core.collections;

import java.util.Iterator;
import java.util.function.Predicate;
import org.jetbrains.annotations.Nullable;

/**
 * Shows a set as a set of the JDK. Every call goes on to the set, which rejects {@code null}. If the set is
 * immutable, every write throws an {@link UnsupportedOperationException}.
 *
 * <p>A concurrent set needs no view: the set of the JDK below it rejects {@code null} itself when it is stored or
 * searched, but not always in the argument of {@code containsAll}, {@code removeAll} and {@code retainAll}.
 *
 * @param <T> the type of the elements
 */
final class JavaSetView<T> extends java.util.AbstractSet<T> {

    private final Set<T> set;

    /**
     * Creates the view.
     *
     * @param set the set to show
     */
    JavaSetView(Set<T> set) {
        this.set = set;
    }

    @Override
    public int size() {
        return set.size();
    }

    @Override
    public boolean contains(@Nullable Object element) {
        return set.contains(Collections.searched(element, "element"));
    }

    @Override
    public boolean add(T element) {
        return writable().add(element);
    }

    @Override
    public boolean addAll(java.util.Collection<? extends T> elements) {
        return writable().addAll(elements);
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
    public void clear() {
        writable().clear();
    }

    @Override
    public Iterator<T> iterator() {
        return set.iterator();
    }

    private MutableSet<T> writable() {
        if (set instanceof MutableSet<T> mutable) {
            return mutable;
        }
        throw new UnsupportedOperationException("This set is immutable");
    }
}
