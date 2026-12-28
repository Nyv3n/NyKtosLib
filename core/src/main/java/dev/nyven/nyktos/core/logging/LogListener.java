package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.owner.OwnerId;

/**
 * Gets log records, for example to write them to a file or to send them to a chat.
 *
 * <p>An attached listener is called on a thread of its own, one record at a time, and may take its time. It should stop
 * when that thread is interrupted, because its mod is then being removed. That happens only inside of the methods of
 * this interface, not while the logs write a report about the listener. The one listener of the platform is called on
 * every thread that logs, also by several at once, and must be fast.
 *
 * <p><b>Careful with own threads:</b> what a listener logs on its own thread goes only to the platform log. But the
 * logs do not know a thread that the listener has started itself, for example a timer or that of an HTTP client. What
 * is logged there comes back to the listener if its filter accepts it. If that is the failure to send a record, it
 * never ends. So log there with a level or a channel that the filter does not accept.
 *
 * @see Logs#attach(OwnerId, LogFilter, LogListener)
 */
@FunctionalInterface
public interface LogListener {

    /**
     * Handles one record.
     *
     * @param record the record; it holds only text and can be kept
     * @throws Exception if it fails; see {@link Logs#attach(OwnerId, LogFilter, LogListener)} for what happens then
     */
    void accept(LogRecord record) throws Exception;

    /**
     * Ends the listener, for example to close a file or to send the last batch. Does nothing by default.
     *
     * <p>Called exactly once for each {@link Logs#attach(OwnerId, LogFilter, LogListener)}, on the thread of the
     * listener and after its last record, so it needs no lock. It does not matter why the listener ends:
     * {@link LogSubscription#remove()}, {@link Logs#removeAll(OwnerId)}, {@link Logs#close()}, or too many failures in
     * a row. In the last case the records that still wait are dropped first. An interrupt flag that
     * {@link #accept(LogRecord)} has left on the thread is cleared after every record.
     *
     * <p>The time limit of the removal covers the waiting records and this call together; after too many failures it is
     * that of {@link Logs.Builder#removeTimeout(java.time.Duration)}. When the time is up:
     *
     * <ul>
     *   <li>If this method has not started, the records that still wait are dropped, and a running
     *       {@link #accept(LogRecord)} is interrupted. This method is then called without the interrupt, so a file can
     *       still be closed, but nobody waits for it any more, and it is not interrupted later either.
     *   <li>If this method is running, it is interrupted.
     * </ul>
     *
     * <p>There are only two cases without this call: {@link #accept(LogRecord)} never returns, or the process ends
     * before.
     *
     * <p>This is never called for the listener of the platform, because logging to it works until the process ends. Who
     * created it closes what it uses.
     *
     * @throws Exception if it fails; it is written to the platform log, and this method is not called again
     */
    default void close() throws Exception {
    }
}
