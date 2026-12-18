package com.rsmaxwell.mqtt.rpc.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

/** 0087-DEF: a request keeps explicit null arguments, distinct from absent ones, read-only. */
class RequestTest {

	private final ObjectMapper mapper = new ObjectMapper();

	@Test
	void decodingKeepsAnExplicitNullDistinctFromAnAbsentKey() throws Exception {
		Request request = mapper.readValue("{\"function\":\"updateFragment\",\"args\":{\"id\":7,\"imageId\":null}}",
				Request.class);

		assertEquals("updateFragment", request.function());
		assertTrue(request.args().containsKey("imageId"));
		assertNull(request.args().get("imageId"));
		assertFalse(request.args().containsKey("pageId"));
		assertEquals(7, request.args().get("id"));
	}

	@Test
	void theArgumentsAreReadOnly() throws Exception {
		Request request = mapper.readValue("{\"function\":\"f\",\"args\":{\"a\":1,\"b\":null}}", Request.class);

		assertThrows(UnsupportedOperationException.class, () -> request.args().put("c", 3));
		assertThrows(UnsupportedOperationException.class, () -> request.args().remove("a"));
		assertThrows(UnsupportedOperationException.class, () -> request.args().clear());
	}

	@Test
	void theArgumentsAreACopyOfTheCallersMap() {
		Map<String, Object> args = new HashMap<>();
		args.put("a", 1);
		args.put("b", null);
		Request request = new Request("f", args);

		args.put("c", 3);
		args.remove("a");

		assertEquals(2, request.args().size());
		assertEquals(1, request.args().get("a"));
		assertTrue(request.args().containsKey("b"));
		assertFalse(request.args().containsKey("c"));
	}

	@Test
	void theArgumentsKeepTheirOrder() throws Exception {
		Request request = mapper.readValue("{\"function\":\"f\",\"args\":{\"z\":1,\"a\":null,\"m\":2}}", Request.class);
		assertEquals(List.of("z", "a", "m"), List.copyOf(request.args().keySet()));
	}

	@Test
	void missingArgumentsGiveAnEmptyMap() throws Exception {
		assertTrue(new Request("f", null).args().isEmpty());
		assertTrue(new Request("f").args().isEmpty());
		assertTrue(mapper.readValue("{\"function\":\"f\"}", Request.class).args().isEmpty());
		assertTrue(mapper.readValue("{\"function\":\"f\",\"args\":null}", Request.class).args().isEmpty());
	}

	@Test
	void encodingKeepsTheNull() throws Exception {
		Map<String, Object> args = new HashMap<>();
		args.put("imageId", null);
		String json = mapper.writeValueAsString(new Request("addImageFragment", args));
		assertEquals("{\"function\":\"addImageFragment\",\"args\":{\"imageId\":null}}", json);
	}
}
