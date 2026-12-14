package dev.certforge.agent.prompt;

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
    public boolean confirm(String message) {
        return this.confirmed;
    }
}
