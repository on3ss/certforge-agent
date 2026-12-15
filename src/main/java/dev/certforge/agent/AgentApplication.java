package dev.certforge.agent;

import dev.certforge.agent.config.LibraryConfig;
import dev.certforge.agent.crypto.SignatureVerification;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import dev.certforge.agent.ui.UserPrompt;
import dev.certforge.agent.token.CertificateDiscovery;
import dev.certforge.agent.token.SigningToken;
import dev.certforge.agent.token.SigningTokenFactory;
import dev.certforge.agent.token.TokenCertificate;
import dev.certforge.agent.token.TokenAuthenticationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Coordinates the certificate selection and signing use case. */
public final class AgentApplication {
    private static final Logger log = LoggerFactory.getLogger(AgentApplication.class);
    private final LibraryConfig config;
    private final CertificateDiscovery discovery;
    private final SigningTokenFactory tokenFactory;
    private final CertificateSelectionPrompt certificatePrompt;
    private final UserPrompt prompt;
    private final SignatureVerification verifier;

    public AgentApplication(LibraryConfig config, CertificateDiscovery discovery,
                            SigningTokenFactory tokenFactory,
                            CertificateSelectionPrompt certificatePrompt,
                            UserPrompt prompt, SignatureVerification verifier) {
        this.config = config;
        this.discovery = discovery;
        this.tokenFactory = tokenFactory;
        this.certificatePrompt = certificatePrompt;
        this.prompt = prompt;
        this.verifier = verifier;
    }

    public void run() throws GeneralSecurityException {
        List<TokenCertificate> certificates = discoverCertificates();
        if (certificates.isEmpty()) log.warn("No signing certificates found");

        Optional<TokenCertificate> selection = certificatePrompt.select(certificates);
        if (selection.isEmpty()) {
            log.info("Certificate selection cancelled");
            return;
        }

        TokenCertificate selected = selection.get();
        log.info("Selected certificate: {}", selected.certificate().getSubjectX500Principal());
        try (SigningToken token = tokenFactory.open(selected, prompt, discovery)) {
            signRoundTrip(token, selected);
        } catch (TokenAuthenticationException e) {
            log.warn("Token authentication failed: {}", e.getMessage());
            prompt.showError(e.getMessage());
        }
    }

    private List<TokenCertificate> discoverCertificates() {
        List<TokenCertificate> certificates = new ArrayList<>();
        for (String library : config.libraries()) {
            if (!Files.isRegularFile(Path.of(library))) {
                log.debug("PKCS#11 library not found: {}", library);
                continue;
            }
            try {
                log.info("Discovering tokens using: {}", library);
                certificates.addAll(discovery.find(library));
            } catch (Exception e) {
                log.warn("Unable to discover certificates using PKCS#11 library: {}", library, e);
            }
        }
        return certificates;
    }

    private void signRoundTrip(SigningToken token, TokenCertificate selected)
            throws GeneralSecurityException {
        X509Certificate certificate = selected.certificate();
        if (!prompt.confirm(selected)) {
            log.info("Signing cancelled");
            return;
        }
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        byte[] signature = token.sign(hash, certificate);
        if (verifier.verify(data, signature, certificate.getPublicKey())) {
            log.info("{} -> valid", certificate.getSubjectX500Principal());
        } else {
            log.warn("{} -> INVALID", certificate.getSubjectX500Principal());
        }
    }
}
