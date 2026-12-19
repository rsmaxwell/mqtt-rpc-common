package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rsmaxwell.mqtt.rpc.exceptions.RpcStatusException;

/**
 * 0088-FEAT: the status is a code, a reason and inserts; tolerant reading (K2). 0090-CHG: inserts
 * are typed JSON scalars (string, number, boolean), sent as {@code inserts}.
 */
class StatusTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void createsStatus() {
        Status status = Status.of(400, "fieldTooShort", "username", 3);

        assertEquals(400, status.code());
        assertEquals("fieldTooShort", status.reason());
        assertEquals(List.of("username", 3L), status.inserts());
        assertEquals(status.code(), status.getCode());
        assertEquals(status.reason(), status.getReason());
        assertEquals(status.inserts(), status.getInserts());
    }

    @Test
    void successHasTheSuccessReasonAndNoInserts() {
        assertEquals(new Status(200, "success", List.of()), Status.success());
        assertTrue(Status.success().isOk());
        assertFalse(Status.of(400, "x").isOk());
    }

    @Test
    void insertsAreNeverNullAndCannotBeChanged() {
        assertEquals(List.of(), new Status(400, "x", null).inserts());
        assertEquals(List.of(), Status.of(400, "x").inserts());
        assertEquals(List.of("a", ""), new Status(400, "x", Arrays.asList("a", null)).inserts());

        List<Object> source = new ArrayList<>(List.of("a"));
        Status status = new Status(400, "x", source);
        source.add("b");
        assertEquals(List.of("a"), status.inserts());
        assertThrows(UnsupportedOperationException.class, () -> status.inserts().add("c"));
    }

    @Test
    void writersMayUseOnlyStringsNumbersAndBooleans() {
        Status status = Status.of(400, "x", "a", 1, 2L, 2.5, true, (short) 3, new BigDecimal("4"),
                BigInteger.TEN, 1.5f);
        assertEquals(List.of("a", 1L, 2L, 2.5, true, 3L, 4L, 10L, 1.5), status.inserts());

        assertThrows(IllegalArgumentException.class, () -> Status.of(400, "x", (Object) null));
        assertThrows(IllegalArgumentException.class, () -> Status.of(400, "x", "a", Map.of("k", "v")));
        assertThrows(IllegalArgumentException.class, () -> Status.of(400, "x", List.of(1)));
        assertThrows(IllegalArgumentException.class, () -> RpcStatusException.badRequest("x", new Object()));
        assertThrows(IllegalArgumentException.class, () -> Response.refusal(400, "x", 'c'));
    }

    @Test
    void numbersCompareByValueNotByJavaType() {
        assertEquals(Status.of(409, "fragmentChanged", 42), Status.of(409, "fragmentChanged", 42L));
        assertEquals(Status.of(409, "fragmentChanged", 42).hashCode(),
                Status.of(409, "fragmentChanged", 42L).hashCode());
        assertFalse(Status.of(409, "fragmentChanged", 42).equals(Status.of(409, "fragmentChanged", "42")));
    }

    @Test
    void serializesCodeReasonAndTypedInserts() throws Exception {
        assertEquals("{\"code\":400,\"reason\":\"fieldTooShort\",\"inserts\":[\"username\",3]}",
                mapper.writeValueAsString(Status.of(400, "fieldTooShort", "username", 3)));
        assertEquals("{\"code\":400,\"reason\":\"x\",\"inserts\":[2.5,true]}",
                mapper.writeValueAsString(Status.of(400, "x", 2.5, true)));
        assertEquals("{\"code\":200,\"reason\":\"success\",\"inserts\":[]}",
                mapper.writeValueAsString(Status.success()));
    }

    @Test
    void readsTolerantly() throws Exception {
        Status missing = mapper.readValue("{\"code\":409,\"reason\":\"fragmentLocked\"}", Status.class);
        assertEquals(List.of(), missing.inserts());

        Status nulls = mapper.readValue("{\"code\":409,\"reason\":\"x\",\"inserts\":null}", Status.class);
        assertEquals(List.of(), nulls.inserts());

        Status nullInsert = mapper.readValue("{\"code\":409,\"reason\":\"x\",\"inserts\":[null,1]}", Status.class);
        assertEquals(List.of("", 1L), nullInsert.inserts());

        Status nonScalar = mapper.readValue("{\"code\":409,\"reason\":\"x\",\"inserts\":[{\"a\":1},[2]]}",
                Status.class);
        assertEquals(List.of("{a=1}", "[2]"), nonScalar.inserts());

        Status unknown = mapper.readValue("{\"code\":400,\"other\":\"x\"}", Status.class);
        assertEquals(400, unknown.code());
        assertNull(unknown.reason());
        assertEquals(List.of(), unknown.inserts());

        Status sent = Status.of(400, "a", "b", 7, 7L, 1.25, false);
        assertEquals(sent, mapper.readValue(mapper.writeValueAsString(sent), Status.class));
    }

    @Test
    void stringFormIsForLogs() {
        assertEquals("400 fieldTooShort [username, 3]", Status.of(400, "fieldTooShort", "username", 3).toString());
        assertEquals("200 success", Status.success().toString());
    }

    @Test
    void refusalsCarryTheirStatus() {
        RpcStatusException e = RpcStatusException.conflict("fragmentChanged", 42);
        assertEquals(Status.of(409, "fragmentChanged", 42), e.getStatus());
        assertEquals("fragmentChanged", e.getReason());
        assertEquals(List.of(42L), e.getInserts());
        assertEquals("409 fragmentChanged [42]", e.getMessage());
        assertTrue(e instanceof RuntimeException, "unchecked (P1)");

        IllegalStateException cause = new IllegalStateException("boom");
        RpcStatusException unexpected = RpcStatusException.unexpected(cause);
        assertEquals(Status.of(500, Reasons.UNEXPECTED_ERROR), unexpected.getStatus());
        assertEquals(cause, unexpected.getCause());

        assertEquals(400, RpcStatusException.badRequest("a").getStatus().code());
        assertEquals(401, RpcStatusException.unauthorized("a").getStatus().code());
        assertEquals(403, RpcStatusException.forbidden("a").getStatus().code());
        assertEquals(404, RpcStatusException.notFound("a").getStatus().code());
        assertEquals(500, RpcStatusException.internalError("a").getStatus().code());
    }

    @Test
    void responsesUseTheStatus() {
        assertEquals(Status.success(), Response.success().status());
        assertEquals(Status.success(), Response.success("x").status());
        assertEquals(Status.success(), Response.quitting().status());
        Response refusal = Response.refusal(403, "accountPending");
        assertEquals(Status.of(403, "accountPending"), refusal.status());
        assertNull(refusal.payload());
        assertEquals(Status.of(400, "fieldTooLong", "name", 20), Response.refusal(400, "fieldTooLong", "name", 20).status());
    }
}
