package dev.nyven.nyktos.core.result;

import dev.nyven.nyktos.core.Checks;
import java.io.IOException;
import java.io.NotSerializableException;
import java.io.ObjectOutputStream;
import java.io.Serial;

/**
 * Thrown by {@link Result#orElseThrow()} for a failure that nobody expected.
 *
 * <p>Its message is {@code error.toString()}. Its cause is the cause of the error; for a combined error, the causes
 * of the parts are added as suppressed exceptions. It cannot be serialized: that throws a
 * {@link NotSerializableException}.
 */
public final class UnhandledErrorException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient Error error;

    /**
     * Creates the exception for an error.
     *
     * @param error the error nobody handled
     */
    UnhandledErrorException(Error error) {
        super(Checks.checkParameterNotNull(error, "error").toString());
        this.error = error;
        switch (error) {
            case Error.Single single -> single.cause().ifPresent(this::initCause);
            case Error.Combined combined ->
                    combined.errors().forEach(part -> part.cause().ifPresent(this::addSuppressed));
        }
    }

    /**
     * Returns the error behind the exception.
     *
     * @return the error
     */
    public Error error() {
        return error;
    }

    /**
     * Rejects to be written. The error holds objects of a mod that cannot be written, and without it the exception
     * is of no use.
     *
     * @param out not used
     * @throws IOException always, a {@link NotSerializableException}
     */
    @Serial
    private void writeObject(ObjectOutputStream out) throws IOException {
        throw new NotSerializableException(getClass().getName());
    }
}
