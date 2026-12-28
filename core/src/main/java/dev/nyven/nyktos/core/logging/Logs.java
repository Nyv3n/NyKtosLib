package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ConcurrentList;
import dev.nyven.nyktos.core.collections.ConcurrentMap;
import dev.nyven.nyktos.core.collections.ConcurrentSet;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.ImmutableSet;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.collections.Maps;
import dev.nyven.nyktos.core.collections.Sets;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Uncertain;
import dev.nyven.nyktos.core.result.Unit;
import dev.nyven.nyktos.core.text.LineBreaks;
import java.time.Clock;
import java.time.Duration;
import org.jetbrains.annotations.Nullable;

/**
 * Creates the logs of all mods and manages their levels, listeners and recent errors.
 *
 * <p>There is one object of this class per running library. The platform creates it with the listener that writes to
 * the log of the server.
 *
 * <p>What happens to a message whose level is enabled:
 *
 * <ol>
 *   <li>It is turned into a {@link LogRecord}, which holds only text, and counted. {@link Level#WARN} and
 *       {@link Level#ERROR} are also kept as recent errors.
 *   <li>The platform listener gets it on the thread that logs, so nothing is missing after a crash. It gets only
 *       records from {@link #platformLevel()} on.
 *   <li>Every attached listener whose filter accepts it gets it later, on a thread of its own. So a slow listener
 *       never delays the code that logs.
 * </ol>
 *
 * <p>A <b>channel</b> is a second log of a mod for one topic, for example {@code my-shop:trades}. It has its own level
 * if one is set, and {@link #setSeparate(OwnerId, String, boolean)} keeps it out of the platform log.
 *
 * <p>If the platform listener throws, one line on {@link System#err} names the exception. The record goes there too if
 * it is at least {@link Level#WARN}. What the platform listener logs itself goes only there, from
 * {@link Level#WARN} on, and is counted like any other.
 */
public final class Logs implements AutoCloseable {

    private final LogListener platform;
    private final Clock clock;
    private final int recentErrors;
    private final Level defaultLevel;
    private final int queueSize;
    private final int failureLimit;
    private final Duration removeTimeout;
    private final Duration removeAllTimeout;
    private final Duration closeTimeout;

    private final StandardErrorListener standardError = new StandardErrorListener(false);

    /** Whether the current thread is inside of the platform listener, whose own messages must not go back to it. */
    private final ThreadLocal<Boolean> insidePlatform = new ThreadLocal<>();

    private final ConcurrentMap<OwnerId, OwnerState> states = Maps.concurrentOf();

    /** Every listener whose thread may still run, also if it was removed. */
    private final ConcurrentList<ListenerWorker> workers = Lists.concurrentOf();

    private volatile Level platformLevel;

    /** Guarded by {@link #workers}, so that no listener is attached while the logs are being closed. */
    private boolean closed;

    private Logs(Builder settings) {
        platform = settings.platform;
        clock = settings.clock;
        recentErrors = settings.recentErrors;
        defaultLevel = settings.defaultLevel;
        platformLevel = settings.platformLevel;
        queueSize = settings.queueSize;
        failureLimit = settings.failureLimit;
        removeTimeout = settings.removeTimeout;
        removeAllTimeout = settings.removeAllTimeout;
        closeTimeout = settings.closeTimeout;
    }

    /** What is remembered about one mod. It holds only text and stays when the mod is removed. */
    private static final class OwnerState {

        private final LogHistory history;
        private final ConcurrentMap<String, Level> channelLevels = Maps.concurrentOf();
        private final ConcurrentSet<String> separateChannels = Sets.concurrentOf();
        private volatile @Nullable Level level;
        private volatile boolean hasLog;

        private OwnerState(int recentErrors) {
            history = new LogHistory(recentErrors);
        }
    }

    private OwnerState state(OwnerId owner) {
        return states.computeIfAbsent(owner, key -> new OwnerState(recentErrors));
    }

    /**
     * Creates the logs with default settings, see {@link Builder}.
     *
     * @param platform writes to the log of the server; it runs on the thread that logs, so it must be fast
     * @return the logs
     */
    public static Logs create(LogListener platform) {
        return builder(platform).build();
    }

    /**
     * Creates logs without a platform, for tests and tools. {@link Level#WARN} and {@link Level#ERROR} go to
     * {@link System#err}, after one line that says that there is no platform.
     *
     * @return the logs
     */
    public static Logs create() {
        return create(new StandardErrorListener(true));
    }

    /**
     * Starts creating logs with other settings.
     *
     * @param platform writes to the log of the server; it runs on the thread that logs, so it must be fast
     * @return the builder
     */
    public static Builder builder(LogListener platform) {
        return new Builder(Checks.checkParameterNotNull(platform, "platform"));
    }

    /**
     * Returns the log of a mod.
     *
     * @param owner the mod
     * @return a log without fields; all logs of a mod share level, counts and recent errors
     */
    public Log of(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        return newLog(owner, Uncertain.empty());
    }

    /**
     * Returns the log of a mod for one topic.
     *
     * @param owner   the mod
     * @param channel the topic, for example {@code trades}
     * @return a log without fields, named {@code <owner>:<channel>}; it shares counts and recent errors with the mod
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public Log of(OwnerId owner, String channel) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(channel, "channel");
        return newLog(owner, Uncertain.of(channel));
    }

    /**
     * Sets the lowest level that is logged for a mod, from the next message on. Channels without an own level follow.
     *
     * @param owner the mod
     * @param level the lowest level
     */
    public void setLevel(OwnerId owner, Level level) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotNull(level, "level");
        state(owner).level = level;
    }

    /**
     * Sets the lowest level that is logged for one channel, whatever the level of the mod is.
     *
     * @param owner   the mod
     * @param channel the channel
     * @param level   the lowest level
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public void setLevel(OwnerId owner, String channel, Level level) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(channel, "channel");
        Checks.checkParameterNotNull(level, "level");
        state(owner).channelLevels.put(channel, level);
    }

    /**
     * Removes the own level of a channel, so that it follows its mod again.
     *
     * @param owner   the mod
     * @param channel the channel
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public void clearLevel(OwnerId owner, String channel) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(channel, "channel");
        states.find(owner).ifPresent(state -> state.channelLevels.remove(channel));
    }

    /**
     * Returns the lowest level that is logged for a mod.
     *
     * @param owner the mod
     * @return the level that was set, otherwise the one of {@link Builder#defaultLevel(Level)}
     */
    public Level level(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        return level(owner, Uncertain.empty());
    }

    /**
     * Returns the lowest level that is logged for a channel.
     *
     * @param owner   the mod
     * @param channel the channel
     * @return the own level of the channel, otherwise that of the mod
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public Level level(OwnerId owner, String channel) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(channel, "channel");
        return level(owner, Uncertain.of(channel));
    }

    /**
     * Sets the lowest level that is written to the platform log, from the next message on. So the details of one mod
     * can go to a file while the log of the server stays quiet:
     *
     * <pre>{@code
     * logs.setPlatformLevel(Level.INFO);
     * logs.setLevel(shop, Level.DEBUG);
     * logs.attach(admin, LogFilter.all().withOwner(shop), file);
     * }</pre>
     *
     * <p>It applies to all mods and only to the platform log. Attached listeners, counts and recent errors do not
     * change. It compares {@link LogRecord#level()}, so {@link Level#INFO} hides {@link Level#DEBUG} although that
     * would be written as {@link Level#INFO}.
     *
     * <p>A record below this level is not written to the platform log either if no listener takes it. What the logs
     * themselves report about a listener, such as dropped records, is always written.
     *
     * @param level the lowest level; {@link Level#TRACE} writes everything that is enabled
     */
    public void setPlatformLevel(Level level) {
        platformLevel = Checks.checkParameterNotNull(level, "level");
    }

    /**
     * Returns the lowest level that is written to the platform log.
     *
     * @return the level that was set, otherwise the one of {@link Builder#platformLevel(Level)}
     */
    public Level platformLevel() {
        return platformLevel;
    }

    /**
     * Keeps a channel out of the platform log, for example because a listener writes it to a file of its own.
     *
     * <p>A record that no attached listener takes still goes to the platform log, so nothing disappears: if none is
     * attached, if no filter accepts it, or if all their queues are full. {@link #platformLevel()} still applies to it.
     * But a record that a listener took is lost if the listener ends before it gets to it; the platform log then says
     * how many there were.
     * {@link #removeAll(OwnerId)} resets this.
     *
     * @param owner    the mod
     * @param channel  the channel
     * @param separate whether to keep it out; {@code false} is the normal state
     * @throws IllegalArgumentException if {@code channel} is empty
     */
    public void setSeparate(OwnerId owner, String channel, boolean separate) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotEmpty(channel, "channel");
        if (separate) {
            state(owner).separateChannels.add(channel);
        } else {
            states.find(owner).ifPresent(state -> state.separateChannels.remove(channel));
        }
    }

    /**
     * Attaches a listener that gets the records of all mods which the filter accepts, until it is removed or its mod
     * is.
     *
     * <p>It has a thread, which does not keep the server running, and a queue of its own and gets the records in the
     * order they were logged. If the queue is full, new ones are dropped for this listener and counted. The platform
     * log says how many there were since the last such report: when at least half of the queue is free again, when as
     * many as the queue can hold were dropped, and when the listener ends. Records that still wait when the time of
     * the listener is up, or after too many failures, are dropped too and reported with a number of their own. See
     * {@link Builder#queueSize(int)}.
     *
     * <p>A record that is logged on the thread of the listener goes only to the platform log, and is counted and kept
     * like any other. Otherwise a listener that logs its own failure would never stop.
     *
     * <p>Whatever it throws, also an error, is written to the platform log at once, as the cause of a record. After
     * several failures in a row it is removed, see {@link Builder#failureLimit(int)}. Whatever ends it,
     * {@link LogListener#close()} is called afterwards, but not if this method throws, because then it was never
     * attached.
     *
     * <p>What the logs report about a listener has the level {@link Level#WARN} and the owner of the listener. It goes
     * only to the platform log and is not counted.
     *
     * @param owner    the mod the listener belongs to, not the mod it listens to
     * @param filter   which records it gets
     * @param listener the listener
     * @return the handle to remove it
     * @throws IllegalStateException if the logs are closed
     */
    public LogSubscription attach(OwnerId owner, LogFilter filter, LogListener listener) {
        Checks.checkParameterNotNull(owner, "owner");
        Checks.checkParameterNotNull(filter, "filter");
        Checks.checkParameterNotNull(listener, "listener");
        Log log = new Log(this, owner, Uncertain.empty(), Lists.immutableOf());
        synchronized (workers) {
            if (closed) {
                throw new IllegalStateException("The logs are closed");
            }
            forgetEnded();
            ListenerWorker worker = new ListenerWorker(
                    log, filter, listener, queueSize, failureLimit, removeTimeout, this::writeToPlatform, clock);
            workers.add(worker);
            return worker;
        }
    }

    /**
     * Returns the last {@link Level#WARN} and {@link Level#ERROR} records of a mod and its channels. They stay when the
     * mod is removed, so that one can see why it failed.
     *
     * @param owner the mod
     * @return the records, the oldest first; at most as many as set with
     *         {@link Builder#recentErrors(int)}
     */
    public ImmutableList<LogRecord> recentErrors(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        return states.find(owner).map(state -> state.history.recentErrors()).orElseGet(Lists::immutableOf);
    }

    /**
     * Returns how many records of each level a mod and its channels have logged. The numbers stay when the mod is
     * removed.
     *
     * @param owner the mod
     * @return the numbers at this moment; all zero for an unknown mod
     */
    public LogCounts counts(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        return states.find(owner).map(state -> state.history.counts())
                .orElseGet(() -> new LogCounts(new long[Level.values().length]));
    }

    /**
     * Returns the mods a log was created for, also those that were removed.
     *
     * @return the ids at this moment
     */
    public ImmutableSet<OwnerId> owners() {
        return states.filter((owner, state) -> state.hasLog).keys();
    }

    /**
     * Removes the listeners of a mod and makes its channels normal again. Levels, counts and recent errors stay.
     *
     * <p>The listeners may finish what is in their queues, and then {@link LogListener#close()} is called. This also
     * covers listeners of the mod that were removed before and have not ended yet; whichever
     * time limit ends first applies to them.
     *
     * <p>This call waits for all of them together at most as long as set with
     * {@link Builder#removeAllTimeout(Duration)}; then their threads are interrupted and the rest is dropped. A thread
     * that has not ended a moment later is named in the platform log: Java cannot stop it, and it holds the mod in
     * memory. This call does not wait for that moment.
     *
     * <p>If the calling thread is interrupted, this call waits nevertheless and leaves the flag set. A listener may
     * call this itself; then it does not wait for that listener, but the time limit applies to it too.
     *
     * <p>A {@link Log} the mod still has goes on working.
     *
     * @param owner the mod
     */
    public void removeAll(OwnerId owner) {
        Checks.checkParameterNotNull(owner, "owner");
        states.find(owner).ifPresent(state -> state.separateChannels.clear());
        end(workers.immutable().filter(worker -> worker.owner().equals(owner)), removeAllTimeout);
    }

    /**
     * Removes the listeners of all mods when the server stops. They may finish their queues, and then
     * {@link LogListener#close()} is called, for all of them together at most as long as set with
     * {@link Builder#closeTimeout(Duration)}. Then their threads are interrupted and the rest is dropped; the platform
     * log says for each listener how many records that were. Logging to the platform still works afterwards. Calling it
     * again does nothing, but if listeners have not ended yet, that call waits too, at most until the limit of the
     * first one.
     *
     * <p>Listeners that were removed before, threads that do not end, an interrupt, and a call by a listener are
     * treated as in {@link #removeAll(OwnerId)}. When all listeners have ended, no thread of the logs is left.
     */
    @Override
    public void close() {
        synchronized (workers) {
            closed = true;
        }
        end(workers.immutable(), closeTimeout);
    }

    /**
     * Returns the number of mods with a log and of active listeners.
     *
     * @return the text, for example {@code Logs[12 owners, 2 listeners]}
     */
    @Override
    public String toString() {
        return "Logs[" + owners().size() + " owners, " + workers.count(ListenerWorker::isActive) + " listeners]";
    }

    /**
     * Turns a message into a record and hands it to all listeners. Called by {@link Log} after it has checked the
     * level.
     *
     * <p>Whatever fails here ends as one line on {@link System#err}, never in the code that logs. Only a
     * {@link VirtualMachineError} does, as described at {@link Log}.
     *
     * @param log     the log that was called
     * @param level   the level
     * @param message the finished message
     */
    void write(Log log, Level level, MessageFormatter.Message message) {
        ForeignCode.run(() -> {
            LogRecord record = new LogRecord(log, level, message, Thread.currentThread().getName(), clock.instant());
            OwnerState state = state(log.owner());
            state.history.add(record);
            distribute(record, log.channel().map(state.separateChannels::contains).orElse(false));
        }).inspectError(error -> writeFailure("A log message was lost", error));
    }

    /**
     * Returns the lowest level that is logged for a log.
     *
     * @param log the log
     * @return the level of its channel or its mod
     */
    Level levelOf(Log log) {
        return level(log.owner(), log.channel());
    }

    private Level level(OwnerId owner, Uncertain<String> channel) {
        OwnerState state = states.find(owner).orNull();
        if (state == null) {
            return defaultLevel;
        }
        return channel.flatMap(state.channelLevels::find)
                .or(() -> Uncertain.of(state.level))
                .orElse(defaultLevel);
    }

    private Log newLog(OwnerId owner, Uncertain<String> channel) {
        state(owner).hasLog = true;
        return new Log(this, owner, channel, Lists.immutableOf());
    }

    private void distribute(LogRecord record, boolean separate) {
        if (insidePlatform.get() != null || ListenerWorker.isWorkerThread()) {
            writeIfShown(record);
        } else if (separate) {
            if (!offer(record)) {
                writeIfShown(record);
            }
        } else {
            writeIfShown(record);
            offer(record);
        }
    }

    /** Hands a record to every attached listener and returns whether one of them took it. */
    private boolean offer(LogRecord record) {
        boolean taken = false;
        for (ListenerWorker worker : workers) {
            taken |= worker.offer(record);
        }
        return taken;
    }

    private void writeIfShown(LogRecord record) {
        if (record.level().isAtLeast(platformLevel)) {
            writeToPlatform(record);
        }
    }

    private void writeToPlatform(LogRecord record) {
        if (insidePlatform.get() != null) {
            standardError.accept(record);
            return;
        }
        insidePlatform.set(true);
        try {
            Result<Unit> result = ForeignCode.run(() -> platform.accept(record));
            if (result.failed()) {
                result.inspectError(error -> writeFailure("The platform log has failed", error));
                standardError.accept(record);
            }
        } finally {
            insidePlatform.remove();
        }
    }

    private static void writeFailure(String what, Error error) {
        System.err.println(what + ": " + LineBreaks.escape(error.message()));
    }

    private void end(ImmutableList<ListenerWorker> ending, Duration timeout) {
        long deadline = ListenerWorker.deadlineIn(timeout);
        // All of them first, so that they use the same time.
        ending.forEach(worker -> worker.end(deadline, true));
        ending.forEach(worker -> worker.awaitEnd(deadline));
        forgetEnded();
    }

    private void forgetEnded() {
        workers.removeIf(ListenerWorker::hasEnded);
    }

    /**
     * Creates {@link Logs} with other settings than the default. Every setting has a default, so only what should
     * differ has to be set. For one thread.
     */
    public static final class Builder {

        private final LogListener platform;
        private Clock clock = Clock.systemUTC();
        private int recentErrors = 50;
        private Level defaultLevel = Level.INFO;
        private Level platformLevel = Level.TRACE;
        private int queueSize = 1024;
        private int failureLimit = 3;
        private Duration removeTimeout = Duration.ofSeconds(1);
        private Duration removeAllTimeout = Duration.ofSeconds(1);
        private Duration closeTimeout = Duration.ofSeconds(5);

        private Builder(LogListener platform) {
            this.platform = platform;
        }

        /**
         * Sets where the time of the records comes from, for tests.
         *
         * @param clock the clock; the default is the clock of the system
         * @return this builder
         */
        public Builder clock(Clock clock) {
            this.clock = Checks.checkParameterNotNull(clock, "clock");
            return this;
        }

        /**
         * Sets how many recent errors are kept for each mod.
         *
         * @param count the number; the default is 50, and 0 keeps none
         * @return this builder
         * @throws IllegalArgumentException if {@code count} is negative
         */
        public Builder recentErrors(int count) {
            this.recentErrors = Checks.checkParameterNotNegative(count, "count");
            return this;
        }

        /**
         * Sets the level of every mod that has no own one, see {@link Logs#setLevel(OwnerId, Level)}.
         *
         * @param level the lowest level that is logged; the default is {@link Level#INFO}
         * @return this builder
         */
        public Builder defaultLevel(Level level) {
            this.defaultLevel = Checks.checkParameterNotNull(level, "level");
            return this;
        }

        /**
         * Sets the lowest level that is written to the platform log at the start. It can be changed later with
         * {@link Logs#setPlatformLevel(Level)}.
         *
         * @param level the lowest level; the default is {@link Level#TRACE}, which writes everything that is enabled
         * @return this builder
         */
        public Builder platformLevel(Level level) {
            this.platformLevel = Checks.checkParameterNotNull(level, "level");
            return this;
        }

        /**
         * Sets how many records can wait for one attached listener. If its queue is full, new records are dropped for
         * it.
         *
         * <p>The same number applies to every listener. A large one costs memory only while records are waiting.
         *
         * @param count the number for each listener; the default is 1024
         * @return this builder
         * @throws IllegalArgumentException if {@code count} is not positive
         */
        public Builder queueSize(int count) {
            this.queueSize = Checks.checkParameterPositive(count, "count");
            return this;
        }

        /**
         * Sets after how many failures in a row an attached listener is removed.
         *
         * @param count the number; the default is 3, and 0 never removes a listener
         * @return this builder
         * @throws IllegalArgumentException if {@code count} is negative
         */
        public Builder failureLimit(int count) {
            this.failureLimit = Checks.checkParameterNotNegative(count, "count");
            return this;
        }

        /**
         * Sets how long a listener may go on after {@link LogSubscription#remove()}. The caller does not wait for it.
         *
         * @param timeout the longest time; the default is 1 second, and zero drops waiting records at once
         * @return this builder
         * @throws IllegalArgumentException if {@code timeout} is negative
         */
        public Builder removeTimeout(Duration timeout) {
            this.removeTimeout = Checks.checkParameterNotNegative(timeout, "timeout");
            return this;
        }

        /**
         * Sets how long {@link Logs#removeAll(OwnerId)} waits for the listeners of a mod. The server stands still
         * meanwhile if it is called on the server thread.
         *
         * @param timeout the longest time for all listeners of the mod together; the default is 1 second, and zero
         *                does not wait
         * @return this builder
         * @throws IllegalArgumentException if {@code timeout} is negative
         */
        public Builder removeAllTimeout(Duration timeout) {
            this.removeAllTimeout = Checks.checkParameterNotNegative(timeout, "timeout");
            return this;
        }

        /**
         * Sets how long {@link Logs#close()} waits for the listeners when the server stops.
         *
         * @param timeout the longest time for all listeners together; the default is 5 seconds, and zero does not wait
         * @return this builder
         * @throws IllegalArgumentException if {@code timeout} is negative
         */
        public Builder closeTimeout(Duration timeout) {
            this.closeTimeout = Checks.checkParameterNotNegative(timeout, "timeout");
            return this;
        }

        /**
         * Creates the logs.
         *
         * @return the logs
         */
        public Logs build() {
            return new Logs(this);
        }
    }
}
