package dev.certforge.agent;

import dev.certforge.agent.crypto.SignatureVerification;
import dev.certforge.agent.token.*;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import dev.certforge.agent.ui.UserPrompt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Optional;

/**
 * Coordinates the certificate selection and signing use case.
 */
public final class AgentApplication {
    private static final Logger log = LoggerFactory.getLogger(AgentApplication.class);
    private final SigningCertificateCatalog certificateCatalog;
    private final CertificateSelectionPrompt certificatePrompt;
    private final SignatureVerification verifier;
    private final SigningService signingService;

    public AgentApplication(SigningCertificateCatalog certificateCatalog,
                            SigningTokenFactory tokenFactory,
                            CertificateSelectionPrompt certificatePrompt,
                            UserPrompt prompt,
                            SignatureVerification verifier
    ) {
        this.certificateCatalog = certificateCatalog;
        this.certificatePrompt = certificatePrompt;
        this.verifier = verifier;
        this.signingService = new SigningService(certificateCatalog, tokenFactory, prompt);
    }

    public void run() throws GeneralSecurityException {
        List<TokenCertificate> certificates = certificateCatalog.findAll();
        if (certificates.isEmpty()) log.warn("No signing certificates found");

        Optional<TokenCertificate> selection = certificatePrompt.select(certificates);
        if (selection.isEmpty()) {
            log.info("Certificate selection cancelled");
            return;
        }

        TokenCertificate selected = selection.get();
        log.info("Selected certificate: {}", selected.certificate().getSubjectX500Principal());
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);

        SigningRequest request = new SigningRequest("Local demo", "hello.txt", hash);
        X509Certificate certificate = selected.certificate();

        switch (signingService.sign(selected, request)) {
            case SignOutcome.Signed s -> {
                if (verifier.verify(data, s.signature(), certificate.getPublicKey())) {
                    log.info("{} -> valid", certificate.getSubjectX500Principal());
                } else {
                    log.warn("{} -> INVALID", certificate.getSubjectX500Principal());
                }
            }
            case SignOutcome.Failed f -> log.warn("Signing stopped: {}", f.reason());
        }
    }
}
