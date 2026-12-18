package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import com.rsmaxwell.mqtt.rpc.exceptions.RpcStatusException;

/**
 * 0087-DEF: every getter reports a missing, null or wrong-type argument as 400 with a reason that
 * names the argument but never its value; optional getters accept a null only where the default is
 * null; getDoubleOrDefault returns its default when the key is missing.
 */
class UtilitiesTest {

	private static final String SECRET = "CANARY-value-0087";

	private static Map<String, Object> args() {
		Map<String, Object> args = new HashMap<>();
		args.put("s", "text");
		args.put("i", 12);
		args.put("l", 12345678901L);
		args.put("d", 1.5);
		args.put("big", new BigDecimal("2.25"));
		args.put("b", true);
		args.put("buf", ByteBuffer.wrap(new byte[] { 1 }));
		args.put("bytes", new byte[] { 1, 2, 3 });
		args.put("n", null);
		args.put("secret", SECRET);
		args.put("obj", Map.of("k", SECRET));
		args.put("list", List.of(SECRET));
		return args;
	}

	private static void badRequest(String reason, Executable call) {
		RpcStatusException e = assertThrows(RpcStatusException.class, call);
		assertEquals(Status.BAD_REQUEST.code(), e.getStatus().code());
		assertEquals(reason, e.getMessage());
		assertFalse(e.getMessage().contains(SECRET), e.getMessage());
	}

	// ----- right type ------------------------------------------------------------------------------

	@Test
	void requiredGettersReturnValuesOfTheRightType() throws Exception {
		Map<String, Object> a = args();
		assertEquals("text", Utilities.getString(a, "s"));
		assertEquals(12, Utilities.getInteger(a, "i"));
		assertEquals(12L, Utilities.getLong(a, "i"));
		assertEquals(12345678901L, Utilities.getLong(a, "l"));
		assertEquals(1.5, Utilities.getDouble(a, "d"));
		assertEquals(12.0, Utilities.getDouble(a, "i"));
		assertEquals(new BigDecimal("2.25"), Utilities.getBigDecimal(a, "big"));
		assertEquals(BigDecimal.valueOf(12L), Utilities.getBigDecimal(a, "i"));
		assertEquals(BigDecimal.valueOf(1.5), Utilities.getBigDecimal(a, "d"));
		assertEquals(Boolean.TRUE, Utilities.getBoolean(a, "b"));
		assertSame(a.get("buf"), Utilities.getByteBuffer(a, "buf"));
		assertArrayEquals(new byte[] { 1, 2, 3 }, Utilities.getByteArray(a, "bytes"));
		assertArrayEquals(new byte[] { 1, 2, 3 }, Utilities.getByteArraySize(a, "bytes", 3L));
		assertArrayEquals(new byte[] { 1, 2, 3 }, Utilities.getByteArrayMaxSize(a, "bytes", 3L));
	}

	@Test
	void optionalGettersReturnPresentValues() throws Exception {
		Map<String, Object> a = args();
		assertEquals("text", Utilities.getStringOrDefault(a, "s", "x"));
		assertEquals("text", Utilities.getStringOrNull(a, "s"));
		assertEquals(12, Utilities.getIntegerOrDefault(a, "i", 0));
		assertEquals(12L, Utilities.getLongOrDefault(a, "i", 0L));
		assertEquals(1.5, Utilities.getDoubleOrDefault(a, "d", 0.0));
		assertEquals(new BigDecimal("2.25"), Utilities.getBigDecimalOrDefaultValue(a, "big", BigDecimal.ONE));
		assertEquals(Boolean.TRUE, Utilities.getBooleanOrDefault(a, "b", false));
		assertSame(a.get("buf"), Utilities.getByteBufferOrDefault(a, "buf", null));
	}

	// ----- missing ---------------------------------------------------------------------------------

	@Test
	void requiredGettersRejectAMissingKey() {
		Map<String, Object> a = args();
		badRequest("missing argument 'x'", () -> Utilities.getString(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getInteger(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getLong(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getDouble(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getBigDecimal(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getBoolean(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getByteBuffer(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getByteArray(a, "x"));
		badRequest("missing argument 'x'", () -> Utilities.getByteArraySize(a, "x", 3L));
		badRequest("missing argument 'x'", () -> Utilities.getByteArrayMaxSize(a, "x", 3L));
		badRequest("missing argument 'x'", () -> Utilities.getString(null, "x"));
	}

	@Test
	void optionalGettersGiveTheDefaultForAMissingKey() throws Exception {
		Map<String, Object> a = args();
		assertEquals("dflt", Utilities.getStringOrDefault(a, "x", "dflt"));
		assertNull(Utilities.getStringOrNull(a, "x"));
		assertEquals(7, Utilities.getIntegerOrDefault(a, "x", 7));
		assertNull(Utilities.getIntegerOrNull(a, "x"));
		assertEquals(7L, Utilities.getLongOrDefault(a, "x", 7L));
		assertNull(Utilities.getLongOrNull(a, "x"));
		assertEquals(BigDecimal.TEN, Utilities.getBigDecimalOrDefaultValue(a, "x", BigDecimal.TEN));
		assertNull(Utilities.getBigDecimalOrNull(a, "x"));
		assertEquals(Boolean.FALSE, Utilities.getBooleanOrDefault(a, "x", false));
		assertNull(Utilities.getBooleanOrNull(a, "x"));
		assertNull(Utilities.getByteBufferOrNull(a, "x"));
		assertEquals("dflt", Utilities.getStringOrDefault(null, "x", "dflt"));
	}

	@Test
	void getDoubleOrDefaultGivesItsDefaultForAMissingKey() throws Exception {
		assertEquals(2.5, Utilities.getDoubleOrDefault(args(), "x", 2.5));
		assertNull(Utilities.getDoubleOrNull(args(), "x"));
	}

	// ----- null ------------------------------------------------------------------------------------

	@Test
	void requiredGettersRejectANullValue() {
		Map<String, Object> a = args();
		badRequest("null argument 'n'", () -> Utilities.getString(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getInteger(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getLong(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getDouble(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getBigDecimal(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getBoolean(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getByteBuffer(a, "n"));
		badRequest("null argument 'n'", () -> Utilities.getByteArray(a, "n"));
	}

	@Test
	void optionalGettersAcceptANullOnlyWhereTheDefaultIsNull() throws Exception {
		Map<String, Object> a = args();
		assertNull(Utilities.getStringOrNull(a, "n"));
		assertNull(Utilities.getStringOrDefault(a, "n", null));
		assertNull(Utilities.getIntegerOrNull(a, "n"));
		assertNull(Utilities.getLongOrNull(a, "n"));
		assertNull(Utilities.getDoubleOrNull(a, "n"));
		assertNull(Utilities.getBigDecimalOrNull(a, "n"));
		assertNull(Utilities.getBooleanOrNull(a, "n"));
		assertNull(Utilities.getByteBufferOrNull(a, "n"));

		badRequest("null argument 'n'", () -> Utilities.getStringOrDefault(a, "n", ""));
		badRequest("null argument 'n'", () -> Utilities.getIntegerOrDefault(a, "n", 0));
		badRequest("null argument 'n'", () -> Utilities.getLongOrDefault(a, "n", 0L));
		badRequest("null argument 'n'", () -> Utilities.getDoubleOrDefault(a, "n", 0.0));
		badRequest("null argument 'n'", () -> Utilities.getBigDecimalOrDefaultValue(a, "n", BigDecimal.ZERO));
		badRequest("null argument 'n'", () -> Utilities.getBooleanOrDefault(a, "n", false));
		badRequest("null argument 'n'", () -> Utilities.getByteBufferOrDefault(a, "n", ByteBuffer.allocate(0)));
	}

	// ----- wrong type ------------------------------------------------------------------------------

	@Test
	void wrongTypesNameTheKindsButNeverTheValue() {
		Map<String, Object> a = args();
		badRequest("argument 'i' must be a string, not an integer", () -> Utilities.getString(a, "i"));
		badRequest("argument 'obj' must be a string, not an object", () -> Utilities.getString(a, "obj"));
		badRequest("argument 'list' must be a string, not an array", () -> Utilities.getString(a, "list"));
		badRequest("argument 'secret' must be an integer, not a string", () -> Utilities.getInteger(a, "secret"));
		badRequest("argument 'd' must be an integer, not a decimal number", () -> Utilities.getInteger(a, "d"));
		badRequest("argument 'secret' must be a number, not a string", () -> Utilities.getLong(a, "secret"));
		badRequest("argument 'b' must be a number, not a boolean", () -> Utilities.getDouble(a, "b"));
		badRequest("argument 'secret' must be a number, not a string", () -> Utilities.getBigDecimal(a, "secret"));
		badRequest("argument 'secret' must be a boolean, not a string", () -> Utilities.getBoolean(a, "secret"));
		badRequest("argument 'secret' must be a byte buffer, not a string", () -> Utilities.getByteBuffer(a, "secret"));
		badRequest("argument 'secret' must be a byte array, not a string", () -> Utilities.getByteArray(a, "secret"));
		badRequest("argument 'secret' must be a number, not a string", () -> Utilities.getLongOrDefault(a, "secret", 0L));
		badRequest("argument 'i' must be a string, not an integer", () -> Utilities.getStringOrDefault(a, "i", ""));
		badRequest("argument 'i' must be a string, not an integer", () -> Utilities.getStringOrNull(a, "i"));
		badRequest("argument 'secret' must be a number, not a string", () -> Utilities.getDoubleOrDefault(a, "secret", 0.0));
	}

	@Test
	void anIntegerTooLargeForGetIntegerIsOutOfRange() {
		Map<String, Object> a = args();
		a.put("huge", new BigInteger("123456789012345678901234567890"));
		badRequest("argument 'l' is out of range", () -> Utilities.getInteger(a, "l"));
		badRequest("argument 'huge' is out of range", () -> Utilities.getInteger(a, "huge"));
	}

	@Test
	void byteArraySizesAreChecked() {
		Map<String, Object> a = args();
		badRequest("argument 'bytes' must be 4 bytes, not 3", () -> Utilities.getByteArraySize(a, "bytes", 4L));
		badRequest("argument 'bytes' must be at most 2 bytes, not 3", () -> Utilities.getByteArrayMaxSize(a, "bytes", 2L));
	}
}
