package dev.nyven.nyktos.core.collections;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.functional.function.ThrowingFunction;
import dev.nyven.nyktos.core.functional.predicate.ThrowingBiPredicate;
import dev.nyven.nyktos.core.functional.predicate.ThrowingPredicate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import org.jetbrains.annotations.Nullable;

/**
 * The loops that lists, sets and maps share: copying, checking for {@code null}, filtering and converting.
 *
 * <p>Every method returns something new that the caller may keep and build a collection around, without copying
 * it again.
 */
final class Collections {

    private Collections() {
    }

    /**
     * Copies an array and checks the copy for {@code null}.
     *
     * @param elements the array
     * @return a new array of the type {@code Object[]}, whatever the type of the given one is
     * @throws NullPointerException if an element is {@code null}; the message has its position
     */
    static Object[] copied(Object[] elements) {
        Checks.checkParameterNotNull(elements, "elements");
        Object[] copy = Arrays.copyOf(elements, elements.length, Object[].class);
        return Checks.checkParameterElementsNotNull(copy, "elements");
    }

    /**
     * Copies elements to an array and checks them for {@code null}.
     *
     * @param elements the elements; read once
     * @return a new array in the order they were read
     * @throws NullPointerException if an element is {@code null}; the message has its position
     */
    static Object[] copied(Iterable<?> elements) {
        return copied(elements, "elements");
    }

    /**
     * Copies the elements that pass a check.
     *
     * @param elements  the elements
     * @param predicate the check
     * @param <T>       the type of the elements
     * @param <X>       the exception the check may throw
     * @return a new array
     * @throws X if {@code predicate} throws it
     */
    static <T, X extends Exception> Object[] filtered(
            Iterable<? extends T> elements, ThrowingPredicate<? super T, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        ArrayList<T> kept = new ArrayList<>();
        for (T element : elements) {
            if (predicate.test(element)) {
                kept.add(element);
            }
        }
        return kept.toArray();
    }

    /**
     * Converts every element.
     *
     * @param elements the elements
     * @param mapper   converts one element
     * @param <T>      the type of the elements
     * @param <X>      the exception the function may throw
     * @return a new array of the results
     * @throws X if {@code mapper} throws it
     */
    static <T, X extends Exception> Object[] mapped(
            Iterable<? extends T> elements, ThrowingFunction<? super T, ?, X> mapper) throws X {
        Checks.checkParameterNotNull(mapper, "mapper");
        ArrayList<Object> converted = new ArrayList<>();
        for (T element : elements) {
            converted.add(Checks.checkReturnedNotNull(mapper.apply(element), "mapper"));
        }
        return converted.toArray();
    }

    /**
     * Converts every element to any number of new ones.
     *
     * @param elements the elements
     * @param mapper   returns the new elements for one element
     * @param <T>      the type of the elements
     * @param <X>      the exception the function may throw
     * @return a new array of all new elements
     * @throws X if {@code mapper} throws it
     */
    static <T, X extends Exception> Object[] flatMapped(
            Iterable<? extends T> elements, ThrowingFunction<? super T, ? extends Iterable<?>, X> mapper) throws X {
        Checks.checkParameterNotNull(mapper, "mapper");
        ArrayList<Object> converted = new ArrayList<>();
        for (T element : elements) {
            for (Object part : Checks.checkReturnedNotNull(mapper.apply(element), "mapper")) {
                converted.add(Checks.checkReturnedNotNull(part, "mapper"));
            }
        }
        return converted.toArray();
    }

    /**
     * Sorts elements into groups with the same key.
     *
     * @param elements    the elements
     * @param keyFunction returns the key for an element
     * @param <T>         the type of the elements
     * @param <K>         the type of the keys
     * @param <X>         the exception the function may throw
     * @return a new map from each key to its elements, in their order
     * @throws X if {@code keyFunction} throws it
     */
    static <T, K, X extends Exception> HashMap<K, ArrayList<T>> grouped(
            Iterable<? extends T> elements, ThrowingFunction<? super T, ? extends K, X> keyFunction) throws X {
        Checks.checkParameterNotNull(keyFunction, "keyFunction");
        HashMap<K, ArrayList<T>> groups = new HashMap<>();
        for (T element : elements) {
            K key = Checks.checkReturnedNotNull(keyFunction.apply(element), "keyFunction");
            groups.computeIfAbsent(key, missing -> new ArrayList<>()).add(element);
        }
        return groups;
    }

    /**
     * Makes one entry per element.
     *
     * @param elements      the elements
     * @param keyFunction   returns the key for an element
     * @param valueFunction returns the value for an element
     * @param <T>           the type of the elements
     * @param <K>           the type of the keys
     * @param <V>           the type of the values
     * @param <X>           the exception the first function may throw
     * @param <Y>           the exception the second function may throw
     * @return a new map
     * @throws X                        if {@code keyFunction} throws it
     * @throws Y                        if {@code valueFunction} throws it
     * @throws IllegalArgumentException if two elements have the same key
     */
    static <T, K, V, X extends Exception, Y extends Exception> HashMap<K, V> associated(
            Iterable<? extends T> elements,
            ThrowingFunction<? super T, ? extends K, X> keyFunction,
            ThrowingFunction<? super T, ? extends V, Y> valueFunction) throws X, Y {
        Checks.checkParameterNotNull(keyFunction, "keyFunction");
        Checks.checkParameterNotNull(valueFunction, "valueFunction");
        HashMap<K, V> entries = new HashMap<>();
        for (T element : elements) {
            putNew(entries, Checks.checkReturnedNotNull(keyFunction.apply(element), "keyFunction"),
                    Checks.checkReturnedNotNull(valueFunction.apply(element), "valueFunction"));
        }
        return entries;
    }

    /**
     * Copies elements to an array and checks them for {@code null}, for a parameter with another name.
     *
     * @param elements the elements; read once
     * @param name     the name of the parameter, for the message
     * @return a new array in the order they were read
     * @throws NullPointerException if an element is {@code null}; the message has the name and the position
     */
    static Object[] copied(Iterable<?> elements, String name) {
        Checks.checkParameterNotNull(elements, name);
        ArrayList<Object> copy = new ArrayList<>();
        elements.forEach(copy::add);
        return Checks.checkParameterElementsNotNull(copy.toArray(), name);
    }

    /**
     * Copies elements to a set of the JDK. The first one of equal elements stays.
     *
     * @param elements the elements, each of the type {@code T} and not {@code null}
     * @param <T>      the type of the elements
     * @return a new set
     */
    @SuppressWarnings("unchecked") // only elements of this type are in the array
    static <T> HashSet<T> hashed(Object[] elements) {
        return new HashSet<>((java.util.List<T>) Arrays.asList(elements));
    }

    /**
     * Copies the entries that pass a check. If a concurrent map returns a key twice, its last value counts.
     *
     * @param entries   the entries
     * @param predicate the check for a key and its value
     * @param <K>       the type of the keys
     * @param <V>       the type of the values
     * @param <X>       the exception the check may throw
     * @return a new map
     * @throws X if {@code predicate} throws it
     */
    static <K, V, X extends Exception> HashMap<K, V> filteredEntries(
            Map<K, V> entries, ThrowingBiPredicate<? super K, ? super V, X> predicate) throws X {
        Checks.checkParameterNotNull(predicate, "predicate");
        HashMap<K, V> kept = new HashMap<>();
        for (Map.Entry<K, V> entry : entries) {
            if (predicate.test(entry.key(), entry.value())) {
                kept.put(entry.key(), entry.value());
            } else {
                kept.remove(entry.key());
            }
        }
        return kept;
    }

    /**
     * Copies entries with converted values. If a concurrent map returns a key twice, its last value counts.
     *
     * @param entries the entries
     * @param mapper  converts one value
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @param <R>     the type of the new values
     * @param <X>     the exception the function may throw
     * @return a new map
     * @throws X if {@code mapper} throws it
     */
    static <K, V, R, X extends Exception> HashMap<K, R> mappedValues(
            Map<K, V> entries, ThrowingFunction<? super V, ? extends R, X> mapper) throws X {
        Checks.checkParameterNotNull(mapper, "mapper");
        HashMap<K, R> converted = new HashMap<>();
        for (Map.Entry<K, V> entry : entries) {
            converted.put(entry.key(), Checks.checkReturnedNotNull(mapper.apply(entry.value()), "mapper"));
        }
        return converted;
    }

    /**
     * Stores an entry whose key must not be in the map yet.
     *
     * @param entries the map to write to
     * @param key     the key
     * @param value   the value
     * @param <K>     the type of the keys
     * @param <V>     the type of the values
     * @throws IllegalArgumentException if the key is in the map already; the message names it
     */
    static <K, V> void putNew(java.util.Map<K, V> entries, K key, V value) {
        if (entries.putIfAbsent(key, value) != null) {
            throw new IllegalArgumentException("The key is given twice: " + key);
        }
    }

    /**
     * Accepts an object from a method of the JDK that takes any object. One of another type does no harm where it is
     * only compared: it is not found.
     *
     * @param object the object
     * @param name   the name of the parameter, for the message
     * @param <T>    the type that is expected
     * @return {@code object}
     * @throws NullPointerException if {@code object} is {@code null}
     */
    @SuppressWarnings("unchecked") // see above
    static <T> T searched(@Nullable Object object, String name) {
        return (T) Checks.checkParameterNotNull(object, name);
    }
}
