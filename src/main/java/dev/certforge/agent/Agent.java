package dev.certforge.agent;

import dev.certforge.agent.crypto.SignatureVerifier;
import dev.certforge.agent.prompt.FakePrompt;
import dev.certforge.agent.prompt.UserPrompt;
import dev.certforge.agent.token.DssToken;
import dev.certforge.agent.token.SigningToken;
import eu.europa.esig.dss.token.Pkcs11SignatureToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;

public class Agent {
    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    static void main() throws GeneralSecurityException {
        UserPrompt prompt = new FakePrompt(true);
        // USB token (SoftHSM for now)
        try (SigningToken token = new DssToken(
                new Pkcs11SignatureToken(library(), prompt::pin, 1351120024))) {
            roundTrip(token, prompt);
        }
    }

    private static void roundTrip(SigningToken token, UserPrompt prompt) throws GeneralSecurityException {
        if (!prompt.confirm("Sign the document?")) {
            log.info("Signing cancelled");
            return;
        }
        X509Certificate certificate = token.certificates().getFirst();
        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest(data);
        byte[] signature = token.sign(hash, certificate);

        boolean valid = new SignatureVerifier().verify(data, signature, certificate.getPublicKey());
        if (valid) {
            log.info("{} -> valid", certificate.getSubjectX500Principal());
        } else {
            log.warn("{} -> INVALID", certificate.getSubjectX500Principal());
        }
    }

    private static String library() {
        return "E:/SoftHSM2/lib/softhsm2-x64.dll";
    }
}
