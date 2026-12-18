package com.rsmaxwell.mqtt.rpc.common;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * An RPC request: the function name and its arguments.
 *
 * <p>The arguments are a read-only copy that keeps explicit null values (0087-DEF), so a handler
 * can tell {@code "x": null} (key present, value null) from an absent key. Missing arguments
 * ({@code args} null) give an empty map.
 */
public record Request(
        String function,
        Map<String, Object> args) {

    public Request {
        args = args == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(args));
    }

    public Request(String function) {
        this(function, Map.of());
    }
}
