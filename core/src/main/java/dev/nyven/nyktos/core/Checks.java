package dev.nyven.nyktos.core;

import java.time.Duration;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.Nullable;

/**
 * Checks for wrong use by the programmer: each one throws and names the parameter, or returns the value.
 *
 * <p>A public method checks every parameter once, because the annotations for {@code null} have no effect at
 * run time. A failure that can happen in normal use, such as wrong text in a config, is a {@code Result} and
 * not one of these checks.
 *
 * <pre>{@code
 * this.name = Checks.checkParameterNotEmpty(name, "name");
 * }</pre>
 *
 * <p>All messages have the form {@code Parameter '<name>' must ...} or {@code Function '<name>' must ...}.
 * Every check of a parameter that can be {@code null} also rejects {@code null}, with the message
 * {@code Parameter '<name>' must not be null}.
 *
 * <p>Only the value is checked, not the other parameters of a check. They must not be {@code null} either, but a
 * {@code name} that is {@code null} only shows up as {@code 'null'} in the message.
 */
public final class Checks {

    private Checks() {
    }

    /**
     * Checks that a parameter is not {@code null}.
     *
     * @param value the value of the parameter
     * @param name  the name of the parameter, for the message
     * @param <T>   the type of the parameter
     * @return {@code value}
     * @throws NullPointerException if {@code value} is {@code null}, with the message
     *                              {@code Parameter '<name>' must not be null}
     */
    @Contract("null, _ -> fail")
    public static <T> T checkParameterNotNull(@Nullable T value, String name) {
        if (value == null) {
            throw new NullPointerException("Parameter '" + name + "' must not be null");
        }
        return value;
    }

    /**
     * Checks that an array and all its elements are not {@code null}.
     *
     * <p>The array is not copied. A caller that keeps it copies it first and checks the copy, because another
     * thread could change the original in between.
     *
     * @param elements the array
     * @param name     the name of the parameter, for the message
     * @param <T>      the type of the elements
     * @return {@code elements} itself
     * @throws NullPointerException if the array or an element is {@code null}; for an element the message is
     *                              {@code Parameter '<name>[<index>]' must not be null}, with the index of the
     *                              first one
     */
    @Contract("null, _ -> fail")
    public static <T> T[] checkParameterElementsNotNull(@Nullable T @Nullable [] elements, String name) {
        T[] checked = checkParameterNotNull(elements, name);
        for (int i = 0; i < checked.length; i++) {
            if (checked[i] == null) {
                throw new NullPointerException("Parameter '" + name + "[" + i + "]' must not be null");
            }
        }
        return checked;
    }

    /**
     * Checks that a text is not empty. Text of spaces only is accepted.
     *
     * @param value the text
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code value} is empty, with the message
     *                                  {@code Parameter '<name>' must not be empty}
     */
    @Contract("null, _ -> fail")
    public static String checkParameterNotEmpty(@Nullable String value, String name) {
        String checked = checkParameterNotNull(value, name);
        if (checked.isEmpty()) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be empty");
        }
        return checked;
    }

    /**
     * Checks that a list, a set or anything else that can be iterated has at least one element.
     *
     * <p>It creates an iterator to find out. Something that can be read only once, such as
     * {@code stream::iterator}, is used up afterwards; copy it first and check the copy.
     *
     * @param value what has the elements
     * @param name  the name of the parameter, for the message
     * @param <C>   the type of what has the elements
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if there is no element, with the message
     *                                  {@code Parameter '<name>' must not be empty}
     */
    @Contract("null, _ -> fail")
    public static <C extends Iterable<?>> C checkParameterNotEmpty(@Nullable C value, String name) {
        C checked = checkParameterNotNull(value, name);
        if (!checked.iterator().hasNext()) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be empty");
        }
        return checked;
    }

    /**
     * Checks that a value is one of those that are allowed.
     *
     * <p>It compares with one allowed value after the other, so it is meant for a small number of them.
     *
     * @param value   the value
     * @param allowed the allowed values; this is not checked, so {@code null} fails without a helpful message
     * @param name    the name of the parameter, for the message
     * @param <T>     the type of the value
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if no allowed value equals it, with the message
     *                                  {@code Parameter '<name>' must be one of <allowed>: <value>}, where
     *                                  {@code <allowed>} is the {@link Object#toString()} of {@code allowed}
     */
    @Contract("null, _, _ -> fail")
    public static <T> T checkParameterOneOf(@Nullable T value, Iterable<T> allowed, String name) {
        T checked = checkParameterNotNull(value, name);
        for (T candidate : allowed) {
            if (candidate.equals(checked)) {
                return checked;
            }
        }
        throw new IllegalArgumentException("Parameter '" + name + "' must be one of " + allowed + ": " + checked);
    }

    /**
     * Checks that a number is zero or more.
     *
     * @param value the number
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws IllegalArgumentException if {@code value} is negative, with the message
     *                                  {@code Parameter '<name>' must not be negative: <value>}
     */
    public static int checkParameterNotNegative(int value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be negative: " + value);
        }
        return value;
    }

    /**
     * Checks that a duration is zero or longer, for example a waiting time where zero means not to wait.
     *
     * @param value the duration
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code value} is negative, with the message
     *                                  {@code Parameter '<name>' must not be negative: <value>}
     */
    @Contract("null, _ -> fail")
    public static Duration checkParameterNotNegative(@Nullable Duration value, String name) {
        Duration checked = checkParameterNotNull(value, name);
        if (checked.isNegative()) {
            throw new IllegalArgumentException("Parameter '" + name + "' must not be negative: " + checked);
        }
        return checked;
    }

    /**
     * Checks that a number is one or more.
     *
     * @param value the number
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws IllegalArgumentException if {@code value} is zero or negative, with the message
     *                                  {@code Parameter '<name>' must be positive: <value>}
     */
    public static int checkParameterPositive(int value, String name) {
        checkParameterPositive((long) value, name);
        return value;
    }

    /**
     * Checks that a large number is one or more.
     *
     * @param value the number
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws IllegalArgumentException if {@code value} is zero or negative, with the message
     *                                  {@code Parameter '<name>' must be positive: <value>}
     */
    public static long checkParameterPositive(long value, String name) {
        if (value <= 0) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be positive: " + value);
        }
        return value;
    }

    /**
     * Checks that a duration is longer than zero.
     *
     * @param value the duration
     * @param name  the name of the parameter, for the message
     * @return {@code value}
     * @throws NullPointerException     if {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code value} is zero or negative, with the message
     *                                  {@code Parameter '<name>' must be positive: <value>}
     */
    @Contract("null, _ -> fail")
    public static Duration checkParameterPositive(@Nullable Duration value, String name) {
        Duration checked = checkParameterNotNull(value, name);
        if (checked.isNegative() || checked.isZero()) {
            throw new IllegalArgumentException("Parameter '" + name + "' must be positive: " + checked);
        }
        return checked;
    }

    /**
     * Checks that a function passed in by the caller did not return {@code null}.
     *
     * @param value what the function returned
     * @param name  the name of the parameter that holds the function, for the message
     * @param <T>   the type of the result
     * @return {@code value}
     * @throws NullPointerException if {@code value} is {@code null}, with the message
     *                              {@code Function '<name>' must not return null}
     */
    @Contract("null, _ -> fail")
    public static <T> T checkReturnedNotNull(@Nullable T value, String name) {
        if (value == null) {
            throw new NullPointerException("Function '" + name + "' must not return null");
        }
        return value;
    }
}
