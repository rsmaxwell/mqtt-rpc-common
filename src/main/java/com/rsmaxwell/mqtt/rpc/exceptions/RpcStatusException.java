package com.rsmaxwell.mqtt.rpc.exceptions;

import java.util.List;

import com.rsmaxwell.mqtt.rpc.common.Reasons;
import com.rsmaxwell.mqtt.rpc.common.Status;

/**
 * A refusal: the status (code, reason and values) to reply with (0088-FEAT).
 *
 * <p>Unchecked (0.0.12), so the code that finds a problem can raise the coded refusal itself. The
 * responder replies with {@link #getStatus()}; the exception message is for logs only and is never
 * sent. Values must never hold passwords, tokens, raw exception text or SQL.
 *
 * <p>Lives in mqtt-rpc-common (moved from mqtt-rpc-responder in 0.0.11, same package, 0087-DEF).
 */
public class RpcStatusException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	private final Status status;

	public RpcStatusException(Status status) {
		super(String.valueOf(status));
		this.status = status;
	}

	public RpcStatusException(Status status, Throwable cause) {
		super(String.valueOf(status), cause);
		this.status = status;
	}

	public RpcStatusException(int code, String reason, String... values) {
		this(Status.of(code, reason, values));
	}

	public Status getStatus() {
		return status;
	}

	public String getReason() {
		return status.reason();
	}

	public List<String> getValues() {
		return status.values();
	}

	public static RpcStatusException badRequest(String reason, String... values) {
		return new RpcStatusException(Status.BAD_REQUEST, reason, values);
	}

	public static RpcStatusException unauthorized(String reason, String... values) {
		return new RpcStatusException(Status.UNAUTHORIZED, reason, values);
	}

	public static RpcStatusException forbidden(String reason, String... values) {
		return new RpcStatusException(Status.FORBIDDEN, reason, values);
	}

	public static RpcStatusException notFound(String reason, String... values) {
		return new RpcStatusException(Status.NOT_FOUND, reason, values);
	}

	public static RpcStatusException conflict(String reason, String... values) {
		return new RpcStatusException(Status.CONFLICT, reason, values);
	}

	public static RpcStatusException internalError(String reason, String... values) {
		return new RpcStatusException(Status.INTERNAL_ERROR, reason, values);
	}

	/**
	 * 500 {@code unexpectedError}. With no values the responder adds the request's correlation id as
	 * the reference. Pass the cause so that it is logged on the server (never sent).
	 */
	public static RpcStatusException unexpected(Throwable cause) {
		return new RpcStatusException(Status.of(Status.INTERNAL_ERROR, Reasons.UNEXPECTED_ERROR), cause);
	}
}
