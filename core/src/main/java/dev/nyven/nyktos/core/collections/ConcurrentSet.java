package dev.nyven.nyktos.core.collections;

/**
 * A set for many threads.
 *
 * <p>A method for one element takes effect in one step. A method for many elements works element by element:
 * others can see a part of its changes, and if its function throws, the changes made before stay.
 *
 * <p>An iterator may or may not show changes that are made while it runs. It can remove elements and never throws
 * a {@link java.util.ConcurrentModificationException}.
 *
 * <p>{@code toMap} counts every element once, also if it is removed and added again meanwhile. Two different elements
 * with the same key still throw an {@link IllegalArgumentException}.
 *
 * @param <T> the type of the elements
 * @see Sets#concurrentOf(Object[])
 */
public sealed interface ConcurrentSet<T> extends MutableSet<T> permits HashConcurrentSet {

    @Override
    ConcurrentSet<T> clear();

    @Override
    ConcurrentSet<T> copy();
}
