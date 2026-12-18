package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.rsmaxwell.mqtt.rpc.exceptions.RpcStatusException;

/** 0088-FEAT: the status is a code, a reason and values; tolerant reading (K2). */
class StatusTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void createsStatus() {
        Status status = Status.of(400, "argumentMissing", "day");

        assertEquals(400, status.code());
        assertEquals("argumentMissing", status.reason());
        assertEquals(List.of("day"), status.values());
        assertEquals(status.code(), status.getCode());
        assertEquals(status.reason(), status.getReason());
        assertEquals(status.values(), status.getValues());
    }

    @Test
    void successHasTheSuccessReasonAndNoValues() {
        assertEquals(new Status(200, "success", List.of()), Status.success());
        assertTrue(Status.success().isOk());
        assertFalse(Status.of(400, "x").isOk());
    }

    @Test
    void valuesAreNeverNullAndCannotBeChanged() {
        assertEquals(List.of(), new Status(400, "x", null).values());
        assertEquals(List.of(), Status.of(400, "x").values());
        assertEquals(List.of("a", ""), new Status(400, "x", Arrays.asList("a", null)).values());

        List<String> source = new ArrayList<>(List.of("a"));
        Status status = new Status(400, "x", source);
        source.add("b");
        assertEquals(List.of("a"), status.values());
        assertThrows(UnsupportedOperationException.class, () -> status.values().add("c"));
    }

    @Test
    void hasValueEquality() {
        assertEquals(Status.of(409, "fragmentChanged", "42"), Status.of(409, "fragmentChanged", "42"));
        assertEquals(Status.of(409, "fragmentChanged", "42").hashCode(),
                Status.of(409, "fragmentChanged", "42").hashCode());
    }

    @Test
    void serializesCodeReasonAndValues() throws Exception {
        assertEquals("{\"code\":400,\"reason\":\"argumentWrongType\",\"values\":[\"id\",\"number\",\"string\"]}",
                mapper.writeValueAsString(Status.of(400, "argumentWrongType", "id", "number", "string")));
        assertEquals("{\"code\":200,\"reason\":\"success\",\"values\":[]}",
                mapper.writeValueAsString(Status.success()));
    }

    @Test
    void readsTolerantly() throws Exception {
        Status missing = mapper.readValue("{\"code\":409,\"reason\":\"fragmentLocked\"}", Status.class);
        assertEquals(List.of(), missing.values());

        Status nulls = mapper.readValue("{\"code\":409,\"reason\":\"x\",\"values\":null}", Status.class);
        assertEquals(List.of(), nulls.values());

        Status old = mapper.readValue("{\"code\":400,\"message\":\"bad request\"}", Status.class);
        assertEquals(400, old.code());
        assertNull(old.reason());
        assertEquals(List.of(), old.values());

        Status roundTrip = mapper.readValue(mapper.writeValueAsString(Status.of(400, "a", "b")), Status.class);
        assertEquals(Status.of(400, "a", "b"), roundTrip);
    }

    @Test
    void stringFormIsForLogs() {
        assertEquals("400 argumentMissing [day]", Status.of(400, "argumentMissing", "day").toString());
        assertEquals("200 success", Status.success().toString());
    }

    @Test
    void refusalsCarryTheirStatus() {
        RpcStatusException e = RpcStatusException.conflict("fragmentChanged", "42");
        assertEquals(Status.of(409, "fragmentChanged", "42"), e.getStatus());
        assertEquals("fragmentChanged", e.getReason());
        assertEquals(List.of("42"), e.getValues());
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
    }
}
