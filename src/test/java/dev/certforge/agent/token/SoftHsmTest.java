package dev.certforge.agent.token;

import dev.certforge.agent.crypto.SignatureVerifier;
import eu.europa.esig.dss.token.Pkcs11SignatureToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Needs the SoftHSM2 token: run scripts\setup-softhsm.ps1 and `. .\.dev\env.ps1`. Skipped otherwise. */
class SoftHsmTest {

    private final Pkcs11Discovery discovery = new Pkcs11Discovery();
    private String library;
    private String pin;
    private TokenCertificate dev;

    @BeforeEach
    void locateDevToken() throws Exception {
        String libraries = System.getenv("CERTFORGE_PKCS11_LIBS");
        pin = System.getenv("CERTFORGE_TEST_PIN");
        assumeTrue(libraries != null && pin != null, "SoftHSM2 environment not loaded");

        library = libraries.split(";")[0].trim();
        dev = discovery.find(library).stream()
                .filter(c -> c.certificate().getSubjectX500Principal().getName().contains("CertForge Test User"))
                .findFirst()
                .orElse(null);
        assumeTrue(dev != null, "Dev certificate not found; run scripts\\setup-softhsm.ps1");
    }

    private DssToken open(char[] pinChars) {
        return new DssToken(
                new Pkcs11SignatureToken(library, () -> pinChars, Math.toIntExact(dev.slotId())),
                () -> discovery.readPinState(library, dev.slotId()));
    }

    @Test
    void discoversDevCertificateWithoutPin() {
        assertNotEquals(PinState.PIN_LOCKED, dev.pinState());
    }

    @Test
    void correctPinSignsAndVerifies() throws Exception {
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);

        try (DssToken token = open(pin.toCharArray())) {
            byte[] signature = token.sign(hash, dev.certificate());
            assertTrue(new SignatureVerifier().verify(data, signature, dev.certificate().getPublicKey()));
        }
    }

    @Test
    void wrongPinIsReportedAsWrongPin() {
        var failure = assertThrows(TokenAuthenticationException.class, () -> open("0000".toCharArray()));
        assertEquals(TokenAuthenticationException.Reason.WRONG_PIN, failure.reason());
    }
}