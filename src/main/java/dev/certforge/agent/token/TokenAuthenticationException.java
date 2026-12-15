package dev.certforge.agent.token;

import java.util.Objects;

public class TokenAuthenticationException extends RuntimeException {

    public enum Reason {
        WRONG_PIN,
        PIN_LOCKED,
    }

    private final Reason reason;

    public TokenAuthenticationException(Reason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public TokenAuthenticationException(Reason reason, String message) {
        this(reason, message, null);
    }

    public Reason reason() {
        return reason;
    }
}
