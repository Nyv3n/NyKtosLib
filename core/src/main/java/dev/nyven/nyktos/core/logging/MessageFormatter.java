package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Uncertain;
import java.lang.reflect.Array;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.StringJoiner;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.Nullable;

/**
 * Turns the arguments of a message into text without ever failing, whatever their {@code toString} does. Only a
 * {@link VirtualMachineError} reaches the caller, but not a {@link StackOverflowError}.
 *
 * <p>For every feature that shows objects of other mods in a message.
 */
@ApiStatus.Internal
public final class MessageFormatter {

    private static final String PLACE = "{}";
    private static final String ESCAPED_PLACE = "\\{}";

    private MessageFormatter() {
    }

    /**
     * Fills arguments into a message. The rules are described at {@link Log#log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     * @return the finished message
     */
    public static Message format(String template, @Nullable Object... args) {
        Checks.checkParameterNotNull(template, "template");
        // Java passes null for the array itself in log.info("{}", null).
        @Nullable Object[] values = args != null ? args : new Object[] {null};
        StringBuilder text = new StringBuilder(template.length() + 16 * values.length);
        int used = 0;
        int position = 0;
        while (position < template.length()) {
            if (template.startsWith(ESCAPED_PLACE, position)) {
                text.append(PLACE);
                position += ESCAPED_PLACE.length();
            } else if (template.startsWith(PLACE, position)) {
                text.append(used < values.length ? render(values[used++]) : PLACE);
                position += PLACE.length();
            } else {
                text.append(template.charAt(position++));
            }
        }
        Uncertain<LogCause> cause = used < values.length && values[values.length - 1] instanceof Throwable exception
                ? Uncertain.of(LogCause.of(exception)) : Uncertain.empty();
        return new Message(template, text.toString(), cause);
    }

    /**
     * Turns an error into a message, as described at {@link Log#log(Level, Error)}.
     *
     * @param error the error
     * @return the finished message
     */
    public static Message format(Error error) {
        Checks.checkParameterNotNull(error, "error");
        if (error instanceof Error.Single single) {
            String text = lineOf(single);
            return new Message(text, text, single.cause().map(LogCause::of));
        }
        StringBuilder text = new StringBuilder(error.message());
        for (Error.Single part : error.errors()) {
            text.append("\n  ").append(lineOf(part));
            part.cause().ifPresent(cause -> text.append("\n    caused by ").append(singleLine(render(cause))));
        }
        return new Message(text.toString(), text.toString(), Uncertain.empty());
    }

    /**
     * Turns any object into text; an array with its elements. An array inside of itself is written as {@code [...]}.
     *
     * @param value the object
     * @return its text; {@code null} for {@code null} and if {@code toString} returns it, and
     *         {@code [toString threw <exception class>]} if it throws, also for a {@link StackOverflowError}
     */
    public static String render(@Nullable Object value) {
        return value == null ? "null" : render(value, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    /** The arrays around the value are needed, because an array can contain itself. */
    private static String render(Object value, Set<Object> arraysAround) {
        if (!value.getClass().isArray()) {
            return ForeignCode.run(() -> String.valueOf(value.toString()))
                    .orElseGet(error -> note("toString", error));
        }
        if (!arraysAround.add(value)) {
            return "[...]";
        }
        StringJoiner text = new StringJoiner(", ", "[", "]");
        for (int i = 0; i < Array.getLength(value); i++) {
            Object element = Array.get(value, i);
            text.add(element == null ? "null" : render(element, arraysAround));
        }
        arraysAround.remove(value);
        return text.toString();
    }

    /** The code of an error belongs to a mod, and its name can fail. Everything else is text. */
    private static String lineOf(Error.Single error) {
        return ForeignCode.run(error::toString).orElseGet(failure -> singleLine(note("name", failure)
                + error.path().map(path -> " at " + path).orElse("")
                + error.owner().map(owner -> " (" + owner + ")").orElse("")
                + ": " + error.message()));
    }

    /**
     * Says that a method of a mod has failed, to stand where its result would be.
     *
     * @param method  the name of the method
     * @param failure what {@link ForeignCode} returned for it
     * @return the text, for example {@code [toString threw java.lang.IllegalStateException]}
     */
    static String note(String method, Error failure) {
        return failure.errors().first().flatMap(Error.Single::cause)
                .map(thrown -> "[" + method + " threw " + thrown.getClass().getName() + "]")
                .orElse("[" + method + " returned null]");
    }

    /**
     * Writes line breaks as the two characters {@code \n}, so that a text stays on one line.
     *
     * @param text the text
     * @return the text without line breaks
     */
    static String singleLine(String text) {
        return text.replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
    }

    /**
     * A message with its arguments filled in.
     *
     * @param template the message before that
     * @param text     the finished message
     * @param cause    the exception that belongs to it, if there is one
     */
    public record Message(String template, String text, Uncertain<LogCause> cause) {

        /** Checks the values. */
        public Message {
            Checks.checkParameterNotNull(template, "template");
            Checks.checkParameterNotNull(text, "text");
            Checks.checkParameterNotNull(cause, "cause");
        }
    }
}
