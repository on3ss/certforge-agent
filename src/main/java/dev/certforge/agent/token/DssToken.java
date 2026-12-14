package dev.certforge.agent.token;

import eu.europa.esig.dss.enumerations.DigestAlgorithm;
import eu.europa.esig.dss.enumerations.KeyUsageBit;
import eu.europa.esig.dss.model.Digest;
import eu.europa.esig.dss.token.DSSPrivateKeyEntry;
import eu.europa.esig.dss.token.SignatureTokenConnection;

import java.security.cert.X509Certificate;
import java.util.List;

public class DssToken implements SigningToken {
    private final SignatureTokenConnection token;
    private final List<DSSPrivateKeyEntry> signingEntries;

    /** Takes ownership of the connection: it is closed by close(), or here if loading fails. */
    public DssToken(SignatureTokenConnection token) {
        this.token = token;
        try {
            this.signingEntries = token.getKeys().stream()
                    .filter(e -> e.getCertificate().checkKeyUsage(KeyUsageBit.NON_REPUDIATION)
                            || e.getCertificate().checkKeyUsage(KeyUsageBit.DIGITAL_SIGNATURE))
                    .toList();
        } catch (RuntimeException e) {
            token.close();
            throw e;
        }
    }

    @Override
    public List<X509Certificate> certificates() {
        return signingEntries.stream()
                .map(e -> e.getCertificate().getCertificate())
                .toList();
    }

    @Override
    public byte[] sign(byte[] hash, X509Certificate certificate) {
        DSSPrivateKeyEntry entry = signingEntries.stream()
                .filter(e -> e.getCertificate().getCertificate().equals(certificate))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No signing key entry for certificate: " + certificate.getSubjectX500Principal()));

        return token.signDigest(new Digest(DigestAlgorithm.SHA256, hash), entry).getValue();
    }

    @Override
    public void close() {
        token.close();
    }
}
