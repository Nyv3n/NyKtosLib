/**
 * Keeps what mods add to an extension point and removes it when the mod goes:
 * {@link dev.nyven.nyktos.core.registry.Registries}.
 *
 * <p>All types are safe for many threads. Every method rejects a {@code null} argument with a
 * {@link NullPointerException}.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.registry;

import org.jetbrains.annotations.NotNullByDefault;
