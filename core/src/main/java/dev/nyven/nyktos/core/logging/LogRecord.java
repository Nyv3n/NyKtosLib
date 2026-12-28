package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Uncertain;
import java.time.Instant;

/**
 * One logged message, as listeners and the recent errors get it.
 *
 * <p>It never changes and holds only text, so it can be kept. A listener that writes lines uses {@link #line()} and
 * {@link #outputLevel()}, and then {@link #cause()}.
 */
public final class LogRecord {

    private final OwnerId owner;
    private final Uncertain<String> channel;
    private final String name;
    private final ImmutableList<LogField> fields;
    private final Level level;
    private final MessageFormatter.Message message;
    private final String thread;
    private final Instant time;

    /**
     * Creates a record.
     *
     * @param log     the log that was called; gives owner, channel and fields
     * @param level   the level
     * @param message the finished message
     * @param thread  the name of the thread that logged
     * @param time    when it was logged
     */
    LogRecord(Log log, Level level, MessageFormatter.Message message, String thread, Instant time) {
        // Not the log itself: it leads to the logs with all their listeners.
        this.owner = log.owner();
        this.channel = log.channel();
        this.name = log.name();
        this.fields = log.fields();
        this.level = level;
        this.message = message;
        this.thread = thread;
        this.time = time;
    }

    /**
     * Returns the mod that logged the message.
     *
     * @return the id of the mod
     */
    public OwnerId owner() {
        return owner;
    }

    /**
     * Returns the channel the message was logged to.
     *
     * @return the channel, or empty for the normal log of the mod
     */
    public Uncertain<String> channel() {
        return channel;
    }

    /**
     * Returns the name of the log.
     *
     * @return {@code my-shop}, or {@code my-shop:trades} for a channel
     */
    public String name() {
        return name;
    }

    /**
     * Returns the level the message was logged with.
     *
     * @return the level
     */
    public Level level() {
        return level;
    }

    /**
     * Returns the level to write the message with. {@link Level#TRACE} and {@link Level#DEBUG} become
     * {@link Level#INFO}, because a server usually hides them although an admin has enabled them here. {@link #line()}
     * then names the real level. {@link Logs#setPlatformLevel(Level)} compares {@link #level()}, not this one.
     *
     * @return at least {@link Level#INFO}
     */
    public Level outputLevel() {
        return level.isAtLeast(Level.INFO) ? level : Level.INFO;
    }

    /**
     * Returns the message before the arguments were filled in. Useful to group equal messages.
     *
     * @return the text with {@code {}}, or the same as {@link #message()} if there was none
     */
    public String template() {
        return message.template();
    }

    /**
     * Returns the message without level and fields.
     *
     * @return the message
     */
    public String message() {
        return message.text();
    }

    /**
     * Returns the text to write: the level if it is {@link Level#TRACE} or {@link Level#DEBUG}, the fields, and the
     * message.
     *
     * @return the text, for example {@code [DEBUG] [player=Steve, shop=3] Bought 3 apples}
     */
    public String line() {
        return (level.isAtLeast(Level.INFO) ? "" : "[" + level + "] ") + textWithFields();
    }

    /**
     * Returns the fields of the message.
     *
     * @return the fields in the order they were added
     */
    public ImmutableList<LogField> fields() {
        return fields;
    }

    /**
     * Returns the exception that was logged with the message.
     *
     * @return the exception as text, if there was one
     */
    public Uncertain<LogCause> cause() {
        return message.cause();
    }

    /**
     * Returns the thread that logged the message.
     *
     * @return the name of the thread
     */
    public String thread() {
        return thread;
    }

    /**
     * Returns when the message was logged.
     *
     * @return the time
     */
    public Instant time() {
        return time;
    }

    /**
     * Returns the record as one entry of a log, with name, level, fields and message, but without the exception.
     *
     * @return the text, for example {@code [my-shop/WARN] [player=Steve] Cannot save offers.yml}
     */
    @Override
    public String toString() {
        return "[" + name + "/" + level + "] " + textWithFields();
    }

    private String textWithFields() {
        return (fields.isEmpty() ? "" : LogField.join(fields) + " ") + message.text();
    }
}
