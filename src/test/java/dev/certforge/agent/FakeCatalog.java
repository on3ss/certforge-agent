package dev.certforge.agent;

import dev.certforge.agent.token.PinState;
import dev.certforge.agent.token.SigningCertificateCatalog;
import dev.certforge.agent.token.TokenCertificate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class FakeCatalog implements SigningCertificateCatalog {
    final List<TokenCertificate> certificates;
    int findCalls;
    int pinStateReads;
    int serialReads;
    PinState pinState = PinState.PIN_OK;
    String currentSerial = "serial";
    Exception serialReadFailure;
    RuntimeException pinStateFailure;

    FakeCatalog(List<TokenCertificate> certificates) {
        this.certificates = certificates;
    }

    @Override
    public List<TokenCertificate> findAll() {
        findCalls++;
        return certificates;
    }

    @Override
    public PinState readPinState(TokenCertificate certificate) {
        pinStateReads++;
        if (pinStateFailure != null) throw pinStateFailure;   // this line
        assertEquals("token.dll", certificate.library());
        assertEquals(17L, certificate.slotId());
        return pinState;
    }

    @Override
    public String readTokenSerial(TokenCertificate certificate) throws Exception {
        serialReads++;
        assertEquals("token.dll", certificate.library());
        assertEquals(17L, certificate.slotId());
        if (serialReadFailure != null) throw serialReadFailure;
        return currentSerial;
    }
}
