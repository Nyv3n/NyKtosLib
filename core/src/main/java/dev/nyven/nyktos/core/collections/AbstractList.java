package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import java.util.Iterator;
import org.jetbrains.annotations.Nullable;

/**
 * What all lists have in common: searching, equality and the text form, on top of the iterator.
 *
 * @param <T> the type of the elements
 */
abstract sealed class AbstractList<T> implements List<T>
        permits ArrayMutableList, ArrayImmutableList, CopyOnWriteList {

    /** Creates the list. */
    AbstractList() {
    }

    @Override
    public boolean contains(T element) {
        return indexOf(element) >= 0;
    }

    @Override
    public int indexOf(T element) {
        Checks.checkParameterNotNull(element, "element");
        int index = 0;
        for (T each : this) {
            if (element.equals(each)) {
                return index;
            }
            index++;
        }
        return -1;
    }

    @Override
    public int lastIndexOf(T element) {
        Checks.checkParameterNotNull(element, "element");
        int last = -1;
        int index = 0;
        for (T each : this) {
            if (element.equals(each)) {
                last = index;
            }
            index++;
        }
        return last;
    }

    @Override
    public boolean equals(@Nullable Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof List<?> list)) {
            return false;
        }
        Iterator<T> mine = iterator();
        Iterator<?> theirs = list.iterator();
        while (mine.hasNext() && theirs.hasNext()) {
            if (!mine.next().equals(theirs.next())) {
                return false;
            }
        }
        return !mine.hasNext() && !theirs.hasNext();
    }

    @Override
    public int hashCode() {
        int hash = 1;
        for (T element : this) {
            hash = 31 * hash + element.hashCode();
        }
        return hash;
    }

    /**
     * Returns the content in the form of the JDK, for example {@code [a, b]}.
     *
     * @return the text
     */
    @Override
    public String toString() {
        return "[" + join(", ") + "]";
    }
}
