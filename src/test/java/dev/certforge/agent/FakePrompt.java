package dev.certforge.agent;

import dev.certforge.agent.token.TokenCertificate;
import dev.certforge.agent.ui.UserPrompt;

import java.util.ArrayList;
import java.util.List;

final class FakePrompt implements UserPrompt {
    final boolean confirmed;
    final char[] pinValue = {'1', '2', '3', '4'};
    final List<String> errors = new ArrayList<>();
    int confirmCalls;
    boolean finalAttemptAccepted;
    boolean closePinDialog;
    Runnable onPin = () -> { };

    FakePrompt(boolean confirmed) {
        this.confirmed = confirmed;
    }

    @Override
    public char[] pin() {
        onPin.run();
        return closePinDialog ? null : pinValue.clone();
    }

    @Override
    public boolean confirm(TokenCertificate certificate, SigningRequest request) {
        confirmCalls++;
        return confirmed;
    }

    @Override
    public boolean confirmFinalPinAttempt(TokenCertificate certificate) {
        return finalAttemptAccepted;
    }

    @Override
    public void showError(String message) {
        errors.add(message);
    }
}