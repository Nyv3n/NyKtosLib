package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;

/**
 * A mutable set on top of a {@link HashSet}. The default.
 *
 * @param <T> the type of the elements
 */
final class HashMutableSet<T> extends AbstractMutableSet<T> {

    /**
     * Creates the set.
     *
     * @param elements the elements, without {@code null}; the set keeps this object
     */
    HashMutableSet(HashSet<T> elements) {
        super(elements);
    }

    @Override
    public <X extends Exception> boolean removeIf(ThrowingPredicate<? super T, X> filter) throws X {
        Checks.checkParameterNotNull(filter, "filter");
        Iterator<T> unchanged = content.iterator();
        ArrayList<T> matches = new ArrayList<>();
        for (T element : content) {
            if (filter.test(element)) {
                matches.add(element);
            }
        }
        if (unchanged.hasNext()) {
            unchanged.next(); // throws if the filter added or removed something
        }
        matches.forEach(content::remove);
        return !matches.isEmpty();
    }

    @Override
    public MutableSet<T> clear() {
        content.clear();
        return this;
    }

    @Override
    public MutableSet<T> copy() {
        return new HashMutableSet<>(new HashSet<>(content));
    }

    @Override
    public java.util.Set<T> java() {
        return new JavaSetView<>(this);
    }
}
