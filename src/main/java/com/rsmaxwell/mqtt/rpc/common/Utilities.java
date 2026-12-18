package com.rsmaxwell.mqtt.rpc.common;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.Map;

import com.rsmaxwell.mqtt.rpc.exceptions.RpcStatusException;

/**
 * Reads RPC arguments from a request's argument map.
 *
 * <p>A bad argument is reported as {@link RpcStatusException} with status {@code 400 bad request}
 * (0087-DEF), so the client gets a reason it can show, not a server error. Reasons name the
 * argument and, for a wrong type, the kinds of value involved; they never include the value
 * itself (0082-DEF):
 * <ul>
 * <li>{@code missing argument 'x'}</li>
 * <li>{@code null argument 'x'}</li>
 * <li>{@code argument 'x' must be a string, not a number}</li>
 * </ul>
 *
 * <p>Null values (0087-DEF): a request can carry an explicit null ({@code "x": null}), which is
 * different from leaving {@code x} out.
 * <ul>
 * <li>Required getters ({@code getString}, {@code getLong}, ...): a null value is a bad argument.</li>
 * <li>Optional getters ({@code ...OrNull}, {@code ...OrDefault}): a missing key gives the default.
 * A null value is accepted only where the default is itself null, and then gives null;
 * otherwise it is a bad argument. So {@code getStringOrDefault(args, "subdir", "")} rejects
 * {@code "subdir": null} rather than quietly using the top directory.</li>
 * </ul>
 * A handler that gives null its own meaning (for example "remove the image") reads
 * {@code args.containsKey} and {@code args.get} itself.
 *
 * <p>The getters declare {@code throws Exception} for compatibility with existing callers.
 */
public abstract class Utilities {

	public static Object put(Map<String, Object> map, String key, Object value) {
		return map.put(key, value);
	}

	public static boolean containsKey(Map<String, Object> map, String key) {
		return map.containsKey(key);
	}

	// ---------------------------------------------------------------------------------------------
	// String

	public static String getString(Map<String, Object> map, String key) throws Exception {
		return asString(key, required(map, key));
	}

	public static String getStringOrNull(Map<String, Object> map, String key) throws Exception {
		return getStringOrDefault(map, key, null);
	}

	public static String getStringOrDefault(Map<String, Object> map, String key, String defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asString(key, map.get(key));
	}

	// ---------------------------------------------------------------------------------------------
	// Integer

	public static Integer getInteger(Map<String, Object> map, String key) throws Exception {
		return asInteger(key, required(map, key));
	}

	public static Integer getIntegerOrNull(Map<String, Object> map, String key) throws Exception {
		return getIntegerOrDefault(map, key, null);
	}

	public static Integer getIntegerOrDefault(Map<String, Object> map, String key, Integer defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asInteger(key, map.get(key));
	}

	// ---------------------------------------------------------------------------------------------
	// Long

	public static Long getLong(Map<String, Object> map, String key) throws Exception {
		return asNumber(key, required(map, key)).longValue();
	}

	public static Long getLongOrNull(Map<String, Object> map, String key) throws Exception {
		return getLongOrDefault(map, key, null);
	}

	public static Long getLongOrDefault(Map<String, Object> map, String key, Long defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asNumber(key, map.get(key)).longValue();
	}

	// ---------------------------------------------------------------------------------------------
	// Double

	public static Double getDouble(Map<String, Object> map, String key) throws Exception {
		return asNumber(key, required(map, key)).doubleValue();
	}

	public static Double getDoubleOrNull(Map<String, Object> map, String key) throws Exception {
		return getDoubleOrDefault(map, key, null);
	}

	public static Double getDoubleOrDefault(Map<String, Object> map, String key, Double defaultValue) throws Exception {
		// 0087-DEF: a missing key now gives defaultValue (it used to give null).
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asNumber(key, map.get(key)).doubleValue();
	}

	// ---------------------------------------------------------------------------------------------
	// BigDecimal

	public static BigDecimal getBigDecimal(Map<String, Object> map, String key) throws Exception {
		return toBigDecimal(asNumber(key, required(map, key)));
	}

	public static BigDecimal getBigDecimalOrNull(Map<String, Object> map, String key) throws Exception {
		return getBigDecimalOrDefaultValue(map, key, null);
	}

	public static BigDecimal getBigDecimalOrDefaultValue(Map<String, Object> map, String key, BigDecimal defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return toBigDecimal(asNumber(key, map.get(key)));
	}

	// ---------------------------------------------------------------------------------------------
	// Boolean

	public static Boolean getBoolean(Map<String, Object> map, String key) throws Exception {
		return asType(key, required(map, key), Boolean.class, "a boolean");
	}

	public static Boolean getBooleanOrNull(Map<String, Object> map, String key) throws Exception {
		return getBooleanOrDefault(map, key, null);
	}

	public static Boolean getBooleanOrDefault(Map<String, Object> map, String key, Boolean defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asType(key, map.get(key), Boolean.class, "a boolean");
	}

	// ---------------------------------------------------------------------------------------------
	// ByteBuffer

	public static ByteBuffer getByteBuffer(Map<String, Object> map, String key) throws Exception {
		return asType(key, required(map, key), ByteBuffer.class, "a byte buffer");
	}

	public static ByteBuffer getByteBufferOrNull(Map<String, Object> map, String key) throws Exception {
		return getByteBufferOrDefault(map, key, null);
	}

	public static ByteBuffer getByteBufferOrDefault(Map<String, Object> map, String key, ByteBuffer defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asType(key, map.get(key), ByteBuffer.class, "a byte buffer");
	}

	// ---------------------------------------------------------------------------------------------
	// byte[]

	public static byte[] getByteArray(Map<String, Object> map, String key) throws Exception {
		return asType(key, required(map, key), byte[].class, "a byte array");
	}

	public static byte[] getByteArraySize(Map<String, Object> map, String key, Long size) throws Exception {
		byte[] bytes = getByteArray(map, key);
		if (bytes.length != size) {
			throw RpcStatusException.badRequest(
					String.format("argument '%s' must be %d bytes, not %d", key, size, bytes.length));
		}
		return bytes;
	}

	public static byte[] getByteArrayMaxSize(Map<String, Object> map, String key, Long maxSize) throws Exception {
		byte[] bytes = getByteArray(map, key);
		if (bytes.length > maxSize) {
			throw RpcStatusException.badRequest(
					String.format("argument '%s' must be at most %d bytes, not %d", key, maxSize, bytes.length));
		}
		return bytes;
	}

	// ---------------------------------------------------------------------------------------------
	// Helpers

	/** The value of a required argument: present and not null. */
	private static Object required(Map<String, Object> map, String key) throws RpcStatusException {
		if (map == null || !map.containsKey(key)) {
			throw RpcStatusException.badRequest(String.format("missing argument '%s'", key));
		}
		Object obj = map.get(key);
		if (obj == null) {
			throw nullArgument(key);
		}
		return obj;
	}

	/**
	 * Whether an optional getter should return its default: the key is missing, or its value is null
	 * and the default is null too. A null value with a non-null default is a bad argument.
	 */
	private static boolean useDefault(Map<String, Object> map, String key, Object defaultValue) throws RpcStatusException {
		if (map == null || !map.containsKey(key)) {
			return true;
		}
		if (map.get(key) != null) {
			return false;
		}
		if (defaultValue == null) {
			return true;
		}
		throw nullArgument(key);
	}

	private static RpcStatusException nullArgument(String key) {
		return RpcStatusException.badRequest(String.format("null argument '%s'", key));
	}

	private static RpcStatusException wrongType(String key, String expected, Object obj) {
		return RpcStatusException.badRequest(String.format("argument '%s' must be %s, not %s", key, expected, kind(obj)));
	}

	private static <T> T asType(String key, Object obj, Class<T> type, String expected) throws RpcStatusException {
		if (!type.isInstance(obj)) {
			throw wrongType(key, expected, obj);
		}
		return type.cast(obj);
	}

	private static String asString(String key, Object obj) throws RpcStatusException {
		return asType(key, obj, String.class, "a string");
	}

	private static Number asNumber(String key, Object obj) throws RpcStatusException {
		return asType(key, obj, Number.class, "a number");
	}

	private static Integer asInteger(String key, Object obj) throws RpcStatusException {
		if (obj instanceof Integer value) {
			return value;
		}
		if (obj instanceof Long || obj instanceof BigInteger) {
			throw RpcStatusException.badRequest(String.format("argument '%s' is out of range", key));
		}
		throw wrongType(key, "an integer", obj);
	}

	private static BigDecimal toBigDecimal(Number number) {
		if (number instanceof BigDecimal decimal) {
			return decimal;
		} else if (number instanceof Long || number instanceof Integer) {
			return BigDecimal.valueOf(number.longValue());
		} else if (number instanceof Double || number instanceof Float) {
			return BigDecimal.valueOf(number.doubleValue());
		} else {
			return new BigDecimal(number.toString());
		}
	}

	/** The kind of a value, in JSON terms where possible; never the value itself. */
	static String kind(Object obj) {
		if (obj instanceof String) {
			return "a string";
		}
		if (obj instanceof Boolean) {
			return "a boolean";
		}
		if (obj instanceof Integer || obj instanceof Long || obj instanceof Short || obj instanceof Byte
				|| obj instanceof BigInteger) {
			return "an integer";
		}
		if (obj instanceof Number) {
			return "a decimal number";
		}
		if (obj instanceof Map) {
			return "an object";
		}
		if (obj instanceof Collection || obj instanceof Object[]) {
			return "an array";
		}
		if (obj instanceof ByteBuffer) {
			return "a byte buffer";
		}
		if (obj instanceof byte[]) {
			return "a byte array";
		}
		return "a " + obj.getClass().getSimpleName();
	}
}
