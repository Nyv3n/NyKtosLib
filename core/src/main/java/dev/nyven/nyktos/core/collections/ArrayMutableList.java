package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A mutable list that keeps its elements in an array that grows. The default.
 *
 * @param <T> the type of the elements
 */
final class ArrayMutableList<T> extends AbstractList<T> implements MutableList<T> {

    private T[] elements;
    private int size;
    private int writes;

    /**
     * Creates the list without copying or checking.
     *
     * @param elements the elements, each of the type {@code T}; the list keeps this array
     */
    @SuppressWarnings("unchecked") // the array has only elements of this type and never leaves this class
    ArrayMutableList(Object[] elements) {
        this.elements = (T[]) elements;
        this.size = elements.length;
    }

    @Override
    public T get(int index) {
        return elements[Objects.checkIndex(index, size)];
    }

    @Override
    public int size() {
        return size;
    }

    @Override
    public Iterator<T> iterator() {
        return new ElementIterator();
    }

    @Override
    public java.util.List<T> java() {
        return new JavaListView<>(this);
    }

    @Override
    public MutableList<T> add(T element) {
        return add(size, element);
    }

    @Override
    public MutableList<T> add(int index, T element) {
        Checks.checkParameterNotNull(element, "element");
        openGap(checkPosition(index), 1);
        elements[index] = element;
        return this;
    }

    @Override
    public MutableList<T> addAll(Iterable<? extends T> elements) {
        Object[] added = Collections.copied(elements);
        return insert(size, added);
    }

    @Override
    public MutableList<T> addAll(int index, Iterable<? extends T> elements) {
        return insert(index, Collections.copied(elements));
    }

    @Override
    public T set(int index, T element) {
        Checks.checkParameterNotNull(element, "element");
        T old = get(index);
        elements[index] = element;
        writes++;
        return old;
    }

    @Override
    public T removeAt(int index) {
        T old = get(index);
        System.arraycopy(elements, index + 1, elements, index, size - index - 1);
        size--;
        clearFrom(size, size + 1);
        writes++;
        return old;
    }

    @Override
    public boolean remove(T element) {
        int index = indexOf(element);
        if (index < 0) {
            return false;
        }
        removeAt(index);
        return true;
    }

    @Override
    public boolean removeAll(Iterable<? extends T> elements) {
        Set<T> removed = Sets.immutableFrom(elements);
        return removeIf(removed::contains);
    }

    @Override
    public boolean retainAll(Iterable<? extends T> elements) {
        Set<T> kept = Sets.immutableFrom(elements);
        return removeIf(element -> !kept.contains(element));
    }

    @Override
    public <X extends Exception> boolean removeIf(ThrowingPredicate<? super T, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        int before = writes;
        Object[] kept = Collections.filtered(this, element -> !filter.test(element));
        checkUnchanged(before);
        if (kept.length == size) {
            return false;
        }
        store(kept);
        return true;
    }

    @Override
    public <X extends Exception> MutableList<T> replaceAll(ThrowingFunction<? super T, ? extends T, X> function)
            throws X {
        Checks.checkParameterNotNull(function, "function");
        int before = writes;
        Object[] replaced = Collections.mapped(
                this, element -> Checks.checkReturnedNotNull(function.apply(element), "function"));
        checkUnchanged(before);
        return store(replaced);
    }

    @Override
    public MutableList<T> sort(Comparator<? super T> comparator) {
        Checks.checkParameterNotNull(comparator, "comparator");
        int before = writes;
        T[] sorted = Arrays.copyOf(elements, size);
        Arrays.sort(sorted, comparator);
        checkUnchanged(before);
        return store(sorted);
    }

    @Override
    public MutableList<T> reverse() {
        T[] reversed = Arrays.copyOf(elements, size);
        java.util.Collections.reverse(Arrays.asList(reversed));
        return store(reversed);
    }

    @Override
    public MutableList<T> shuffle() {
        return shuffle(ThreadLocalRandom.current());
    }

    @Override
    public MutableList<T> shuffle(Random random) {
        Checks.checkParameterNotNull(random, "random");
        T[] shuffled = Arrays.copyOf(elements, size);
        java.util.Collections.shuffle(Arrays.asList(shuffled), random);
        return store(shuffled);
    }

    @Override
    public MutableList<T> clear() {
        if (size > 0) {
            clearFrom(0, size);
            size = 0;
            writes++;
        }
        return this;
    }

    @Override
    public MutableList<T> copy() {
        return new ArrayMutableList<>(Arrays.copyOf(elements, size));
    }

    /** Takes over a new array with the whole content. */
    @SuppressWarnings("unchecked") // only called with elements of this list
    private MutableList<T> store(Object[] content) {
        if (size > 0) {
            writes++;
        }
        elements = (T[]) content;
        size = content.length;
        return this;
    }

    private MutableList<T> insert(int index, Object[] added) {
        checkPosition(index);
        if (added.length > 0) {
            openGap(index, added.length);
            System.arraycopy(added, 0, elements, index, added.length);
        }
        return this;
    }

    /** Moves the elements from a position on back, and grows by half if there is no room. */
    private void openGap(int index, int count) {
        int newSize = Math.addExact(size, count);
        if (newSize > elements.length) {
            // Below the largest array that every JVM can create. A list that needs more gets exactly what it needs.
            long half = Math.min(elements.length + (elements.length >> 1) + 8L, Integer.MAX_VALUE - 8);
            elements = Arrays.copyOf(elements, Math.max(newSize, (int) half));
        }
        System.arraycopy(elements, index, elements, index + count, size - index);
        size = newSize;
        writes++;
    }

    /** Forgets elements behind the end of the list, so that they can be collected. */
    @SuppressWarnings("NullAway") // false alarm: no method reads behind the end
    private void clearFrom(int from, int to) {
        Arrays.fill(elements, from, to, null);
    }

    private int checkPosition(int index) {
        return Objects.checkIndex(index, size + 1);
    }

    private void checkUnchanged(int before) {
        if (writes != before) {
            throw new ConcurrentModificationException("The list was changed while a function or a loop worked on it");
        }
    }

    /** Throws if the list is changed in another way while it runs. */
    private final class ElementIterator implements Iterator<T> {

        private int next;
        private int last = -1;
        private int before = writes;

        @Override
        public boolean hasNext() {
            return next != size;
        }

        @Override
        public T next() {
            checkUnchanged(before);
            if (next >= size) {
                throw new NoSuchElementException();
            }
            last = next++;
            return elements[last];
        }

        @Override
        public void remove() {
            if (last < 0) {
                throw new IllegalStateException("next() must be called before each remove()");
            }
            checkUnchanged(before);
            removeAt(last);
            next = last;
            last = -1;
            before = writes;
        }
    }
}
