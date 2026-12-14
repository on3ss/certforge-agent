package dev.certforge.agent.token;

import java.security.cert.X509Certificate;
import java.util.List;

public interface SigningToken extends AutoCloseable {
    List<X509Certificate> certificates();

    byte[] sign(byte[] hash, X509Certificate certificate);

    @Override
    void close();
}
