/**
 * Lists, sets and maps that never hold {@code null}. Use them instead of the ones in {@code java.util}.
 *
 * <p>{@link dev.nyven.nyktos.core.collections.Lists}, {@link dev.nyven.nyktos.core.collections.Sets} and
 * {@link dev.nyven.nyktos.core.collections.Maps} create them. The type says what is possible:
 *
 * <ul>
 *   <li>{@code List}, {@code Set}, {@code Map}: reading. They do not say whether somebody else can change the
 *       content.
 *   <li>{@code MutableList} and so on: reading and writing, by one thread at a time.
 *   <li>{@code ConcurrentList} and so on: reading and writing by many threads.
 *   <li>{@code ImmutableList} and so on: never changes, safe for many threads.
 * </ul>
 *
 * <p>Rules for all of them:
 *
 * <ul>
 *   <li>A {@code null} argument, a {@code null} element in it, or a function that returns {@code null}, is
 *       rejected with a {@link NullPointerException}. Only {@code equals} accepts {@code null}. A method that knows
 *       its answer before it has read all elements, such as {@code containsAll}, may miss a {@code null} in the
 *       rest.
 *   <li>An {@link Iterable} argument is read once at most.
 *   <li>Methods that make a new collection ({@code filter}, {@code map}, {@code sorted}, ...) run at once, and
 *       their functions may throw checked exceptions. If one throws, there is no new collection. The new one is
 *       immutable if the source is an immutable type, otherwise it is mutable and not concurrent. An immutable
 *       one may be an object that exists already, for example the source itself if nothing is different. For lazy
 *       work, use {@code stream()}.
 *   <li>A method that writes returns its answer, for example whether something was removed. If there is no
 *       answer, it returns the collection itself, so that calls can be chained.
 *   <li>A write with many elements happens completely or not at all. The exceptions are concurrent sets and
 *       maps, which work element by element.
 *   <li>Two lists are equal if they hold equal elements in the same order, whatever their kind. The same is
 *       true for sets and maps, without the order. They are never equal to a collection of {@code java.util},
 *       because that would not be equal to them; compare with {@code java()} for that.
 *   <li>Sets and maps have no defined order.
 *   <li>A mutable collection must not be changed while it is iterated, except through the iterator.
 *   <li>A function that was passed to a method of a mutable collection must not change this collection.
 *       {@code removeIf} and {@code replaceAll} notice it and throw a
 *       {@link java.util.ConcurrentModificationException}. Every write counts that stores or removes something, also
 *       if it is undone later or stores an equal value.
 *   <li>The concurrent types have their own rules for these two points, see there.
 * </ul>
 *
 * <p>All types are sealed. Another package cannot implement them.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.collections;

import org.jetbrains.annotations.NotNullByDefault;
