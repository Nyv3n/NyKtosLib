package dev.nyven.nyktos.core.logging;

import dev.nyven.nyktos.core.owner.OwnerId;

/**
 * The handle of an attached listener.
 *
 * @see Logs#attach(OwnerId, LogFilter, LogListener)
 */
public sealed interface LogSubscription permits ListenerWorker {

    /**
     * Removes the listener without waiting. It gets no new records but may still handle those in its queue, and then
     * {@link LogListener#close()} is called. Both together may take as long as set with
     * {@link Logs.Builder#removeTimeout(java.time.Duration)}; then its thread is interrupted. If that does not end the
     * thread, only {@link Logs#removeAll(OwnerId)} and {@link Logs#close()} name it in the platform log. The listener
     * may call this itself. Calling it again does nothing.
     */
    void remove();

    /**
     * Tells whether the listener still gets records.
     *
     * @return {@code false} once it was removed: by this handle, with its mod, with the logs, or after too many
     *         failures in a row
     */
    boolean isActive();

    /**
     * Returns how many records the listener has missed because its queue was full.
     *
     * @return the number since it was attached
     */
    long dropped();
}
