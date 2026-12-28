/**
 * Names Java types at run time, also generic ones such as {@code List<String>}:
 * {@link dev.nyven.nyktos.core.type.TypeToken}.
 *
 * <p>Every method rejects a {@code null} argument with a {@link NullPointerException}, except for the name in
 * {@link dev.nyven.nyktos.core.type.TypeChecks}. Nothing here caches types.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.type;

import org.jetbrains.annotations.NotNullByDefault;
