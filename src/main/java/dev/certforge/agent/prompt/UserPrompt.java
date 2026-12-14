package dev.certforge.agent.prompt;

public interface UserPrompt {
    public char[] pin();

    public boolean confirm(String message);
}
