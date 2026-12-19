package com.rsmaxwell.mqtt.rpc.common;

/**
 * A reply: its {@link Status} (sent as the {@code status} user property) and its payload (data only,
 * 0088-FEAT).
 */
public record Response(
        Status status,
        Object payload,
        boolean quit) {

    public static Response status(Status status, Object payload) {
        return new Response(status, payload, false);
    }

    /** A refusal: no payload. */
    public static Response refusal(int code, String reason, Object... inserts) {
        return new Response(Status.of(code, reason, inserts), null, false);
    }

    public static Response success() {
        return new Response(Status.success(), null, false);
    }

    public static Response success(Object payload) {
        return new Response(Status.success(), payload, false);
    }

    public static Response quitting() {
        return new Response(Status.success(), null, true);
    }
}
