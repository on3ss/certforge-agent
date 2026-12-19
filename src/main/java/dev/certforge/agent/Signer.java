package dev.certforge.agent;

import dev.certforge.agent.token.TokenCertificate;

import java.util.Optional;

public interface Signer {
    Optional<byte[]> sign(TokenCertificate selected, SigningRequest request);
}
