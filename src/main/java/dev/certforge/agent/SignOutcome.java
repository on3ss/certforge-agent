package dev.certforge.agent;

public sealed interface SignOutcome {
    record Signed(byte[] signature) implements SignOutcome {
    }

    record Failed(SignFailure reason) implements SignOutcome {
    }
}
