package dev.certforge.agent;


import dev.certforge.agent.token.*;
import dev.certforge.agent.ui.UserPrompt;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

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
            return failed(SignFailure.USER_CANCELLED);
        }
        // Both checks happen before the PIN can reach the token.
        Optional<SignFailure> problem = checkTokenCurrent(selected);
        if (problem.isEmpty()) problem = checkPinAttempt(selected);
        if (problem.isPresent()) return failed(problem.get());

        AtomicBoolean pinCancelled = new AtomicBoolean();
        PinProvider pins = () -> {
            char[] pin = prompt.pin();
            if (pin == null) {                       // dialog closed: never send null to the driver
                pinCancelled.set(true);
                throw new IllegalStateException("PIN entry cancelled");
            }
            return pin;
        };
        PinStateReader pinStateReader = () -> certificateCatalog.readPinState(selected);

        try (SigningToken token = tokenFactory.open(selected, pins, pinStateReader)) {
            problem = checkTokenCurrent(selected);   // the PIN dialog can sit open for a while
            if (problem.isPresent()) return failed(problem.get());
            return new SignOutcome.Signed(token.sign(request.digest(), selected.certificate()));
        } catch (TokenAuthenticationException e) {
            if (pinCancelled.get()) return failed(SignFailure.USER_CANCELLED);
            log.warn("Token authentication failed: {}", e.getMessage());
            prompt.showError(e.getMessage());
            return failed(switch (e.reason()) {
                case WRONG_PIN -> SignFailure.WRONG_PIN;
                case PIN_LOCKED -> SignFailure.PIN_LOCKED;
            });
        } catch (RuntimeException e) {
            if (pinCancelled.get()) return failed(SignFailure.USER_CANCELLED);
            throw e;                                 // unexpected: the host reports INTERNAL_ERROR
        }
    }

    private static SignOutcome failed(SignFailure reason) {
        return new SignOutcome.Failed(reason);
    }

    private Optional<SignFailure> checkTokenCurrent(TokenCertificate selected) {
        String discoveredSerial = selected.tokenSerial();
        if (discoveredSerial == null || discoveredSerial.isBlank()) {
            log.warn("Selected token has no serial number; refusing to sign");
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return Optional.of(SignFailure.TOKEN_UNAVAILABLE);
        }
        try {
            String currentSerial = certificateCatalog.readTokenSerial(selected);
            if (!discoveredSerial.equals(currentSerial)) {
                log.warn("Token serial changed since certificate discovery; refusing to sign");
                prompt.showError("The token in the selected slot has changed. Please select the certificate again.");
                return Optional.of(SignFailure.TOKEN_CHANGED);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Unable to verify the selected token before signing", e);
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return Optional.of(SignFailure.TOKEN_UNAVAILABLE);
        }
    }

    private Optional<SignFailure> checkPinAttempt(TokenCertificate selected) {
        try {
            PinState pinState = certificateCatalog.readPinState(selected);
            if (pinState == PinState.PIN_LOCKED) {
                prompt.showError("The token pin is locked.");
                return Optional.of(SignFailure.PIN_LOCKED);
            }
            if (pinState == PinState.PIN_FINAL_TRY && !prompt.confirmFinalPinAttempt(selected)) {
                return Optional.of(SignFailure.USER_CANCELLED);
            }
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Unable to read the PIN state", e);
            prompt.showError("The selected token could not be verified. Please select the certificate again.");
            return Optional.of(SignFailure.TOKEN_UNAVAILABLE);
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
