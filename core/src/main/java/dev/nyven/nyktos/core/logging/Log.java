package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.functional.supplier.Supplier;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Uncertain;
import org.jetbrains.annotations.Nullable;

/**
 * Writes log messages for one mod.
 *
 * <pre>{@code
 * Log log = logs.of(owner);
 *
 * log.info("Loaded {} offers in {} ms", count, time);
 * log.warn("Cannot save {}", file, exception);          // the exception is added with its stack trace
 * log.debug(() -> "State: " + expensiveDump());         // the lambda runs only if DEBUG is enabled
 * log.with("player", name).info("Bought {}", item);     // [player=Steve] Bought ...
 * }</pre>
 *
 * <p>A log never changes; {@link #with(String, Object)} returns a new one. If a level is not enabled, a call does
 * nothing and makes no text; it only rejects {@code null} parameters.
 *
 * <p>A call never throws, also if an argument, the lambda or a listener does. The exceptions are a {@code null}
 * parameter and a {@link VirtualMachineError} such as {@link OutOfMemoryError}. An endless {@code toString}, which
 * ends in a {@link StackOverflowError}, does not reach the caller either.
 *
 * @see Logs#of(OwnerId)
 */
public final class Log {

    private static final String SUPPLIER_FAILED = "[message supplier failed]";

    private final Logs logs;
    private final OwnerId owner;
    private final Uncertain<String> channel;
    private final ImmutableList<LogField> fields;

    /**
     * Creates a log.
     *
     * @param logs    where the records go
     * @param owner   the mod
     * @param channel the channel, or empty for the normal log of the mod
     * @param fields  the fields that are added to every record
     */
    Log(Logs logs, OwnerId owner, Uncertain<String> channel, ImmutableList<LogField> fields) {
        this.logs = logs;
        this.owner = owner;
        this.channel = channel;
        this.fields = fields;
    }

    /**
     * Returns the mod this log belongs to.
     *
     * @return the id of the mod
     */
    public OwnerId owner() {
        return owner;
    }

    /**
     * Returns the channel of this log.
     *
     * @return the channel, or empty for the normal log of the mod
     */
    public Uncertain<String> channel() {
        return channel;
    }

    /**
     * Returns the name that is printed with every message.
     *
     * @return {@code my-shop}, or {@code my-shop:trades} for a channel
     */
    public String name() {
        return channel.map(topic -> owner + ":" + topic).orElse(owner.value());
    }

    /**
     * Returns the fields that are added to every message.
     *
     * @return the fields in the order they were added
     */
    public ImmutableList<LogField> fields() {
        return fields;
    }

    /**
     * Returns a log that also adds a field to every message, for example the player it is about.
     *
     * @param key   the name of the field; an existing field with this name is replaced at its place
     * @param value the value; it is turned into text now, but a number stays recognizable, see
     *              {@link LogField#of(String, Object)}
     * @return the new log
     * @throws IllegalArgumentException if {@code key} is empty
     */
    public Log with(String key, Object value) {
        return new Log(logs, owner, channel, LogField.put(fields, LogField.of(key, value)));
    }

    /**
     * Checks whether messages of a level are logged. Only needed before expensive work that is no part of the message.
     *
     * @param level the level
     * @return whether the level is enabled for this mod or channel
     */
    public boolean isEnabled(Level level) {
        return Checks.checkParameterNotNull(level, "level").isAtLeast(logs.levelOf(this));
    }

    /**
     * Logs a message with the level {@link Level#TRACE}, see {@link #log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void trace(String template, @Nullable Object... args) {
        log(Level.TRACE, template, args);
    }

    /**
     * Logs a message with the level {@link Level#TRACE} that is made only if it is needed, see
     * {@link #log(Level, Supplier)}.
     *
     * @param message makes the message
     */
    public void trace(Supplier<String> message) {
        log(Level.TRACE, message);
    }

    /**
     * Logs a message with the level {@link Level#DEBUG}, see {@link #log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void debug(String template, @Nullable Object... args) {
        log(Level.DEBUG, template, args);
    }

    /**
     * Logs a message with the level {@link Level#DEBUG} that is made only if it is needed, see
     * {@link #log(Level, Supplier)}.
     *
     * @param message makes the message
     */
    public void debug(Supplier<String> message) {
        log(Level.DEBUG, message);
    }

    /**
     * Logs a message with the level {@link Level#INFO}, see {@link #log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void info(String template, @Nullable Object... args) {
        log(Level.INFO, template, args);
    }

    /**
     * Logs a message with the level {@link Level#INFO} that is made only if it is needed, see
     * {@link #log(Level, Supplier)}.
     *
     * @param message makes the message
     */
    public void info(Supplier<String> message) {
        log(Level.INFO, message);
    }

    /**
     * Logs a message with the level {@link Level#WARN}, see {@link #log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void warn(String template, @Nullable Object... args) {
        log(Level.WARN, template, args);
    }

    /**
     * Logs a message with the level {@link Level#WARN} that is made only if it is needed, see
     * {@link #log(Level, Supplier)}.
     *
     * @param message makes the message
     */
    public void warn(Supplier<String> message) {
        log(Level.WARN, message);
    }

    /**
     * Logs an error with the level {@link Level#WARN}, see {@link #log(Level, Error)}.
     *
     * @param error the error
     */
    public void warn(Error error) {
        log(Level.WARN, error);
    }

    /**
     * Logs a message with the level {@link Level#ERROR}, see {@link #log(Level, String, Object...)}.
     *
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void error(String template, @Nullable Object... args) {
        log(Level.ERROR, template, args);
    }

    /**
     * Logs a message with the level {@link Level#ERROR} that is made only if it is needed, see
     * {@link #log(Level, Supplier)}.
     *
     * @param message makes the message
     */
    public void error(Supplier<String> message) {
        log(Level.ERROR, message);
    }

    /**
     * Logs an error with the level {@link Level#ERROR}, see {@link #log(Level, Error)}.
     *
     * @param error the error
     */
    public void error(Error error) {
        log(Level.ERROR, error);
    }

    /**
     * Logs a message.
     *
     * <p>Each {@code {}} is replaced by the next argument; write {@code \{}} for the characters themselves. Arrays are
     * written with their elements, for example {@code [1, 2]}. A {@code {}} without an argument stays, and surplus
     * arguments are left out. If the last argument is an exception without a {@code {}}, it is added with its stack
     * trace.
     *
     * <p>An argument whose {@code toString} throws is written as {@code [toString threw <exception class>]}, with the
     * full name of the class. In an array, this applies to each element. A {@code null} instead of the array of
     * arguments is one argument that is {@code null}, because {@code log.info("{}", null)} means that in Java.
     * A backslash has no other meaning than in front of {@code {}}.
     *
     * @param level    the level
     * @param template the message with {@code {}} for each argument
     * @param args     the arguments
     */
    public void log(Level level, String template, @Nullable Object... args) {
        Checks.checkParameterNotNull(template, "template");
        if (isEnabled(level)) {
            logs.write(this, level, MessageFormatter.format(template, args));
        }
    }

    /**
     * Logs a message that is made only if the level is enabled. If making it fails, the message is
     * {@code [message supplier failed]} with the exception. The message is the same, without an exception, if the
     * supplier returns {@code null}.
     *
     * @param level   the level
     * @param message makes the message
     */
    public void log(Level level, Supplier<String> message) {
        Checks.checkParameterNotNull(message, "message");
        if (isEnabled(level)) {
            logs.write(this, level, ForeignCode.run(message::get).fold(
                    text -> new MessageFormatter.Message(text, text, Uncertain.empty()),
                    error -> new MessageFormatter.Message(SUPPLIER_FAILED, SUPPLIER_FAILED,
                            MessageFormatter.format(error).cause())));
        }
    }

    /**
     * Logs an error with its code, path, owner and message. The exception behind it is added with its stack trace.
     *
     * <p>A combined error is one message with the number of errors in the first line and then one line for each part.
     * An exception behind a part is then only named, with its message, in a line below it. A line break inside of an
     * error is written as the two characters {@code \n}.
     *
     * @param level the level
     * @param error the error
     */
    public void log(Level level, Error error) {
        Checks.checkParameterNotNull(error, "error");
        if (isEnabled(level)) {
            logs.write(this, level, MessageFormatter.format(error));
        }
    }

    /**
     * Returns the name and the fields.
     *
     * @return the text, for example {@code Log[my-shop:trades] [player=Steve]}
     */
    @Override
    public String toString() {
        return "Log[" + name() + "]" + (fields.isEmpty() ? "" : " " + LogField.join(fields));
    }
}
