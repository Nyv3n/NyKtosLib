/**
 * Reads and writes fields and calls methods and constructors that Java code cannot reach, for example private ones of
 * Minecraft: {@link dev.nyven.nyktos.core.reflect.Members}.
 *
 * <p>All types are safe for many threads. Every method rejects a {@code null} argument with a
 * {@link NullPointerException}, except where a parameter is marked with {@code @Nullable}.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.reflect;

import org.jetbrains.annotations.NotNullByDefault;
