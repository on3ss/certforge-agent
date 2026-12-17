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
    private final SigningTokenFactory tokenFactory;
    private final CertificateSelectionPrompt certificatePrompt;
    private final UserPrompt prompt;
    private final SignatureVerification verifier;

    public AgentApplication(SigningCertificateCatalog certificateCatalog,
                            SigningTokenFactory tokenFactory,
                            CertificateSelectionPrompt certificatePrompt,
                            UserPrompt prompt, SignatureVerification verifier) {
        this.certificateCatalog = certificateCatalog;
        this.tokenFactory = tokenFactory;
        this.certificatePrompt = certificatePrompt;
        this.prompt = prompt;
        this.verifier = verifier;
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
        if (!prompt.confirm(selected)) {
            log.info("Signing cancelled");
            return;
        }
        // Both checks happen before the PIN can reach the token.
        if (!isSelectedTokenCurrent(selected)) return;
        if (!isPinAttemptAllowed(selected)) return;
        PinStateReader pinStateReader = () -> certificateCatalog.readPinState(selected);
        try (SigningToken token = tokenFactory.open(
                selected, prompt::pin, pinStateReader)) {
            signRoundTrip(token, selected);
        } catch (TokenAuthenticationException e) {
            log.warn("Token authentication failed: {}", e.getMessage());
            prompt.showError(e.getMessage());
        }
    }

    private void signRoundTrip(SigningToken token, TokenCertificate selected)
            throws GeneralSecurityException {
        X509Certificate certificate = selected.certificate();
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        if (!isSelectedTokenCurrent(selected)) return;

        byte[] signature = token.sign(hash, certificate);
        if (verifier.verify(data, signature, certificate.getPublicKey())) {
            log.info("{} -> valid", certificate.getSubjectX500Principal());
        } else {
            log.warn("{} -> INVALID", certificate.getSubjectX500Principal());
        }
    }

    private boolean isSelectedTokenCurrent(TokenCertificate selected) {
        String discoveredSerial = selected.tokenSerial();
        if (discoveredSerial == null || discoveredSerial.isBlank()) {
            log.warn("Selected token has no serial number; refusing to sign");
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return false;
        }

        try {
            String currentSerial = certificateCatalog.readTokenSerial(selected);
            if (!discoveredSerial.equals(currentSerial)) {
                log.warn("Token serial changed since certificate discovery; refusing to sign");
                prompt.showError("The token in the selected slot has changed. Please select the certificate again.");
                return false;
            }
            return true;
        } catch (Exception e) {
            log.warn("Unable to verify the selected token before signing", e);
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return false;
        }
    }

    private boolean isPinAttemptAllowed(TokenCertificate selected) {
        try {
            PinState pinState = certificateCatalog.readPinState(selected);
            if (pinState == PinState.PIN_LOCKED) {
                prompt.showError("The token pin is locked.");
                return false;
            }
            if (pinState == PinState.PIN_FINAL_TRY) {
                return prompt.confirmFinalPinAttempt(selected);
            }
            return true;
        } catch (Exception e) {
            log.warn("Unable to read the PIN state", e);
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return false;
        }
    }
}
