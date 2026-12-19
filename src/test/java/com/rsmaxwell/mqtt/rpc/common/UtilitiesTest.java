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
 * names the argument but never its value (0088-FEAT: a code with inserts); optional getters accept a null only where the default is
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

	/** Expects 400 with the given reason (0088-FEAT: {@code "reason [v1, v2]"}). */
	private static void badRequest(String reason, Executable call) {
		RpcStatusException e = assertThrows(RpcStatusException.class, call);
		assertEquals(Status.BAD_REQUEST, e.getStatus().code());
		String actual = e.getInserts().isEmpty() ? e.getReason() : e.getReason() + " " + e.getInserts();
		assertEquals(reason, actual);
		assertFalse(e.getInserts().toString().contains(SECRET), actual);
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
		badRequest("argumentMissing [x]", () -> Utilities.getString(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getInteger(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getLong(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getDouble(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getBigDecimal(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getBoolean(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getByteBuffer(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getByteArray(a, "x"));
		badRequest("argumentMissing [x]", () -> Utilities.getByteArraySize(a, "x", 3L));
		badRequest("argumentMissing [x]", () -> Utilities.getByteArrayMaxSize(a, "x", 3L));
		badRequest("argumentMissing [x]", () -> Utilities.getString(null, "x"));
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
		badRequest("argumentNull [n]", () -> Utilities.getString(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getInteger(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getLong(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getDouble(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getBigDecimal(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getBoolean(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getByteBuffer(a, "n"));
		badRequest("argumentNull [n]", () -> Utilities.getByteArray(a, "n"));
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

		badRequest("argumentNull [n]", () -> Utilities.getStringOrDefault(a, "n", ""));
		badRequest("argumentNull [n]", () -> Utilities.getIntegerOrDefault(a, "n", 0));
		badRequest("argumentNull [n]", () -> Utilities.getLongOrDefault(a, "n", 0L));
		badRequest("argumentNull [n]", () -> Utilities.getDoubleOrDefault(a, "n", 0.0));
		badRequest("argumentNull [n]", () -> Utilities.getBigDecimalOrDefaultValue(a, "n", BigDecimal.ZERO));
		badRequest("argumentNull [n]", () -> Utilities.getBooleanOrDefault(a, "n", false));
		badRequest("argumentNull [n]", () -> Utilities.getByteBufferOrDefault(a, "n", ByteBuffer.allocate(0)));
	}

	// ----- wrong type ------------------------------------------------------------------------------

	@Test
	void wrongTypesNameTheKindsButNeverTheValue() {
		Map<String, Object> a = args();
		badRequest("argumentWrongType [i, string, integer]", () -> Utilities.getString(a, "i"));
		badRequest("argumentWrongType [obj, string, object]", () -> Utilities.getString(a, "obj"));
		badRequest("argumentWrongType [list, string, array]", () -> Utilities.getString(a, "list"));
		badRequest("argumentWrongType [secret, integer, string]", () -> Utilities.getInteger(a, "secret"));
		badRequest("argumentWrongType [d, integer, decimal]", () -> Utilities.getInteger(a, "d"));
		badRequest("argumentWrongType [secret, number, string]", () -> Utilities.getLong(a, "secret"));
		badRequest("argumentWrongType [b, number, boolean]", () -> Utilities.getDouble(a, "b"));
		badRequest("argumentWrongType [secret, number, string]", () -> Utilities.getBigDecimal(a, "secret"));
		badRequest("argumentWrongType [secret, boolean, string]", () -> Utilities.getBoolean(a, "secret"));
		badRequest("argumentWrongType [secret, byteBuffer, string]", () -> Utilities.getByteBuffer(a, "secret"));
		badRequest("argumentWrongType [secret, byteArray, string]", () -> Utilities.getByteArray(a, "secret"));
		badRequest("argumentWrongType [secret, number, string]", () -> Utilities.getLongOrDefault(a, "secret", 0L));
		badRequest("argumentWrongType [i, string, integer]", () -> Utilities.getStringOrDefault(a, "i", ""));
		badRequest("argumentWrongType [i, string, integer]", () -> Utilities.getStringOrNull(a, "i"));
		badRequest("argumentWrongType [secret, number, string]", () -> Utilities.getDoubleOrDefault(a, "secret", 0.0));
	}

	@Test
	void anIntegerTooLargeForGetIntegerIsOutOfRange() {
		Map<String, Object> a = args();
		a.put("huge", new BigInteger("123456789012345678901234567890"));
		badRequest("argumentOutOfRange [l]", () -> Utilities.getInteger(a, "l"));
		badRequest("argumentOutOfRange [huge]", () -> Utilities.getInteger(a, "huge"));
	}

	@Test
	void byteArraySizesAreChecked() {
		Map<String, Object> a = args();
		badRequest("argumentWrongSize [bytes, 4, 3]", () -> Utilities.getByteArraySize(a, "bytes", 4L));
		badRequest("argumentTooLarge [bytes, 2, 3]", () -> Utilities.getByteArrayMaxSize(a, "bytes", 2L));
	}
}
