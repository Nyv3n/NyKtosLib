package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import dev.nyven.nyktos.core.collections.ImmutableList;
import dev.nyven.nyktos.core.collections.Lists;
import dev.nyven.nyktos.core.owner.OwnerId;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;

/**
 * What went wrong: a code for programs, a message for humans, and where it happened.
 *
 * <p>An error is made where the problem is found and gets its context on the way up. Every caller adds the part
 * of the path it knows:
 *
 * <pre>{@code
 * Error.of(ShopError.UNKNOWN_ITEM, "no item 'dimond'").atPath("item").atPath(2).atPath("rewards")
 * // UNKNOWN_ITEM at rewards[2].item: no item 'dimond'
 * }</pre>
 *
 * <p>It is one of two kinds: a {@link Single}, or a {@link Combined} of several. Code that only reads errors
 * uses {@link #errors()} and needs no distinction. The kinds are classes and not records, so unpack them as
 * {@code case Error.Single single}; a field added later then breaks nothing.
 *
 * <p>An error cannot be changed. <b>Do not store it:</b> its code and its cause hold classes of the mod, which
 * could then not be unloaded. Keep its text instead.
 *
 * <p>In files that import it, this type hides {@link java.lang.Error}.
 */
public sealed interface Error {

    /**
     * Creates an error.
     *
     * @param code    the code that programs can check
     * @param message what went wrong, for humans
     * @return the error
     */
    static Single of(ErrorCode code, String message) {
        return new Single(code, message, null, null, null);
    }

    /**
     * Creates an error that was caused by an exception.
     *
     * @param code    the code that programs can check
     * @param message what went wrong, for humans
     * @param cause   the exception
     * @return the error
     */
    static Single of(ErrorCode code, String message, Throwable cause) {
        return new Single(code, message, null, null, Checks.checkParameterNotNull(cause, "cause"));
    }

    /**
     * Creates an error with the code {@link StandardErrorCode#GENERIC}, if nobody has to tell it from others.
     *
     * @param message what went wrong, for humans
     * @return the error
     */
    static Single of(String message) {
        return of(StandardErrorCode.GENERIC, message);
    }

    /**
     * Turns an exception into an error with the code {@link StandardErrorCode#EXCEPTION}.
     *
     * @param cause the exception
     * @return the error; its message is {@code cause.toString()}, or the name of its class if that method returns
     *         {@code null} or throws something; only what {@link ForeignCode} lets through reaches the caller
     */
    static Single of(Throwable cause) {
        Checks.checkParameterNotNull(cause, "cause");
        return of(StandardErrorCode.EXCEPTION, textOf(cause), cause);
    }

    /**
     * Combines two or more errors into one. A combined error among them is taken apart, so the result is flat.
     *
     * @param first  the first error
     * @param second the second error
     * @param more   further errors
     * @return the combined error, in the given order
     */
    static Combined combine(Error first, Error second, Error... more) {
        Checks.checkParameterNotNull(first, "first");
        Checks.checkParameterNotNull(second, "second");
        Checks.checkParameterElementsNotNull(more, "more");
        return Combined.of(Lists.of(first, second).addAll(Lists.immutableOf(more)));
    }

    /**
     * Combines collected errors into one. A combined error among them is taken apart, so the result is flat.
     *
     * @param errors at least one error
     * @return the combined error in the given order; if there is only one error, that same object
     * @throws IllegalArgumentException if there is no error
     */
    static Error combine(Iterable<? extends Error> errors) {
        ImmutableList<Error> collected = Checks.checkParameterNotEmpty(Lists.<Error>immutableFrom(errors), "errors");
        return collected.size() == 1 ? collected.get(0) : Combined.of(collected);
    }

    private static String textOf(Throwable cause) {
        try {
            String text = cause.toString();
            if (text != null) {
                return text;
            }
        } catch (Throwable broken) {
            ForeignCode.letFatalThrough(broken);
        }
        return cause.getClass().getName();
    }

    /**
     * Returns the code that programs can check.
     *
     * @return the code; {@link StandardErrorCode#COMBINED} for a combined error
     * @see #has(ErrorCode)
     */
    ErrorCode code();

    /**
     * Returns what went wrong, for humans, without the path and the owner.
     *
     * @return the message; {@code <n> errors} for a combined error
     */
    String message();

    /**
     * Lists the single errors, so that both kinds can be handled in the same way.
     *
     * @return the parts of a combined error, or a list with only this error
     */
    ImmutableList<Single> errors();

    /**
     * Checks whether one of the single errors has a code. {@link StandardErrorCode#COMBINED} is never found, because
     * only the combined error itself has it.
     *
     * @param code the code to look for
     * @return whether one of {@link #errors()} has it
     */
    default boolean has(ErrorCode code) {
        Checks.checkParameterNotNull(code, "code");
        return errors().any(error -> error.code().equals(code));
    }

    /**
     * Puts a key in front of the path, for example the name of the config section that is being read.
     *
     * @param key the key
     * @return a copy with the longer path; for a combined error, every part gets it
     * @throws IllegalArgumentException if {@code key} is empty
     */
    Error atPath(String key);

    /**
     * Puts a position in front of the path, for example the entry of a list that is being read.
     *
     * @param index the position, starting at 0
     * @return a copy with the longer path; for a combined error, every part gets it
     * @throws IllegalArgumentException if {@code index} is negative
     */
    Error atPath(int index);

    /**
     * Says which mod the error comes from. An owner that is already set stays, so an error keeps its origin when
     * it passes through other mods.
     *
     * @param owner the id of the mod
     * @return an error with an owner; for a combined error, every part has one
     */
    Error attributeTo(OwnerId owner);

    /**
     * One problem.
     *
     * <p>Two of them are equal if everything in them is equal. The cause counts only if it is the same object.
     */
    final class Single implements Error {

        private final ErrorCode code;
        private final String message;
        private final @Nullable ErrorPath path;
        private final @Nullable OwnerId owner;
        private final @Nullable Throwable cause;

        private Single(ErrorCode code, String message, @Nullable ErrorPath path, @Nullable OwnerId owner,
                @Nullable Throwable cause) {
            this.code = Checks.checkParameterNotNull(code, "code");
            this.message = Checks.checkParameterNotNull(message, "message");
            this.path = path;
            this.owner = owner;
            this.cause = cause;
        }

        private Single at(ErrorPath newPath) {
            return new Single(code, message, newPath, owner, cause);
        }

        /**
         * Returns the place of the problem, for example inside of a config.
         *
         * @return the path, if somebody added one
         */
        public Uncertain<ErrorPath> path() {
            return Uncertain.of(path);
        }

        /**
         * Returns the mod the error comes from.
         *
         * @return the id of the mod, if somebody added it
         */
        public Uncertain<OwnerId> owner() {
            return Uncertain.of(owner);
        }

        /**
         * Returns the exception behind the problem.
         *
         * @return the exception, if there is one
         */
        public Uncertain<Throwable> cause() {
            return Uncertain.of(cause);
        }

        @Override
        public ErrorCode code() {
            return code;
        }

        @Override
        public String message() {
            return message;
        }

        @Override
        public ImmutableList<Single> errors() {
            return Lists.immutableOf(this);
        }

        @Override
        public Single atPath(String key) {
            return at(path == null ? ErrorPath.key(key) : path.atPath(key));
        }

        @Override
        public Single atPath(int index) {
            return at(path == null ? ErrorPath.index(index) : path.atPath(index));
        }

        @Override
        public Single attributeTo(OwnerId owner) {
            Checks.checkParameterNotNull(owner, "owner");
            return this.owner != null ? this : new Single(code, message, path, owner, cause);
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Single error
                    && code.equals(error.code)
                    && message.equals(error.message)
                    && Objects.equals(path, error.path)
                    && Objects.equals(owner, error.owner)
                    && cause == error.cause;
        }

        @Override
        public int hashCode() {
            return Objects.hash(code, message, path, owner, System.identityHashCode(cause));
        }

        /**
         * Returns the error as one line, for example {@code SHOP at rewards[2].item (mymod): no such item}.
         *
         * <p>A line feed, a carriage return, or both of them in this order, is written as the two characters
         * {@code \n}, wherever it is in the text. {@link #message()} keeps it.
         *
         * @return the code, the path and the owner if there are any, and the message
         */
        @Override
        public String toString() {
            String text = code.name()
                    + (path == null ? "" : " at " + path)
                    + (owner == null ? "" : " (" + owner + ")")
                    + ": " + message;
            return text.replace("\r\n", "\\n").replace("\n", "\\n").replace("\r", "\\n");
        }
    }

    /**
     * Two or more problems that are reported together, for example all wrong entries of a config.
     *
     * <p>Path, owner and cause belong to the parts, see {@link #errors()}. Two of them are equal if their parts
     * are equal and in the same order.
     */
    final class Combined implements Error {

        private final ImmutableList<Single> parts;

        private Combined(ImmutableList<Single> parts) {
            this.parts = parts;
        }

        private static Combined of(Iterable<? extends Error> errors) {
            return new Combined(Lists.<Error>immutableFrom(errors).flatMap(Error::errors));
        }

        @Override
        public ErrorCode code() {
            return StandardErrorCode.COMBINED;
        }

        @Override
        public String message() {
            return parts.size() + " errors";
        }

        @Override
        public ImmutableList<Single> errors() {
            return parts;
        }

        @Override
        public Combined atPath(String key) {
            return new Combined(parts.map(part -> part.atPath(key)));
        }

        @Override
        public Combined atPath(int index) {
            return new Combined(parts.map(part -> part.atPath(index)));
        }

        @Override
        public Combined attributeTo(OwnerId owner) {
            return new Combined(parts.map(part -> part.attributeTo(owner)));
        }

        @Override
        public boolean equals(@Nullable Object other) {
            return other instanceof Combined error && parts.equals(error.parts);
        }

        @Override
        public int hashCode() {
            return parts.hashCode();
        }

        /**
         * Returns the message, followed by one indented line for each error.
         *
         * @return the text with several lines
         * @see Single#toString()
         */
        @Override
        public String toString() {
            return message() + "\n  " + parts.join("\n  ");
        }
    }
}
