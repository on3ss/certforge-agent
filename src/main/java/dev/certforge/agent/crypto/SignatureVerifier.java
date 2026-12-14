package dev.certforge.agent.crypto;

import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;

public class SignatureVerifier {
    public boolean verify(byte[] data, byte[] signature, PublicKey publicKey) throws GeneralSecurityException {
        Signature signatureInstance = Signature.getInstance("SHA256withRSA");
        signatureInstance.initVerify(publicKey);
        signatureInstance.update(data);
        return signatureInstance.verify(signature);
    }
}
