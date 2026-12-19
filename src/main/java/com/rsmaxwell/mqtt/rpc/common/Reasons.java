package com.rsmaxwell.mqtt.rpc.common;

/**
 * The reasons (codes) that mqtt-rpc itself sends (0088-FEAT). Applications add their own codes to
 * the same flat list of camelCase names; see {@link Status}. The inserts each code carries are
 * listed with it, in order.
 */
public final class Reasons {

    private Reasons() {
    }

    /** Every successful reply. No inserts. */
    public static final String SUCCESS = "success";

    /** The request payload could not be read. No inserts. */
    public static final String REQUEST_UNDECODABLE = "requestUndecodable";

    /**
     * The request is larger than the responder accepts (0091-DEF; code 413). Inserts: maximum bytes
     * (number), actual bytes (number). Sent only when the request names a reply topic and correlation data.
     */
    public static final String REQUEST_TOO_LARGE = "requestTooLarge";

    /** The request was empty. No inserts. */
    public static final String REQUEST_MISSING = "requestMissing";

    /** The request named no function (missing or empty). No inserts. */
    public static final String FUNCTION_MISSING = "functionMissing";

    /** The responder has no handler for the function. Inserts: function (string). */
    public static final String FUNCTION_UNKNOWN = "functionUnknown";

    /** A required argument is missing. Inserts: name (string). */
    public static final String ARGUMENT_MISSING = "argumentMissing";

    /** An argument that must have a value is null. Inserts: name (string). */
    public static final String ARGUMENT_NULL = "argumentNull";

    /** An argument has the wrong JSON kind. Inserts: name (string), expected kind (string), actual kind (string) (see the KIND_ keys). */
    public static final String ARGUMENT_WRONG_TYPE = "argumentWrongType";

    /** An argument is outside the range its type allows. Inserts: name (string). */
    public static final String ARGUMENT_OUT_OF_RANGE = "argumentOutOfRange";

    /** A byte-array argument has the wrong size. Inserts: name (string), expected bytes (number), actual bytes (number). */
    public static final String ARGUMENT_WRONG_SIZE = "argumentWrongSize";

    /** A byte-array argument is too large. Inserts: name (string), maximum bytes (number), actual bytes (number). */
    public static final String ARGUMENT_TOO_LARGE = "argumentTooLarge";

    /** An argument is not valid (for checks of one argument by a handler). Inserts: name (string). */
    public static final String ARGUMENT_INVALID = "argumentInvalid";

    /** The caller's token has expired. No inserts. */
    public static final String TOKEN_EXPIRED = "tokenExpired";

    /**
     * The server could not complete the request. Inserts: a reference (string), by default the request's
     * correlation id (the first 8 characters, as in the log); the full error is in the server log.
     */
    public static final String UNEXPECTED_ERROR = "unexpectedError";

    // Kind keys used as inserts of argumentWrongType (the client turns them into words).
    public static final String KIND_STRING = "string";
    public static final String KIND_BOOLEAN = "boolean";
    public static final String KIND_INTEGER = "integer";
    public static final String KIND_DECIMAL = "decimal";
    public static final String KIND_NUMBER = "number";
    public static final String KIND_OBJECT = "object";
    public static final String KIND_ARRAY = "array";
    public static final String KIND_BYTE_BUFFER = "byteBuffer";
    public static final String KIND_BYTE_ARRAY = "byteArray";
    public static final String KIND_OTHER = "other";
}
