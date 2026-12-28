/**
 * Versions of anything: mods, the library, the game, and the format of files.
 *
 * <p>{@link dev.nyven.nyktos.core.version.Version} is one version,
 * {@link dev.nyven.nyktos.core.version.VersionRange} says which versions are accepted. Both read text from outside
 * and return a {@link dev.nyven.nyktos.core.result.Result}, because such text may be wrong. All types here never
 * change and are safe for many threads.
 *
 * <p>A parameter that is {@code null} leads to a {@link NullPointerException}, unless it is marked as nullable.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.version;

import org.jetbrains.annotations.NotNullByDefault;
