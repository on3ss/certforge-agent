package dev.certforge.agent.host;

import dev.certforge.agent.SignOutcome;
import dev.certforge.agent.Signer;
import dev.certforge.agent.SigningRequest;
import dev.certforge.agent.SigningService;
import dev.certforge.agent.config.DefaultLibraryConfig;
import dev.certforge.agent.token.*;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import dev.certforge.agent.ui.swing.CertForgeTheme;
import dev.certforge.agent.ui.swing.SwingCertificateSelectionPrompt;
import dev.certforge.agent.ui.swing.SwingPrompt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.*;

public final class NativeHost {
    private static final Logger log = LoggerFactory.getLogger(NativeHost.class);

    private static final String AGENT_VERSION = "1.0";
    private static final int PROTOCOL_VERSION = 1;

    private final SigningCertificateCatalog catalog;
    private final CertificateSelectionPrompt prompt;
    private final Signer signer;

    private static final ObjectMapper mapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    public NativeHost(SigningCertificateCatalog catalog, CertificateSelectionPrompt prompt, Signer signer) {
        this.catalog = catalog;
        this.prompt = prompt;
        this.signer = signer;
    }

    static void main(String[] args) throws Exception {
        InputStream in = System.in;
        OutputStream out = System.out;
        System.setOut(System.err);

        CertForgeTheme.initialize();
        var prompt = new SwingPrompt();
        var catalog = new ConfiguredCertificateCatalog(new DefaultLibraryConfig(), new Pkcs11Discovery());
        var signer = new SigningService(catalog, new DssSigningTokenFactory(), prompt);
        new NativeHost(catalog, new SwingCertificateSelectionPrompt(), signer).run(in, out);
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
            case "sign" -> sign(request);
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

    private static byte[] decodeBase64(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Base64.getDecoder().decode(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private byte[] sign(Request request) {
        String id = request.id();

        if (request.origin() == null || request.origin().isBlank()
                || request.documentName() == null || request.documentName().isBlank()
                || request.documentName().length() > 255
                || !"SHA-256".equals(request.hashFunction())) {
            return error(id, "BAD_REQUEST");
        }
        byte[] digest = decodeBase64(request.hash());
        byte[] wanted = decodeBase64(request.certificate());
        if (digest == null || digest.length != 32 || wanted == null) {
            return error(id, "BAD_REQUEST");
        }

        try {
            TokenCertificate match = null;
            for (TokenCertificate candidate : catalog.findAll()) {
                if (Arrays.equals(candidate.certificate().getEncoded(), wanted)) {
                    match = candidate;
                    break;
                }
            }
            if (match == null) return error(id, "CERTIFICATE_NOT_FOUND");

            return switch (signer.sign(match, new SigningRequest(request.origin(), request.documentName(), digest))) {
                case SignOutcome.Signed s -> mapper.writeValueAsBytes(
                        new SignResponse(id, true, Base64.getEncoder().encodeToString(s.signature())));
                case SignOutcome.Failed f -> error(id, f.reason().name());
            };
        } catch (Exception e) {
            log.warn("sign failed", e);
            return error(id, "INTERNAL_ERROR");
        }
    }
}
