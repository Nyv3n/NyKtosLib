/**
 * Return values for work that can fail or find nothing: {@link dev.nyven.nyktos.core.result.Result} and
 * {@link dev.nyven.nyktos.core.result.Uncertain}.
 *
 * <ul>
 *   <li>A failure that can happen in normal use is a {@code Result}, for example a config that cannot be read.
 *   <li>A value that may simply not be there is an {@code Uncertain}, for example a player who is offline.
 *   <li>Wrong use by the programmer is an exception, for example an index outside of a list.
 * </ul>
 *
 * <p>Nothing here holds {@code null}. Every method except {@code equals} rejects a {@code null} argument, and a
 * function that returns {@code null}, with a {@link NullPointerException}, unless it says otherwise. A function passed
 * to a method is called at most once and before the method returns; an exception it throws reaches the caller
 * unchanged.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.result;

import org.jetbrains.annotations.NotNullByDefault;
