package dev.certforge.agent.host;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class NativeHostTest {
    private final NativeHost host = new NativeHost();
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void statusReturnsVersions() throws Exception {
        JsonNode r = call("{\"id\":\"1\",\"command\":\"status\"}");
        assertEquals("1", r.get("id").asText());
        assertTrue(r.get("ok").asBoolean());
        assertEquals(1, r.get("protocolVersion").asInt());
    }

    @Test
    void unknownCommandIsRejected() throws Exception {
        JsonNode r = call("{\"id\":\"2\",\"command\":\"format-disk\"}");
        assertFalse(r.get("ok").asBoolean());
        assertEquals("UNKNOWN_COMMAND", r.get("error").asText());
    }

    @Test
    void malformedJsonIsRejected() throws Exception {
        assertEquals("BAD_REQUEST", call("{not json").get("error").asText());
    }

    @Test
    void unknownFieldsAreRejected() throws Exception {
        assertEquals("BAD_REQUEST",
                call("{\"command\":\"status\",\"extra\":1}").get("error").asText());
    }

    @Test
    void missingCommandIsRejected() throws Exception {
        assertEquals("BAD_REQUEST", call("{\"id\":\"3\"}").get("error").asText());
    }

    @Test
    void jsonNullIsRejected() throws Exception {
        assertEquals("BAD_REQUEST", call("null").get("error").asText());
    }

    private JsonNode call(String json) throws Exception {
        return mapper.readTree(host.handle(json.getBytes(StandardCharsets.UTF_8)));
    }
}