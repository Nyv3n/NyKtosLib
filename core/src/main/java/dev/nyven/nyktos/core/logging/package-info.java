/**
 * Logs per mod, with levels that can change while the server runs, recent errors, and listeners:
 * {@link dev.nyven.nyktos.core.logging.Logs}.
 *
 * <p>All types are safe for many threads, except {@link dev.nyven.nyktos.core.logging.Logs.Builder}. Every method
 * rejects a {@code null} argument with a {@link NullPointerException}; only the arguments of a message may be
 * {@code null}.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.logging;

import org.jetbrains.annotations.NotNullByDefault;
