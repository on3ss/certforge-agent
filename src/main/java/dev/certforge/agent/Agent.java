
package dev.certforge.agent;

import dev.certforge.agent.crypto.SignatureVerifier;
import dev.certforge.agent.prompt.CertificateSelectionPrompt;
import dev.certforge.agent.prompt.UserPrompt;
import dev.certforge.agent.token.DssToken;
import dev.certforge.agent.token.Pkcs11Discovery;
import dev.certforge.agent.token.SigningToken;
import dev.certforge.agent.token.TokenCertificate;

import dev.certforge.agent.ui.swing.CertForgeTheme;
import dev.certforge.agent.ui.swing.SwingCertificateSelectionPrompt;
import dev.certforge.agent.ui.swing.SwingPrompt;
import eu.europa.esig.dss.token.Pkcs11SignatureToken;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Optional;

public class Agent {

    private static final Logger log = LoggerFactory.getLogger(Agent.class);

    static void main() throws Exception {
        CertForgeTheme.initialize();

        UserPrompt prompt = new SwingPrompt();

        CertificateSelectionPrompt certificatePrompt =
                new SwingCertificateSelectionPrompt();

        String library = library();

        // 1. Discover certificates.
        Pkcs11Discovery discovery = new Pkcs11Discovery();

        List<TokenCertificate> certificates = discovery.find(library);

        if (certificates.isEmpty()) {
            log.warn("No signing certificates found");
            return;
        }

        // 2. Let the user select a certificate.
        Optional<TokenCertificate> selection =
                certificatePrompt.select(certificates);

        if (selection.isEmpty()) {
            log.info("Certificate selection cancelled");
            return;
        }

        TokenCertificate selected = selection.get();

        log.info("Selected certificate: {}",
                selected.certificate().getSubjectX500Principal());

        // 3. Initialize DSS with the selected token.
        try (SigningToken token = new DssToken(
                new Pkcs11SignatureToken(
                        library,
                        prompt::pin,
                        (int) selected.slotId()
                )
        )) {

            roundTrip(token, prompt, selected.certificate());
        }
    }

    private static void roundTrip(
            SigningToken token,
            UserPrompt prompt,
            X509Certificate certificate
    ) throws GeneralSecurityException {

        if (!prompt.confirm("Sign using:\n" +
                certificate.getSubjectX500Principal())) {
            log.info("Signing cancelled");
            return;
        }

        byte[] data = "hello".getBytes(StandardCharsets.UTF_8);

        byte[] hash = MessageDigest
                .getInstance("SHA-256")
                .digest(data);

        byte[] signature = token.sign(hash, certificate);

        boolean valid = new SignatureVerifier().verify(
                data,
                signature,
                certificate.getPublicKey()
        );

        if (valid) {
            log.info("{} -> valid",
                    certificate.getSubjectX500Principal());
        } else {
            log.warn("{} -> INVALID",
                    certificate.getSubjectX500Principal());
        }
    }

    private static String library() {
        return "D:/SoftHSM2/lib/softhsm2-x64.dll";
    }
}
