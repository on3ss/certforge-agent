package dev.certforge.agent;


import dev.certforge.agent.token.*;
import dev.certforge.agent.ui.UserPrompt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public final class SigningService implements Signer {
    private static final Logger log = LoggerFactory.getLogger(SigningService.class);
    private final SigningCertificateCatalog certificateCatalog;
    private final SigningTokenFactory tokenFactory;
    private final UserPrompt prompt;

    public SigningService(SigningCertificateCatalog certificateCatalog, SigningTokenFactory tokenFactory, UserPrompt prompt) {
        this.certificateCatalog = certificateCatalog;
        this.tokenFactory = tokenFactory;
        this.prompt = prompt;
    }

    @Override
    public SignOutcome sign(TokenCertificate selected, SigningRequest request) {
        if (!prompt.confirm(selected, request)) {
            log.info("Signing cancelled");
            return new SignOutcome.Failed(SignFailure.USER_CANCELLED);
        }
        // Both checks happen before the PIN can reach the token.
        if (!isSelectedTokenCurrent(selected)) return new SignOutcome.Failed(SignFailure.TOKEN_CHANGED);
        if (!isPinAttemptAllowed(selected)) return new SignOutcome.Failed(SignFailure.PIN_LOCKED);
        PinStateReader pinStateReader = () -> certificateCatalog.readPinState(selected);
        try (SigningToken token = tokenFactory.open(
                selected, prompt::pin, pinStateReader)) {
            if (!isSelectedTokenCurrent(selected)) return new SignOutcome.Failed(SignFailure.TOKEN_CHANGED);
            byte[] signature = token.sign(request.digest(), selected.certificate());
            return new SignOutcome.Signed(signature);
        } catch (TokenAuthenticationException e) {
            log.warn("Token authentication failed: {}", e.getMessage());
            prompt.showError(e.getMessage());
            return new SignOutcome.Failed(SignFailure.WRONG_PIN);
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
