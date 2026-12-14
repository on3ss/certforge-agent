
package dev.certforge.agent.token;

import eu.europa.esig.dss.enumerations.DigestAlgorithm;
import eu.europa.esig.dss.model.Digest;
import eu.europa.esig.dss.token.DSSPrivateKeyEntry;
import eu.europa.esig.dss.token.SignatureTokenConnection;

import java.security.MessageDigest;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.List;

public class DssToken implements SigningToken {

    private final SignatureTokenConnection token;
    private final List<DSSPrivateKeyEntry> signingEntries;

    /**
     * Takes ownership of the connection.
     */
    public DssToken(SignatureTokenConnection token) {
        this.token = token;

        try {
            // Keep all DSS entries.
            // Signing eligibility is not determined by certificate KeyUsage alone.
            this.signingEntries = List.copyOf(token.getKeys());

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
                .filter(e -> sameCertificate(
                        e.getCertificate().getCertificate(),
                        certificate
                ))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "No signing key entry for certificate: "
                                + certificate.getSubjectX500Principal()
                ));

        return token.signDigest(
                new Digest(DigestAlgorithm.SHA256, hash),
                entry
        ).getValue();
    }

    private boolean sameCertificate(
            X509Certificate first,
            X509Certificate second
    ) {
        try {
            return MessageDigest.isEqual(
                    first.getEncoded(),
                    second.getEncoded()
            );
        } catch (CertificateEncodingException e) {
            throw new IllegalStateException(
                    "Unable to encode certificate for comparison", e
            );
        }
    }

    @Override
    public void close() {
        token.close();
    }
}
