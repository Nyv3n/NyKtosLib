/**
 * Functional interfaces with zero to five arguments, for lambdas that may throw checked exceptions.
 *
 * <p>This package has the functions with one to five arguments and a result. The other kinds are in
 * {@link dev.nyven.nyktos.core.functional.consumer}, {@link dev.nyven.nyktos.core.functional.predicate},
 * {@link dev.nyven.nyktos.core.functional.runnable} and {@link dev.nyven.nyktos.core.functional.supplier}. The
 * following is true for all of them.
 *
 * <p>Every interface exists twice. The one with the prefix {@code Throwing} has the exception as its last type
 * parameter. The one without the prefix throws no checked exception and extends the throwing one, so it can be
 * passed wherever the throwing one is expected. If the JDK has the same interface, ours extends that one too.
 *
 * <p>Which one a method takes:
 *
 * <ul>
 *   <li>A function that is called before the method returns: the throwing one. The exception reaches the
 *       caller with its own type, and a lambda that throws no checked exception needs no {@code try}.
 *   <li>A function that is stored and called later: the one that throws no checked exception, because
 *       nobody is left to catch it.
 * </ul>
 *
 * <pre>{@code
 * <X extends Exception> void eachLine(Path file, ThrowingConsumer<? super String, X> action) throws X, IOException
 *
 * eachLine(file, line -> writer.write(line)); // the caller handles the IOException of the lambda
 * eachLine(file, line -> count.add(line));    // nothing to handle for the lambda
 * }</pre>
 *
 * <p>Arguments and results are never {@code null}. Implementations need not check their arguments; the
 * methods that combine functions reject a {@code null} function with a {@link NullPointerException}.
 */
@NotNullByDefault
package dev.nyven.nyktos.core.functional.function;

import org.jetbrains.annotations.NotNullByDefault;
