package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.Sets;
import dev.nyven.nyktos.core.owner.OwnerId;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * Says which log records a listener gets. All conditions must be true.
 *
 * <pre>{@code
 * LogFilter.atLeast(Level.ERROR)                              // the errors of all mods
 * LogFilter.all().withOwner(shop).withChannel("trades")       // one channel
 * LogFilter.all().withField("tournament", 42)                 // everything about one tournament
 * }</pre>
 *
 * <p>Only records whose level is enabled in {@link Logs} get this far. A filter cannot bring back others.
 *
 * <p>A filter never changes; every method returns a new one.
 */
public final class LogFilter {

    private final Level lowest;
    private final @Nullable OwnerId owner;
    private final @Nullable String channel;

    /** Only the texts count, so the values are stored as texts. */
    private final ImmutableList<LogField> fields;

    private LogFilter(Level lowest, @Nullable OwnerId owner, @Nullable String channel, ImmutableList<LogField> fields) {
        this.lowest = lowest;
        this.owner = owner;
        this.channel = channel;
        this.fields = fields;
    }

    /**
     * Accepts every record. The same as {@link #atLeast(Level)} with {@link Level#TRACE}.
     *
     * @return the filter
     */
    public static LogFilter all() {
        return atLeast(Level.TRACE);
    }

    /**
     * Accepts records from a level on.
     *
     * @param level the lowest level
     * @return the filter
     */
    public static LogFilter atLeast(Level level) {
        return new LogFilter(Checks.checkParameterNotNull(level, "level"), null, null, Lists.immutableOf());
    }

    /**
     * Returns a filter that accepts only one mod, with the other conditions of this one.
     *
     * @param owner the mod
     * @return the new filter
     */
    public LogFilter withOwner(OwnerId owner) {
        return new LogFilter(lowest, Checks.checkParameterNotNull(owner, "owner"), channel, fields);
    }

    /**
     * Returns a filter that accepts only one channel, with the other conditions of this one. Without an owner, these
     * are the channels with this name of all mods.
     *
     * @param channel the channel
     * @return the new filter
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public LogFilter withChannel(String channel) {
        return new LogFilter(lowest, owner, Checks.checkParameterNotEmpty(channel, "channel"), fields);
    }

    /**
     * Returns a filter that accepts only records with a certain field, with the other conditions of this one.
     *
     * <p>The value is turned into text now, as in {@link Log#with(String, Object)}, and only the texts are compared,
     * exactly. So {@code 42}, {@code 42L} and {@code "42"} are the same here, but {@code 42} and {@code 42.0} are not.
     *
     * <p>Conditions for different keys must all be true. A second call with the same key replaces the first one,
     * because a record has only one value for each key.
     *
     * @param key   the name of the field; a record without it is not accepted
     * @param value the value
     * @return the new filter
     * @throws IllegalArgumentException if {@code key} is empty
     */
    public LogFilter withField(String key, Object value) {
        LogField field = LogField.of(key, value);
        return new LogFilter(lowest, owner, channel, LogField.put(fields, LogField.of(key, field.value())));
    }

    /**
     * Checks whether a record passes.
     *
     * @param record the record
     * @return whether all conditions are true for it
     */
    public boolean accepts(LogRecord record) {
        Checks.checkParameterNotNull(record, "record");
        return record.level().isAtLeast(lowest)
                && (owner == null || owner.equals(record.owner()))
                && (channel == null || channel.equals(record.channel().orNull()))
                && fields.all(expected -> record.fields().any(field ->
                        field.key().equals(expected.key()) && field.value().equals(expected.value())));
    }

    /**
     * Checks whether another filter has the same conditions. The order in which they were added does not matter, and of
     * the value of a field only the text counts.
     *
     * @param other the object to compare with
     * @return whether it is a filter with equal conditions
     */
    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof LogFilter filter
                && lowest == filter.lowest
                && Objects.equals(owner, filter.owner)
                && Objects.equals(channel, filter.channel)
                && Sets.immutableFrom(fields).equals(Sets.immutableFrom(filter.fields));
    }

    /**
     * Returns the hash code of the conditions.
     *
     * @return the hash code
     */
    @Override
    public int hashCode() {
        return Objects.hash(lowest, owner, channel, Sets.immutableFrom(fields));
    }

    /**
     * Returns the conditions.
     *
     * @return the text, for example {@code LogFilter[level>=INFO, owner=my-shop, channel=trades, tournament=42]}
     */
    @Override
    public String toString() {
        return "LogFilter[level>=" + lowest
                + (owner == null ? "" : ", owner=" + owner)
                + (channel == null ? "" : ", channel=" + channel)
                + (fields.isEmpty() ? "" : ", " + fields.join(", "))
                + "]";
    }
}
