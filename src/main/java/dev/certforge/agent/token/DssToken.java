
package dev.certforge.agent.token;

import eu.europa.esig.dss.enumerations.DigestAlgorithm;
import eu.europa.esig.dss.model.Digest;
import eu.europa.esig.dss.token.DSSPrivateKeyEntry;
import eu.europa.esig.dss.token.SignatureTokenConnection;

import javax.security.auth.login.FailedLoginException;
import java.security.MessageDigest;
import java.security.cert.CertificateEncodingException;
import java.security.cert.X509Certificate;
import java.util.*;

public class DssToken implements SigningToken {

    private final SignatureTokenConnection token;
    private final List<DSSPrivateKeyEntry> signingEntries;

    @FunctionalInterface
    public interface PinStateReader {
        PinState read() throws Exception;
    }

    private final PinStateReader pinStateReader;

    /**
     * Takes ownership of the connection.
     */
    public DssToken(SignatureTokenConnection token, PinStateReader pinStateReader) {
        this.token = token;
        this.pinStateReader = pinStateReader;

        try {
            // Keep all DSS entries.
            // Signing eligibility is not determined by certificate KeyUsage alone.
            this.signingEntries = List.copyOf(token.getKeys());

        } catch (RuntimeException e) {
            closeAfterFailure(e);

            if (containsFailedLogin(e)) {
                throw authenticationException(e);
            }
            throw e;
        }
    }

    private TokenAuthenticationException authenticationException(RuntimeException cause) {
        try {
            PinState currentState = pinStateReader.read();

            TokenAuthenticationException.Reason reason = currentState == PinState.PIN_LOCKED
                    ? TokenAuthenticationException.Reason.PIN_LOCKED
                    : TokenAuthenticationException.Reason.WRONG_PIN;

            String message = reason == TokenAuthenticationException.Reason.PIN_LOCKED ? "The token pin is locked." : "The PIN entered is incorrect.";

            return new TokenAuthenticationException(reason, message, cause);
        } catch (Exception stateReadFailure) {
            cause.addSuppressed(stateReadFailure);
            throw cause;
        }
    }

    private boolean containsFailedLogin(Throwable throwable) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());

        Throwable current = throwable;

        while (current != null && visited.add(current)) {
            if (current instanceof FailedLoginException) {
                return true;
            }

            current = current.getCause();
        }

        return false;
    }

    private void closeAfterFailure(RuntimeException originalFailure) {
        try {
            token.close();
        } catch (RuntimeException closeFailure) {
            originalFailure.addSuppressed(closeFailure);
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
