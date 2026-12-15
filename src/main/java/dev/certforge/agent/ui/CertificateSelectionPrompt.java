package dev.certforge.agent.ui;

import dev.certforge.agent.token.TokenCertificate;

import java.util.List;
import java.util.Optional;

public interface CertificateSelectionPrompt {
    Optional<TokenCertificate> select(List<TokenCertificate> certificates);
}
