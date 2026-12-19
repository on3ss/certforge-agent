package dev.certforge.agent.host;

import dev.certforge.agent.TestCertificate;
import dev.certforge.agent.token.PinState;
import dev.certforge.agent.token.SigningCertificateCatalog;
import dev.certforge.agent.token.TokenCertificate;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NativeHostTest {
    private NativeHost host(List<TokenCertificate> certs, CertificateSelectionPrompt selection) {
        return new NativeHost(new SigningCertificateCatalog() {
            @Override
            public List<TokenCertificate> findAll() {
                return certs;
            }

            @Override
            public PinState readPinState(TokenCertificate c) {
                throw new UnsupportedOperationException();
            }

            @Override
            public String readTokenSerial(TokenCertificate c) {
                throw new UnsupportedOperationException();
            }
        }, selection);
    }

    private final NativeHost host = host(List.of(), _ -> Optional.empty());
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

    @Test
    void returnsOnlyTheCertificateForTheSelection() throws Exception {
        TokenCertificate cert = tokenCert();
        NativeHost h = host(List.of(cert), _ -> Optional.of(cert));

        byte[] raw = h.handle(GET_CERT.getBytes(StandardCharsets.UTF_8));
        JsonNode r = mapper.readTree(raw);

        assertTrue(r.get("ok").asBoolean());
        assertEquals("AQID", r.get("certificate").asText());   // Base64 of {1,2,3}
        assertEquals("SHA-256", r.get("hashFunctions").get(0).asText());
        String text = new String(raw, StandardCharsets.UTF_8);
        assertFalse(text.contains("token.dll"));                // no local details leak
        assertFalse(text.contains("serial"));
    }

    @Test
    void emptyCatalogReportsNoCertificateWithoutOpeningDialog() throws Exception {
        NativeHost h = host(List.of(), _ -> fail("Dialog must not open"));
        assertEquals("NO_CERTIFICATE", call(h, GET_CERT).get("error").asText());
    }

    @Test
    void closedDialogReportsUserCancelled() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> Optional.empty());
        assertEquals("USER_CANCELLED", call(h, GET_CERT).get("error").asText());
    }

    @Test
    void missingOriginIsRejected() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> fail("Dialog must not open"));
        JsonNode r = call(h, "{\"id\":\"8\",\"command\":\"getSigningCertificate\"}");
        assertEquals("BAD_REQUEST", r.get("error").asText());
    }

    private JsonNode call(NativeHost h, String json) throws Exception {
        return mapper.readTree(h.handle(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static final String GET_CERT =
            "{\"id\":\"7\",\"command\":\"getSigningCertificate\",\"origin\":\"https://app.example.com\"}";

    private static TokenCertificate tokenCert() {
        return new TokenCertificate("token.dll", 17L, "Test token", "serial",
                "object-id", new TestCertificate(), PinState.PIN_OK);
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