package dev.certforge.agent.crypto;

import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;

public class SignatureVerifier implements SignatureVerification {
    @Override
    public boolean verify(byte[] data, byte[] signature, PublicKey publicKey) throws GeneralSecurityException {
        String publicKeyAlgorithm = publicKey.getAlgorithm();
        String signatureAlgorithm = "SHA256withRSA";
        if (publicKeyAlgorithm.equals("EC")) {
            signatureAlgorithm = "SHA256withECDSA";
        }
        Signature signatureInstance = Signature.getInstance(signatureAlgorithm);
        signatureInstance.initVerify(publicKey);
        signatureInstance.update(data);
        return signatureInstance.verify(signature);
    }
}
