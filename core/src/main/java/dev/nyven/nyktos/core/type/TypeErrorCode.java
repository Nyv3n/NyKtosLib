package dev.nyven.nyktos.core.type;

import dev.nyven.nyktos.core.result.ErrorCode;

/** The codes of errors about types. */
public enum TypeErrorCode implements ErrorCode {

    /** A value does not have the expected type, see {@link TypeToken#cast(Object)}. */
    WRONG_TYPE
}
