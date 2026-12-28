package dev.nyven.nyktos.core.registry;

import dev.nyven.nyktos.core.result.ErrorCode;

/** The codes of errors about registries. */
public enum RegistryErrorCode implements ErrorCode {

    /** The key is already registered, by this or another mod. */
    DUPLICATE_KEY,

    /** The key is not registered. */
    UNKNOWN_KEY,

    /** The key belongs to another mod, so it cannot be changed. */
    NOT_OWNER,

    /** The mod or the registry was removed, so nothing can be added any more. */
    CLOSED,

    /** A listener threw an exception, which is the cause of the error. */
    LISTENER_FAILED
}
