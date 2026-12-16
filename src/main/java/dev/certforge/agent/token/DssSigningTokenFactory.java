package dev.certforge.agent.token;

import eu.europa.esig.dss.token.Pkcs11SignatureToken;

/** Creates DSS-backed token connections for the selected certificate. */
public class DssSigningTokenFactory implements SigningTokenFactory {
    @Override
    public SigningToken open(TokenCertificate certificate, PinProvider pinProvider,
                             PinStateReader pinStateReader) {
        var connection = new Pkcs11SignatureToken(
                certificate.library(), pinProvider::requestPin,
                (int) certificate.slotId());
        return new DssToken(connection, pinStateReader);
    }
}
