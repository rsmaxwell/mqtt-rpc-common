package com.rsmaxwell.mqtt.rpc.common;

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
 * (0088-FEAT):
 *
 * <pre>{"code":400,"reason":"argumentMissing","values":["day"]}</pre>
 *
 * <ul>
 * <li>{@code code}: an HTTP-style number (200, 400, 401, 403, 404, 409, 500).</li>
 * <li>{@code reason}: a camelCase code from one flat list; the client maps it to fixed text. A
 * successful reply has {@code success}. The library's own reasons are in {@link Reasons}; an
 * application adds its own.</li>
 * <li>{@code values}: zero or more strings inserted into that text in order ({0}, {1}, ...). Never
 * a password, token, raw exception text or SQL.</li>
 * </ul>
 *
 * Writers always send {@code values} (empty when there are none). Readers treat a missing or null
 * {@code values} as empty, a null element as "", and a missing reason by the numeric code alone.
 * Unknown properties (such as the {@code message} of mqtt-rpc 0.0.11 and earlier) are ignored. The
 * payload of a reply carries data only.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Status(
        @JsonProperty("code") int code,
        @JsonProperty("reason") String reason,
        @JsonProperty("values") List<String> values) {

    public static final int OK = HttpURLConnection.HTTP_OK;
    public static final int BAD_REQUEST = HttpURLConnection.HTTP_BAD_REQUEST;
    public static final int UNAUTHORIZED = HttpURLConnection.HTTP_UNAUTHORIZED;
    public static final int FORBIDDEN = HttpURLConnection.HTTP_FORBIDDEN;
    public static final int NOT_FOUND = HttpURLConnection.HTTP_NOT_FOUND;
    public static final int CONFLICT = HttpURLConnection.HTTP_CONFLICT;
    public static final int INTERNAL_ERROR = HttpURLConnection.HTTP_INTERNAL_ERROR;

    public Status {
        if (values == null) {
            values = List.of();
        } else {
            List<String> copy = new ArrayList<>(values.size());
            for (String value : values) {
                copy.add(value == null ? "" : value);
            }
            values = Collections.unmodifiableList(copy);
        }
    }

    /** A status with the given code, reason and values. */
    public static Status of(int code, String reason, String... values) {
        return new Status(code, reason, values == null ? List.of() : Arrays.asList(values));
    }

    /** The status of a successful reply: 200, {@code success}, no values. */
    public static Status success() {
        return new Status(OK, Reasons.SUCCESS, List.of());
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

    public List<String> getValues() {
        return values;
    }

    /** For logs: {@code 400 argumentMissing [day]}. */
    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append(code);
        if (reason != null) {
            builder.append(' ').append(reason);
        }
        if (!values.isEmpty()) {
            builder.append(' ').append(values);
        }
        return builder.toString();
    }
}
