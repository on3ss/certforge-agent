
package dev.certforge.agent.ui;

import dev.certforge.agent.SigningRequest;
import dev.certforge.agent.token.TokenCertificate;

import java.util.ArrayList;
import java.util.List;

public class FakePrompt implements UserPrompt {

    private final boolean confirmed;
    private final boolean finalPinAttemptConfirmed;
    private final char[] pin;

    private final List<String> errors = new ArrayList<>();

    public FakePrompt(boolean confirmed) {
        this(confirmed, true, "1234".toCharArray());
    }

    public FakePrompt(
            boolean confirmed,
            boolean finalPinAttemptConfirmed,
            char[] pin
    ) {
        this.confirmed = confirmed;
        this.finalPinAttemptConfirmed = finalPinAttemptConfirmed;
        this.pin = pin == null ? null : pin.clone();
    }

    @Override
    public char[] pin() {
        return pin == null ? null : pin.clone();
    }

    @Override
    public boolean confirm(TokenCertificate certificate, SigningRequest request) {
        return confirmed;
    }

    @Override
    public boolean confirmFinalPinAttempt(TokenCertificate certificate) {
        return finalPinAttemptConfirmed;
    }

    @Override
    public void showError(String message) {
        errors.add(message);
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }
}
