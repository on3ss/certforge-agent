package dev.certforge.agent.token;

/** Reads the current PIN state for an open token. */
@FunctionalInterface
public interface PinStateReader {
    PinState read() throws Exception;
}
