package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import dev.nyven.nyktos.core.result.Uncertain;
import java.util.Arrays;
import java.util.Comparator;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.Objects;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * A concurrent list that replaces its whole array on every write. A method that reads more than one element uses
 * the same array for all of them.
 *
 * @param <T> the type of the elements
 */
final class CopyOnWriteList<T> extends AbstractList<T> implements ConcurrentList<T> {

    /** Held by every write, so that none is lost. */
    private final Object lock = new Object();

    /** Never changed, only replaced. So a write is noticed because there is another array. */
    private volatile T[] elements;

    /**
     * Creates the list without copying or checking.
     *
     * @param elements the elements, each of the type {@code T}; the list keeps this array
     */
    @SuppressWarnings("unchecked") // the array has only elements of this type and never leaves this package
    CopyOnWriteList(Object[] elements) {
        this.elements = (T[]) elements;
    }

    @Override
    public T get(int index) {
        T[] current = elements;
        return current[Objects.checkIndex(index, current.length)];
    }

    @Override
    public int size() {
        return elements.length;
    }

    @Override
    public Uncertain<T> first() {
        return snapshot().first();
    }

    @Override
    public Uncertain<T> last() {
        return snapshot().last();
    }

    @Override
    public boolean containsAll(Iterable<? extends T> elements) {
        return snapshot().containsAll(elements);
    }

    @Override
    public Iterator<T> iterator() {
        return snapshot().iterator();
    }

    @Override
    public java.util.List<T> java() {
        return new JavaListView<>(this);
    }

    @Override
    public ConcurrentList<T> add(T element) {
        Checks.checkParameterNotNull(element, "element");
        synchronized (lock) {
            return insert(elements.length, new Object[] {element});
        }
    }

    @Override
    public ConcurrentList<T> add(int index, T element) {
        Checks.checkParameterNotNull(element, "element");
        return insert(index, new Object[] {element});
    }

    @Override
    public ConcurrentList<T> addAll(Iterable<? extends T> elements) {
        Object[] added = Collections.copied(elements);
        synchronized (lock) {
            return insert(this.elements.length, added);
        }
    }

    @Override
    public ConcurrentList<T> addAll(int index, Iterable<? extends T> elements) {
        return insert(index, Collections.copied(elements));
    }

    @Override
    public T set(int index, T element) {
        Checks.checkParameterNotNull(element, "element");
        synchronized (lock) {
            T[] changed = elements.clone();
            T old = changed[Objects.checkIndex(index, changed.length)];
            changed[index] = element;
            elements = changed;
            return old;
        }
    }

    @Override
    public T removeAt(int index) {
        synchronized (lock) {
            T[] current = elements;
            T old = current[Objects.checkIndex(index, current.length)];
            T[] changed = Arrays.copyOf(current, current.length - 1);
            System.arraycopy(current, index + 1, changed, index, changed.length - index);
            elements = changed;
            return old;
        }
    }

    @Override
    public boolean remove(T element) {
        synchronized (lock) {
            int index = indexOf(element);
            if (index < 0) {
                return false;
            }
            removeAt(index);
            return true;
        }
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
        synchronized (lock) {
            T[] before = elements;
            Object[] kept = Collections.filtered(this, element -> !filter.test(element));
            store(before, kept.length == before.length ? before : kept);
            return kept.length != before.length;
        }
    }

    @Override
    public <X extends Exception> ConcurrentList<T> replaceAll(ThrowingFunction<? super T, ? extends T, X> function)
            throws X {
        Checks.checkParameterNotNull(function, "function");
        synchronized (lock) {
            T[] before = elements;
            return store(before, Collections.mapped(
                    this, element -> Checks.checkReturnedNotNull(function.apply(element), "function")));
        }
    }

    @Override
    public ConcurrentList<T> sort(Comparator<? super T> comparator) {
        Checks.checkParameterNotNull(comparator, "comparator");
        synchronized (lock) {
            T[] before = elements;
            T[] sorted = before.clone();
            Arrays.sort(sorted, comparator);
            return store(before, sorted);
        }
    }

    @Override
    public ConcurrentList<T> reverse() {
        synchronized (lock) {
            T[] before = elements;
            T[] reversed = before.clone();
            java.util.Collections.reverse(Arrays.asList(reversed));
            return store(before, reversed);
        }
    }

    @Override
    public ConcurrentList<T> shuffle() {
        return shuffle(ThreadLocalRandom.current());
    }

    @Override
    public ConcurrentList<T> shuffle(Random random) {
        Checks.checkParameterNotNull(random, "random");
        synchronized (lock) {
            T[] before = elements;
            T[] shuffled = before.clone();
            java.util.Collections.shuffle(Arrays.asList(shuffled), random);
            return store(before, shuffled);
        }
    }

    @Override
    public ConcurrentList<T> clear() {
        synchronized (lock) {
            return store(elements, new Object[0]);
        }
    }

    @Override
    public ConcurrentList<T> copy() {
        return new CopyOnWriteList<>(elements.clone());
    }

    /** The current elements, for a method that reads more than one of them. */
    private List<T> snapshot() {
        return new ArrayImmutableList<>(elements);
    }

    /** Replaces the array, unless the function that made the new one has written to this list. Needs the lock. */
    @SuppressWarnings("unchecked") // only called with elements of this list
    private ConcurrentList<T> store(T[] before, Object[] changed) {
        if (elements != before) {
            throw new ConcurrentModificationException("The function changed the list it is used on");
        }
        if (before.length > 0) {
            elements = (T[]) changed;
        }
        return this;
    }

    private ConcurrentList<T> insert(int index, Object[] added) {
        synchronized (lock) {
            T[] current = elements;
            Objects.checkIndex(index, current.length + 1);
            if (added.length > 0) {
                T[] changed = Arrays.copyOf(current, Math.addExact(current.length, added.length));
                System.arraycopy(added, 0, changed, index, added.length);
                System.arraycopy(current, index, changed, index + added.length, current.length - index);
                elements = changed;
            }
            return this;
        }
    }
}
