package dev.certforge.agent.token;

import java.util.List;

/** Finds signing certificates and reads associated token state. */
public interface CertificateDiscovery {
    List<TokenCertificate> find(String library) throws Exception;

    PinState readPinState(String library, long slotId) throws Exception;

    String readTokenSerial(String library, long slotId) throws Exception;
}
