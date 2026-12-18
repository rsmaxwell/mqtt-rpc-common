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
 * <p>A bad argument is reported as {@link RpcStatusException} with status 400 (0087-DEF) and a
 * reason code with values (0088-FEAT), so the client can show a reason, not a server error. The
 * values name the argument and, for a wrong type, the kinds of value involved (as {@code KIND_} keys
 * of {@link Reasons}); they never include the value itself (0082-DEF):
 * <ul>
 * <li>{@code argumentMissing [x]}</li>
 * <li>{@code argumentNull [x]}</li>
 * <li>{@code argumentWrongType [x, string, number]}</li>
 * <li>{@code argumentOutOfRange [x]}, {@code argumentWrongSize [x, 4, 3]},
 * {@code argumentTooLarge [x, 2, 3]}</li>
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
		return asType(key, required(map, key), Boolean.class, Reasons.KIND_BOOLEAN);
	}

	public static Boolean getBooleanOrNull(Map<String, Object> map, String key) throws Exception {
		return getBooleanOrDefault(map, key, null);
	}

	public static Boolean getBooleanOrDefault(Map<String, Object> map, String key, Boolean defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asType(key, map.get(key), Boolean.class, Reasons.KIND_BOOLEAN);
	}

	// ---------------------------------------------------------------------------------------------
	// ByteBuffer

	public static ByteBuffer getByteBuffer(Map<String, Object> map, String key) throws Exception {
		return asType(key, required(map, key), ByteBuffer.class, Reasons.KIND_BYTE_BUFFER);
	}

	public static ByteBuffer getByteBufferOrNull(Map<String, Object> map, String key) throws Exception {
		return getByteBufferOrDefault(map, key, null);
	}

	public static ByteBuffer getByteBufferOrDefault(Map<String, Object> map, String key, ByteBuffer defaultValue) throws Exception {
		if (useDefault(map, key, defaultValue)) {
			return defaultValue;
		}
		return asType(key, map.get(key), ByteBuffer.class, Reasons.KIND_BYTE_BUFFER);
	}

	// ---------------------------------------------------------------------------------------------
	// byte[]

	public static byte[] getByteArray(Map<String, Object> map, String key) throws Exception {
		return asType(key, required(map, key), byte[].class, Reasons.KIND_BYTE_ARRAY);
	}

	public static byte[] getByteArraySize(Map<String, Object> map, String key, Long size) throws Exception {
		byte[] bytes = getByteArray(map, key);
		if (bytes.length != size) {
			throw RpcStatusException.badRequest(Reasons.ARGUMENT_WRONG_SIZE, key, String.valueOf(size),
					String.valueOf(bytes.length));
		}
		return bytes;
	}

	public static byte[] getByteArrayMaxSize(Map<String, Object> map, String key, Long maxSize) throws Exception {
		byte[] bytes = getByteArray(map, key);
		if (bytes.length > maxSize) {
			throw RpcStatusException.badRequest(Reasons.ARGUMENT_TOO_LARGE, key, String.valueOf(maxSize),
					String.valueOf(bytes.length));
		}
		return bytes;
	}

	// ---------------------------------------------------------------------------------------------
	// Helpers

	/** The value of a required argument: present and not null. */
	private static Object required(Map<String, Object> map, String key) throws RpcStatusException {
		if (map == null || !map.containsKey(key)) {
			throw RpcStatusException.badRequest(Reasons.ARGUMENT_MISSING, key);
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
		return RpcStatusException.badRequest(Reasons.ARGUMENT_NULL, key);
	}

	private static RpcStatusException wrongType(String key, String expected, Object obj) {
		return RpcStatusException.badRequest(Reasons.ARGUMENT_WRONG_TYPE, key, expected, kind(obj));
	}

	private static <T> T asType(String key, Object obj, Class<T> type, String expected) throws RpcStatusException {
		if (!type.isInstance(obj)) {
			throw wrongType(key, expected, obj);
		}
		return type.cast(obj);
	}

	private static String asString(String key, Object obj) throws RpcStatusException {
		return asType(key, obj, String.class, Reasons.KIND_STRING);
	}

	private static Number asNumber(String key, Object obj) throws RpcStatusException {
		return asType(key, obj, Number.class, Reasons.KIND_NUMBER);
	}

	private static Integer asInteger(String key, Object obj) throws RpcStatusException {
		if (obj instanceof Integer value) {
			return value;
		}
		if (obj instanceof Long || obj instanceof BigInteger) {
			throw RpcStatusException.badRequest(Reasons.ARGUMENT_OUT_OF_RANGE, key);
		}
		throw wrongType(key, Reasons.KIND_INTEGER, obj);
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

	/** The kind of a value as a key (0088-FEAT), in JSON terms where possible; never the value itself. */
	static String kind(Object obj) {
		if (obj instanceof String) {
			return Reasons.KIND_STRING;
		}
		if (obj instanceof Boolean) {
			return Reasons.KIND_BOOLEAN;
		}
		if (obj instanceof Integer || obj instanceof Long || obj instanceof Short || obj instanceof Byte
				|| obj instanceof BigInteger) {
			return Reasons.KIND_INTEGER;
		}
		if (obj instanceof Number) {
			return Reasons.KIND_DECIMAL;
		}
		if (obj instanceof Map) {
			return Reasons.KIND_OBJECT;
		}
		if (obj instanceof Collection || obj instanceof Object[]) {
			return Reasons.KIND_ARRAY;
		}
		if (obj instanceof ByteBuffer) {
			return Reasons.KIND_BYTE_BUFFER;
		}
		if (obj instanceof byte[]) {
			return Reasons.KIND_BYTE_ARRAY;
		}
		return Reasons.KIND_OTHER;
	}
}
