package dev.certforge.agent.host;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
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

    @Test
    void answersEachRequestInOrderUntilEndOfStream() throws Exception {
        var in = new ByteArrayInputStream(concat(
                frame("{\"id\":\"1\",\"command\":\"status\"}"),
                frame("{\"id\":\"2\",\"command\":\"nope\"}")));
        var out = new ByteArrayOutputStream();

        host.run(in, out);

        var replies = new ByteArrayInputStream(out.toByteArray());
        assertEquals("1", mapper.readTree(MessageFraming.read(replies).orElseThrow()).get("id").asText());
        assertEquals("2", mapper.readTree(MessageFraming.read(replies).orElseThrow()).get("id").asText());
        assertTrue(MessageFraming.read(replies).isEmpty());
    }

    @Test
    void brokenFrameStopsTheLoopWithoutAnswering() {
        var in = new ByteArrayInputStream(header(MessageFraming.MAX_LENGTH + 1));
        var out = new ByteArrayOutputStream();

        assertThrows(IOException.class, () -> host.run(in, out));
        assertEquals(0, out.size());
    }

    private static byte[] frame(String json) throws IOException {
        var out = new ByteArrayOutputStream();
        MessageFraming.write(out, json.getBytes(StandardCharsets.UTF_8));
        return out.toByteArray();
    }

    private static byte[] concat(byte[] a, byte[] b) {
        return ByteBuffer.allocate(a.length + b.length).put(a).put(b).array();
    }

    private static byte[] header(int length) {
        return ByteBuffer.allocate(4).order(ByteOrder.nativeOrder()).putInt(length).array();
    }
}