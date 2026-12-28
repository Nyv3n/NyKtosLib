package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Uncertain;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * An exception as text. It can be kept, because unlike the exception it does not hold the classes of a mod.
 *
 * @param type       the full name of the exception class
 * @param message    the message of the exception, if it has one
 * @param stackTrace the full stack trace as Java prints it, with the causes, in several lines
 */
public record LogCause(String type, Uncertain<String> message, String stackTrace) {

    /** An exception can make a new cause on every call, so the way through them needs an end. */
    private static final int MOST_CAUSES = 100;

    /** Checks the values. */
    public LogCause {
        Checks.checkParameterNotNull(type, "type");
        Checks.checkParameterNotNull(message, "message");
        Checks.checkParameterNotNull(stackTrace, "stackTrace");
    }

    /**
     * Turns an exception into text. Never fails: what cannot be read because the exception itself throws is replaced by
     * a note in square brackets, and the rest stays. Only a {@link VirtualMachineError} reaches the caller, but not a
     * {@link StackOverflowError}.
     *
     * @param exception the exception
     * @return the text of it
     */
    public static LogCause of(Throwable exception) {
        Checks.checkParameterNotNull(exception, "exception");
        return new LogCause(
                exception.getClass().getName(),
                ForeignCode.run(() -> Uncertain.of(exception.getMessage()))
                        .orElseGet(error -> Uncertain.of(MessageFormatter.note("getMessage", error))),
                ForeignCode.run(() -> printed(exception)).orElseGet(error -> collected(exception)));
    }

    /**
     * Returns the stack trace.
     *
     * @return the same as {@link #stackTrace()}
     */
    @Override
    public String toString() {
        return stackTrace;
    }

    private static String printed(Throwable exception) {
        StringWriter text = new StringWriter();
        exception.printStackTrace(new PrintWriter(text, true));
        return text.toString();
    }

    /** Puts together what can be read of an exception that Java cannot print. */
    private static String collected(Throwable exception) {
        StringBuilder text = new StringBuilder();
        collect(text, "", exception, Collections.newSetFromMap(new IdentityHashMap<>()));
        return text.toString();
    }

    private static void collect(StringBuilder text, String title, Throwable exception, Set<Throwable> seen) {
        String line = System.lineSeparator();
        String header = title + ForeignCode.run(() -> String.valueOf(exception.toString()))
                .orElseGet(error -> exception.getClass().getName() + ": " + MessageFormatter.note("toString", error));
        if (seen.size() == MOST_CAUSES || !seen.add(exception)) {
            text.append(header).append(" [not shown again]").append(line);
            return;
        }
        text.append(header).append(line);
        text.append(ForeignCode.run(() -> Lists.immutableOf(exception.getStackTrace())
                        .map(frame -> "\tat " + frame + line).join(""))
                .orElseGet(error -> "\t" + MessageFormatter.note("getStackTrace", error) + line));
        for (Throwable suppressed : exception.getSuppressed()) {
            collect(text, "Suppressed: ", suppressed, seen);
        }
        ForeignCode.run(() -> Uncertain.of(exception.getCause()))
                .inspect(cause -> cause.ifPresent(present -> collect(text, "Caused by: ", present, seen)))
                .inspectError(error -> text.append("Caused by: ")
                        .append(MessageFormatter.note("getCause", error)).append(line));
    }
}
