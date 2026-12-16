package dev.certforge.agent.token;

import java.util.List;

/** Finds certificates from configured drivers and reads their token state. */
public interface SigningCertificateCatalog {
    List<TokenCertificate> findAll();

    PinState readPinState(TokenCertificate certificate) throws Exception;

    String readTokenSerial(TokenCertificate certificate) throws Exception;
}
