package dev.certforge.agent;

import dev.certforge.agent.token.TokenCertificate;

public interface Signer {
    SignOutcome sign(TokenCertificate selected, SigningRequest request);
}
