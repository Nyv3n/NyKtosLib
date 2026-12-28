package dev.nyven.nyktos.core.version;

import dev.nyven.nyktos.core.result.ErrorCode;

/** Says which text could not be read. */
public enum VersionErrorCode implements ErrorCode {

    /** The text is not a version, see {@link Version#parse(String)}. */
    INVALID_VERSION,

    /** The text is not a version range, see {@link VersionRange#parse(String)}. */
    INVALID_RANGE
}
