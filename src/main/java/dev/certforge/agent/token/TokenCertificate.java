package dev.certforge.agent.token;

import java.security.cert.X509Certificate;

public record TokenCertificate(
        String library,
        long slotId,
        String tokenLabel,
        String tokenSerial,
        String objectId,
        X509Certificate certificate,
        PinState pinState
) {
}
