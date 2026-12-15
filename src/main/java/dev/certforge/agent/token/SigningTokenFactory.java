package dev.certforge.agent.token;

import dev.certforge.agent.ui.UserPrompt;

@FunctionalInterface
public interface SigningTokenFactory {
    SigningToken open(TokenCertificate certificate, UserPrompt prompt,
                      CertificateDiscovery discovery);
}
