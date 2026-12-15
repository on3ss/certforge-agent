package dev.certforge.agent.crypto;

import java.security.GeneralSecurityException;
import java.security.PublicKey;

/** Verifies a signature against its original data and public key. */
@FunctionalInterface
public interface SignatureVerification {
    boolean verify(byte[] data, byte[] signature, PublicKey publicKey)
            throws GeneralSecurityException;
}
