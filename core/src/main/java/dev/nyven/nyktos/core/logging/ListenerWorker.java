package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.functional.runnable.ThrowingRunnable;
import dev.nyven.nyktos.core.owner.OwnerId;
import dev.nyven.nyktos.core.result.Error;
import dev.nyven.nyktos.core.result.ForeignCode;
import dev.nyven.nyktos.core.result.Result;
import dev.nyven.nyktos.core.result.Unit;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.jetbrains.annotations.Nullable;

/**
 * The queue and the thread of one attached listener.
 *
 * <p>While it is ending, a second thread watches the time limit. That thread ends together with the first one, or
 * shortly after the limit.
 */
final class ListenerWorker implements LogSubscription {

    /** The longest time that is used, so that adding it to {@link System#nanoTime()} cannot overflow. */
    private static final Duration LONGEST = Duration.ofDays(36_500);

    /** How long a thread may take to end after an interrupt before the platform log names it. */
    private static final Duration MOMENT = Duration.ofMillis(500);

    private static final AtomicLong THREADS = new AtomicLong();

    private final Log log;
    private final LogFilter filter;
    private final String listenerName;
    private final int queueSize;
    private final int failureLimit;
    private final Duration removeTimeout;
    private final LogListener reports;
    private final Clock clock;
    private final WorkerThread thread;

    /** Everything below is guarded by this object, except where it says something else. */
    private final Object lock = new Object();

    private final ArrayDeque<LogRecord> queue = new ArrayDeque<>();

    /** Only used by the thread, which clears it at the end: whoever keeps the thread must not keep the mod. */
    private @Nullable LogListener listener;

    private boolean ending;
    private long deadline;
    private boolean expired;
    private boolean ended;

    /** Whether the thread is inside of the listener, the only place where it may be interrupted. */
    private boolean insideListener;

    private boolean watched;
    private boolean nameIfStuck;
    private boolean named;

    private long dropped;
    private long reportedDropped;
    private long lostWaiting;

    /** The thread of a listener. */
    private static final class WorkerThread extends Thread {

        private WorkerThread(Runnable code, String name) {
            super(null, code, name, 0, false);
        }
    }

    /**
     * Creates the queue and starts the thread. The thread does not keep the server running.
     *
     * @param log           the log of the mod the listener belongs to, for the records about the listener
     * @param filter        which records it gets
     * @param listener      the listener
     * @param queueSize     how many records can wait
     * @param failureLimit  after how many failures in a row it is removed; 0 for never
     * @param removeTimeout how long it may go on after {@link #remove()}
     * @param reports       gets the records about failures and dropped records; this is the platform listener
     * @param clock         gives the time of those records
     */
    ListenerWorker(
            Log log,
            LogFilter filter,
            LogListener listener,
            int queueSize,
            int failureLimit,
            Duration removeTimeout,
            LogListener reports,
            Clock clock) {
        this.log = log;
        this.filter = filter;
        this.listener = listener;
        this.listenerName = listener.getClass().getName();
        this.queueSize = queueSize;
        this.failureLimit = failureLimit;
        this.removeTimeout = removeTimeout;
        this.reports = reports;
        this.clock = clock;
        this.thread = new WorkerThread(this::run, "log-listener-" + log.owner() + "-" + THREADS.incrementAndGet());
        thread.setDaemon(true);
        // Not that of the code that attaches the listener, which can be another mod.
        thread.setContextClassLoader(listener.getClass().getClassLoader());
        thread.start();
    }

    /**
     * Turns a time limit into a point in time.
     *
     * @param timeout the time from now on
     * @return when it is over, as a value of {@link System#nanoTime()}
     */
    static long deadlineIn(Duration timeout) {
        return System.nanoTime() + (timeout.compareTo(LONGEST) > 0 ? LONGEST : timeout).toNanos();
    }

    /**
     * Returns the mod the listener belongs to.
     *
     * @return the id of the mod
     */
    OwnerId owner() {
        return log.owner();
    }

    /**
     * Puts a record into the queue if the filter accepts it. Never waits.
     *
     * @param record the record
     * @return whether the listener will get it; {@code false} if it was filtered out or dropped
     */
    boolean offer(LogRecord record) {
        if (!filter.accepts(record)) {
            return false;
        }
        synchronized (lock) {
            if (ending) {
                return false;
            }
            if (queue.size() >= queueSize) {
                dropped++;
                return false;
            }
            queue.addLast(record);
            lock.notifyAll();
            return true;
        }
    }

    /**
     * Checks whether the current thread belongs to a listener, whose own messages go only to the platform log.
     *
     * @return whether this is the thread of any worker
     */
    static boolean isWorkerThread() {
        return Thread.currentThread() instanceof WorkerThread;
    }

    /**
     * Begins the removal without waiting. If it has begun before, the time limit that is over first applies.
     *
     * @param deadline    when the listener is interrupted, as a value of {@link System#nanoTime()}
     * @param nameIfStuck whether the platform log names the thread if it goes on nevertheless
     */
    void end(long deadline, boolean nameIfStuck) {
        synchronized (lock) {
            if (ended) {
                return;
            }
            if (!ending || deadline - this.deadline < 0) {
                this.deadline = deadline;
            }
            ending = true;
            this.nameIfStuck |= nameIfStuck;
            if (isOver(this.deadline)) {
                expire();
            }
            lock.notifyAll();
            if (!watched && (!expired || this.nameIfStuck && !named)) {
                watch();
            }
        }
    }

    /**
     * Waits until the queue is empty, {@link LogListener#close()} is done and the thread has ended. Called after
     * {@link #end(long, boolean)}, which also sees to the interrupt. Stops waiting when the time is up, also when an
     * earlier limit of the listener is. An interrupt of the calling thread changes nothing, and its flag stays set.
     * Does not wait if it is called on the thread of the listener itself.
     *
     * @param deadline when to stop waiting, as a value of {@link System#nanoTime()}, so that several workers can share
     *                 the time
     * @return whether the thread has ended
     */
    boolean awaitEnd(long deadline) {
        if (Thread.currentThread() == thread) {
            return false;
        }
        boolean interrupted = false;
        synchronized (lock) {
            while (!ended && !isOver(deadline) && !isOver(this.deadline)) {
                interrupted |= waitUntil(deadline - this.deadline < 0 ? deadline : this.deadline);
            }
            if (!ended && isOver(this.deadline)) {
                // The other thread may be late, and nobody expects another record after this call.
                expire();
            }
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
            return ended;
        }
    }

    /**
     * Checks whether the listener is done.
     *
     * @return whether its thread has nothing left to do
     */
    boolean hasEnded() {
        synchronized (lock) {
            return ended;
        }
    }

    @Override
    public void remove() {
        end(deadlineIn(removeTimeout), false);
    }

    @Override
    public boolean isActive() {
        synchronized (lock) {
            return !ending;
        }
    }

    @Override
    public long dropped() {
        synchronized (lock) {
            return dropped;
        }
    }

    private static boolean isOver(long deadline) {
        return deadline - System.nanoTime() <= 0;
    }

    /** Waits for a change, at most until the deadline. Returns whether it was interrupted. Needs the lock. */
    private boolean waitUntil(long deadline) {
        try {
            TimeUnit.NANOSECONDS.timedWait(lock, deadline - System.nanoTime());
            return false;
        } catch (InterruptedException e) {
            return true;
        }
    }

    // The thread of the listener.

    private void run() {
        LogListener listener = this.listener;
        if (listener == null) {
            return;
        }
        try {
            int failures = 0;
            while (true) {
                LogRecord record = next();
                if (record == null) {
                    break;
                }
                boolean failed = call(() -> listener.accept(record));
                failures = failed ? failures + 1 : 0;
                if (failureLimit > 0 && failures >= failureLimit) {
                    report("The log listener {} is removed after {} failures in a row", listenerName, failures);
                    dropWaiting();
                    remove();
                }
                reportDropped(false);
            }
            reportDropped(true);
            synchronized (lock) {
                insideListener = true;
            }
            call(listener::close);
        } finally {
            this.listener = null;
            thread.setContextClassLoader(null);
            synchronized (lock) {
                ended = true;
                lock.notifyAll();
            }
        }
    }

    /** Waits for the next record. Returns {@code null} when there is none any more, and {@code close()} is next. */
    private @Nullable LogRecord next() {
        synchronized (lock) {
            while (queue.isEmpty() && !ending) {
                try {
                    lock.wait();
                } catch (InterruptedException e) {
                    // Not from here: this class interrupts the thread only while it is inside of the listener.
                }
            }
            LogRecord record = queue.pollFirst();
            insideListener = record != null;
            return record;
        }
    }

    /** Calls the listener and reports whatever it throws. Returns whether it failed. */
    private boolean call(ThrowingRunnable<Exception> code) {
        Result<Unit> result;
        try {
            result = ForeignCode.run(code);
        } catch (VirtualMachineError fatal) {
            // There is no caller who could do something about it, and the listener must still be closed.
            result = Result.failure(Error.of(fatal));
        }
        synchronized (lock) {
            insideListener = false;
            // Whoever set the flag meant the listener, not what comes now.
            Thread.interrupted();
        }
        result.inspectError(error ->
                report("The log listener {} has failed", listenerName, error.errors().get(0).cause().orNull()));
        return result.failed();
    }

    private void dropWaiting() {
        synchronized (lock) {
            lostWaiting += queue.size();
            queue.clear();
        }
    }

    /**
     * Says how many records were dropped. While the listener goes on, it waits until at least half of the queue is
     * free or as many records as the queue can hold were dropped. Otherwise a listener that is always too slow would
     * cause a report for each of its records.
     */
    private void reportDropped(boolean atTheEnd) {
        long full;
        long waiting;
        synchronized (lock) {
            full = dropped - reportedDropped;
            if (!atTheEnd && full < queueSize && queue.size() > queueSize / 2) {
                return;
            }
            reportedDropped = dropped;
            waiting = lostWaiting;
            lostWaiting = 0;
        }
        if (full > 0) {
            report("The log listener {} has missed {} records because its queue was full", listenerName, full);
        }
        if (waiting > 0) {
            report("The log listener {} has ended before it got {} waiting records", listenerName, waiting);
        }
    }

    private void report(String template, @Nullable Object... args) {
        try {
            ForeignCode.run(() -> reports.accept(new LogRecord(log, Level.WARN, MessageFormatter.format(template, args),
                    Thread.currentThread().getName(), clock.instant())));
        } catch (VirtualMachineError e) {
            // Without memory there is no way to report anything, and this thread has to go on.
        }
    }

    // The time limit.

    /** Drops what waits and interrupts the listener, once. Needs the lock. */
    private void expire() {
        if (expired) {
            return;
        }
        expired = true;
        dropWaiting();
        if (insideListener) {
            thread.interrupt();
        }
    }

    /** Starts the thread that watches the time limit. Needs the lock. */
    private void watch() {
        Thread watcher = new Thread(null, this::watchLimit, thread.getName() + "-limit", 0, false);
        watcher.setDaemon(true);
        watcher.setContextClassLoader(ListenerWorker.class.getClassLoader());
        try {
            watcher.start();
            watched = true;
        } catch (OutOfMemoryError e) {
            // No thread left to watch the time, so it is over now.
            expire();
        }
    }

    private void watchLimit() {
        synchronized (lock) {
            while (!ended && !isOver(deadline)) {
                waitUntil(deadline);
            }
            if (!ended) {
                expire();
            }
            long lastMoment = deadlineIn(MOMENT);
            while (!ended && !isOver(lastMoment)) {
                waitUntil(lastMoment);
            }
            watched = false;
            if (ended || !nameIfStuck || named) {
                return;
            }
            named = true;
        }
        report("The thread {} of the log listener {} ignores that it was interrupted. It keeps the classes of its "
                + "mod in memory", thread.getName(), listenerName);
    }
}
