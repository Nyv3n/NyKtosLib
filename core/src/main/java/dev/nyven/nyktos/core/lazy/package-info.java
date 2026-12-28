/**
 * Values that are computed when they are needed for the first time, and then kept.
 *
 * <ul>
 *   <li>{@link dev.nyven.nyktos.core.lazy.Lazy}: computed once, never changes afterwards.
 *   <li>{@link dev.nyven.nyktos.core.lazy.ResettableLazy}: can be told to compute its value again.
 * </ul>
 *
 * <p>Both are safe for many threads. Neither is a subtype of the other, so whoever gets a {@code Lazy} can rely on
 * a value that stays the same. Both are a {@link dev.nyven.nyktos.core.functional.supplier.Supplier}.
 *
 * <p>Every method except {@code equals} rejects a {@code null} argument with a {@link NullPointerException}.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.lazy;

import org.jetbrains.annotations.NotNullByDefault;
