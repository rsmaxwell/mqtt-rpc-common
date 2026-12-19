package com.rsmaxwell.mqtt.rpc.common;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * The outcome of one RPC request, sent with every reply as the {@code status} user property
 * (0088-FEAT; typed inserts 0090-CHG, 0.0.13):
 *
 * <pre>{"code":400,"reason":"fieldTooShort","inserts":["username",3]}</pre>
 *
 * <ul>
 * <li>{@code code}: an HTTP-style number (200, 400, 401, 403, 404, 409, 500).</li>
 * <li>{@code reason}: a camelCase code from one flat list; the client maps it to fixed text. A
 * successful reply has {@code success}. The library's own reasons are in {@link Reasons}; an
 * application adds its own.</li>
 * <li>{@code inserts}: zero or more JSON scalars (string, number or boolean) inserted into that
 * text in order ({0}, {1}, ...). Each reason fixes the position, name and type of its inserts.
 * Never a password, token, raw exception text or SQL.</li>
 * </ul>
 *
 * <p>Writers always send {@code inserts} (empty when there are none). {@link #of} and the
 * {@code RpcStatusException} and {@code Response} factories refuse a null or non-scalar insert
 * with {@link IllegalArgumentException}, so a mistake shows up in a test, not in a reply.
 *
 * <p>Readers are tolerant: a missing or null {@code inserts} is empty, a null insert is "", a
 * non-scalar insert is kept as its text, and unknown properties are ignored. A missing reason is read by the numeric code alone. Whole numbers are
 * held as {@link Long} and other numbers as {@link Double}, so equality does not depend on how a
 * number was written or read. The payload of a reply carries data only.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Status(
        @JsonProperty("code") int code,
        @JsonProperty("reason") String reason,
        @JsonProperty("inserts") List<Object> inserts) {

    public static final int OK = HttpURLConnection.HTTP_OK;
    public static final int BAD_REQUEST = HttpURLConnection.HTTP_BAD_REQUEST;
    public static final int UNAUTHORIZED = HttpURLConnection.HTTP_UNAUTHORIZED;
    public static final int FORBIDDEN = HttpURLConnection.HTTP_FORBIDDEN;
    public static final int NOT_FOUND = HttpURLConnection.HTTP_NOT_FOUND;
    public static final int CONFLICT = HttpURLConnection.HTTP_CONFLICT;
    /** 0091-DEF: the request is larger than the responder accepts. */
    public static final int PAYLOAD_TOO_LARGE = HttpURLConnection.HTTP_ENTITY_TOO_LARGE;
    public static final int INTERNAL_ERROR = HttpURLConnection.HTTP_INTERNAL_ERROR;

    /** Tolerant: used when reading. Writers use {@link #of}, which checks each insert. */
    public Status {
        if (inserts == null) {
            inserts = List.of();
        } else {
            List<Object> copy = new ArrayList<>(inserts.size());
            for (Object insert : inserts) {
                copy.add(tolerant(insert));
            }
            inserts = Collections.unmodifiableList(copy);
        }
    }

    /**
     * A status with the given code, reason and inserts. Each insert must be a {@link String}, a
     * {@link Number} or a {@link Boolean}.
     *
     * @throws IllegalArgumentException if an insert is null or of any other type
     */
    public static Status of(int code, String reason, Object... inserts) {
        if (inserts == null) {
            return new Status(code, reason, List.of());
        }
        for (int i = 0; i < inserts.length; i++) {
            if (!isScalar(inserts[i])) {
                throw new IllegalArgumentException("insert " + i + " of reason '" + reason
                        + "' must be a string, number or boolean, not "
                        + (inserts[i] == null ? "null" : inserts[i].getClass().getSimpleName()));
            }
        }
        return new Status(code, reason, Arrays.asList(inserts));
    }

    /** The status of a successful reply: 200, {@code success}, no inserts. */
    public static Status success() {
        return new Status(OK, Reasons.SUCCESS, List.of());
    }

    /** True for a string, a number or a boolean. */
    public static boolean isScalar(Object insert) {
        return insert instanceof String || insert instanceof Number || insert instanceof Boolean;
    }

    private static Object tolerant(Object insert) {
        if (insert == null) {
            return "";
        }
        if (insert instanceof Number number) {
            return normalise(number);
        }
        if (insert instanceof String || insert instanceof Boolean) {
            return insert;
        }
        return String.valueOf(insert);
    }

    private static Object normalise(Number number) {
        if (number instanceof Long) {
            return number;
        }
        if (number instanceof Integer || number instanceof Short || number instanceof Byte) {
            return number.longValue();
        }
        if (number instanceof BigInteger big) {
            return big.bitLength() < 64 ? (Object) big.longValue() : big;
        }
        if (number instanceof BigDecimal decimal) {
            try {
                return decimal.longValueExact();
            } catch (ArithmeticException notWhole) {
                return decimal.doubleValue();
            }
        }
        return number.doubleValue();
    }

    @JsonIgnore
    public boolean isOk() {
        return code == OK;
    }

    public int getCode() {
        return code;
    }

    public String getReason() {
        return reason;
    }

    public List<Object> getInserts() {
        return inserts;
    }

    /** For logs: {@code 400 fieldTooShort [username, 3]}. */
    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append(code);
        if (reason != null) {
            builder.append(' ').append(reason);
        }
        if (!inserts.isEmpty()) {
            builder.append(' ').append(inserts);
        }
        return builder.toString();
    }
}
