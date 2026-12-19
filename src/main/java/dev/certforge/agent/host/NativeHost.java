package dev.certforge.agent.host;

import dev.certforge.agent.token.SigningCertificateCatalog;
import dev.certforge.agent.token.TokenCertificate;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

public final class NativeHost {
    private static final Logger log = LoggerFactory.getLogger(NativeHost.class);

    private static final String AGENT_VERSION = "1.0";
    private static final int PROTOCOL_VERSION = 1;

    private final SigningCertificateCatalog catalog;
    private final CertificateSelectionPrompt prompt;

    private static final ObjectMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public NativeHost(SigningCertificateCatalog catalog, CertificateSelectionPrompt prompt) {
        this.catalog = catalog;
        this.prompt = prompt;
    }

    static void main(String[] args) throws IOException {
        InputStream in = System.in;
        OutputStream out = System.out;
        System.setOut(System.err);   // anything that prints to "stdout" now goes to stderr
        // TODO: wire in 3f
//        new NativeHost().run(in, out);
    }

    byte[] handle(byte[] message) {
        Request request;
        try {
            request = mapper.readValue(message, Request.class);
        } catch (JacksonException e) {
            return error(null, "BAD_REQUEST");
        }

        if (request == null || request.command() == null) {
            return error(request == null ? null : request.id(), "BAD_REQUEST");
        }

        return switch (request.command()) {
            case "status" ->
                    mapper.writeValueAsBytes(new StatusResponse(request.id(), true, AGENT_VERSION, PROTOCOL_VERSION));
            case "getSigningCertificate" -> getSigningCertificate(request);
            default -> error(request.id(), "UNKNOWN_COMMAND");
        };
    }

    private byte[] error(String id, String code) {
        return mapper.writeValueAsBytes(new ErrorResponse(id, false, code));
    }

    void run(InputStream in, OutputStream out) throws IOException {
        Optional<byte[]> request;
        while ((request = MessageFraming.read(in)).isPresent()) {
            MessageFraming.write(out, handle(request.get()));
        }
    }

    private byte[] getSigningCertificate(Request request) {
        if (request.origin() == null || request.origin().isBlank()) {
            return error(request.id(), "BAD_REQUEST");
        }
        try {
            List<TokenCertificate> certificates = catalog.findAll();
            if (certificates.isEmpty()) return error(request.id(), "NO_CERTIFICATE");

            Optional<TokenCertificate> selection = prompt.select(certificates);
            if (selection.isEmpty()) return error(request.id(), "USER_CANCELLED");

            String der = Base64.getEncoder()
                    .encodeToString(selection.get().certificate().getEncoded());
            return mapper.writeValueAsBytes(
                    new CertificateResponse(request.id(), true, der, List.of("SHA-256")));
        } catch (Exception e) {
            log.warn("getSigningCertificate failed", e);
            return error(request.id(), "INTERNAL_ERROR");
        }
    }
}
