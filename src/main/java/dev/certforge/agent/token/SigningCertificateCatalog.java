package dev.certforge.agent.token;

import java.util.List;

/** Finds certificates from configured drivers and reads their token PIN state. */
public interface SigningCertificateCatalog {
    List<TokenCertificate> findAll();

    PinState readPinState(TokenCertificate certificate) throws Exception;
}
