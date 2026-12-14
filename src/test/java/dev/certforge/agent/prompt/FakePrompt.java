package dev.certforge.agent.prompt;

import dev.certforge.agent.token.TokenCertificate;

public class FakePrompt implements UserPrompt {

    private final boolean confirmed;

    public FakePrompt(boolean confirmed) {
        this.confirmed = confirmed;
    }

    @Override
    public char[] pin() {
        return "1234".toCharArray();
    }

    @Override
    public boolean confirm(TokenCertificate certificate) {
        return confirmed;
    }
}