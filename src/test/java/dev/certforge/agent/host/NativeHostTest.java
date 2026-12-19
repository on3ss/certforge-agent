package dev.certforge.agent.host;

import dev.certforge.agent.*;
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
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NativeHostTest {
    private static final String GET_CERT =
            "{\"id\":\"7\",\"command\":\"getSigningCertificate\",\"origin\":\"https://app.example.com\"}";
    private static final String SIGN = "{\"id\":\"9\",\"command\":\"sign\","
            + "\"origin\":\"https://app.example.com\",\"certificate\":\"AQID\","
            + "\"hashFunction\":\"SHA-256\",\"hash\":\"%s\",\"documentName\":\"contract.pdf\"}";
    private static final String HASH_32 = Base64.getEncoder().encodeToString(new byte[32]);

    /**
     * For tests where signing must never be reached.
     */
    private static final Signer NO_SIGNER = (_, _) -> fail("Signing must not be called");

    private final ObjectMapper mapper = new ObjectMapper();
    private final NativeHost host = host(List.of(), _ -> Optional.empty());

    // ---- protocol basics ----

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

    // ---- message loop ----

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

    // ---- getSigningCertificate ----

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

    // ---- sign ----

    @Test
    void signHandsTheApprovedRequestToTheSigner() throws Exception {
        List<SigningRequest> seen = new ArrayList<>();
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"),
                (_, request) -> {
                    seen.add(request);
                    return new SignOutcome.Signed(new byte[]{9, 9});
                });

        JsonNode r = call(h, SIGN.formatted(HASH_32));

        assertTrue(r.get("ok").asBoolean());
        assertEquals("CQk=", r.get("signature").asText());      // Base64 of {9,9}
        assertEquals(1, seen.size());
        assertEquals("https://app.example.com", seen.getFirst().origin());
        assertEquals("contract.pdf", seen.getFirst().documentName());
        assertArrayEquals(new byte[32], seen.getFirst().digest());
    }

    @Test
    void certificateNotOnTheTokenIsRejected() throws Exception {
        NativeHost h = host(List.of(), _ -> fail("No dialog expected"));
        assertEquals("CERTIFICATE_NOT_FOUND",
                call(h, SIGN.formatted(HASH_32)).get("error").asText());
    }

    @Test
    void shortDigestIsRejected() throws Exception {
        String hash31 = Base64.getEncoder().encodeToString(new byte[31]);
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"));
        assertEquals("BAD_REQUEST", call(h, SIGN.formatted(hash31)).get("error").asText());
    }

    @Test
    void otherHashFunctionsAreRejected() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"));
        String sha1 = SIGN.formatted(HASH_32).replace("SHA-256", "SHA-1");
        assertEquals("BAD_REQUEST", call(h, sha1).get("error").asText());
    }

    @Test
    void missingFieldsAreRejectedNotCrashed() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"));
        JsonNode r = call(h, "{\"id\":\"9\",\"command\":\"sign\","
                + "\"origin\":\"https://app.example.com\",\"hashFunction\":\"SHA-256\","
                + "\"documentName\":\"contract.pdf\"}");        // no hash, no certificate
        assertEquals("BAD_REQUEST", r.get("error").asText());
    }

    @Test
    void cancelledSigningIsReportedWithItsReason() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"),
                (_, _) -> new SignOutcome.Failed(SignFailure.USER_CANCELLED));
        JsonNode r = call(h, SIGN.formatted(HASH_32));
        assertFalse(r.get("ok").asBoolean());
        assertEquals("USER_CANCELLED", r.get("error").asText());
    }

    @Test
    void lockedTokenIsReportedWithItsReason() throws Exception {
        NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"),
                (_, _) -> new SignOutcome.Failed(SignFailure.PIN_LOCKED));
        assertEquals("PIN_LOCKED", call(h, SIGN.formatted(HASH_32)).get("error").asText());
    }

    @Test
    void everyFailureReasonReachesThePageUnderItsOwnName() throws Exception {
        for (SignFailure reason : SignFailure.values()) {
            NativeHost h = host(List.of(tokenCert()), _ -> fail("No dialog expected"),
                    (_, _) -> new SignOutcome.Failed(reason));
            assertEquals(reason.name(), call(h, SIGN.formatted(HASH_32)).get("error").asText());
        }
    }

    // ---- helpers ----

    private NativeHost host(List<TokenCertificate> certs, CertificateSelectionPrompt selection) {
        return host(certs, selection, NO_SIGNER);
    }

    private NativeHost host(List<TokenCertificate> certs, CertificateSelectionPrompt selection,
                            Signer signer) {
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
        }, selection, signer);
    }

    private JsonNode call(String json) throws Exception {
        return call(host, json);
    }

    private JsonNode call(NativeHost h, String json) throws Exception {
        return mapper.readTree(h.handle(json.getBytes(StandardCharsets.UTF_8)));
    }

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