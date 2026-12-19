package dev.certforge.agent;

import dev.certforge.agent.token.SigningToken;

import java.security.cert.X509Certificate;
import java.util.List;

final class FakeSigningToken implements SigningToken {
    private final byte[] signature;
    int signCalls;
    byte[] signedHash;
    X509Certificate signedCertificate;
    boolean closed;

    FakeSigningToken(byte[] signature) {
        this.signature = signature.clone();
    }

    @Override
    public List<X509Certificate> certificates() {
        return List.of();
    }

    @Override
    public byte[] sign(byte[] hash, X509Certificate certificate) {
        signCalls++;
        signedHash = hash.clone();
        signedCertificate = certificate;
        return signature.clone();
    }

    @Override
    public void close() {
        closed = true;
    }
}