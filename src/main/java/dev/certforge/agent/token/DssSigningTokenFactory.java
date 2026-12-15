package dev.certforge.agent.token;

import dev.certforge.agent.ui.UserPrompt;
import eu.europa.esig.dss.token.Pkcs11SignatureToken;

/** Creates DSS-backed token connections for the selected certificate. */
public class DssSigningTokenFactory implements SigningTokenFactory {
    @Override
    public SigningToken open(TokenCertificate certificate, UserPrompt prompt,
                             CertificateDiscovery discovery) {
        var connection = new Pkcs11SignatureToken(
                certificate.library(), prompt::pin, (int) certificate.slotId());
        return new DssToken(connection,
                () -> discovery.readPinState(certificate.library(), certificate.slotId()));
    }
}
