package dev.certforge.agent.token;

/** Supplies a PIN when a token requests authentication. */
@FunctionalInterface
public interface PinProvider {
    char[] requestPin();
}
