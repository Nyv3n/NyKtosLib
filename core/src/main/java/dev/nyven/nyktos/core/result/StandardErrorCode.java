package dev.nyven.nyktos.core.result;

/** The codes the library itself uses, for errors without a code of their own. */
public enum StandardErrorCode implements ErrorCode {

    /** A problem nobody has to tell from others, see {@link Error#of(String)}. */
    GENERIC,

    /** An exception that was turned into an error, see {@link Error#of(Throwable)}. */
    EXCEPTION,

    /** Several errors at once, the code of every {@link Error.Combined}. */
    COMBINED,

    /** A value that is required but absent, see {@link Uncertain#result()}. */
    ABSENT
}
