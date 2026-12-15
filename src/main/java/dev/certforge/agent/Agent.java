
package dev.certforge.agent;

import dev.certforge.agent.config.DefaultLibraryConfig;
import dev.certforge.agent.config.LibraryConfig;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Agent {

    private static final Logger log =
            LoggerFactory.getLogger(Agent.class);

    static void main() throws Exception {

        CertForgeTheme.initialize();

        UserPrompt prompt = new SwingPrompt();

        CertificateSelectionPrompt certificatePrompt =
                new SwingCertificateSelectionPrompt();

        LibraryConfig config = new DefaultLibraryConfig();

        Pkcs11Discovery discovery = new Pkcs11Discovery();

        // 1. Discover certificates across configured libraries.
        List<TokenCertificate> certificates =
                discoverCertificates(config, discovery);

        if (certificates.isEmpty()) {
            log.warn("No signing certificates found");
            // return;
        }

        // 2. Let the user select a certificate.
        Optional<TokenCertificate> selection =
                certificatePrompt.select(certificates);

        if (selection.isEmpty()) {
            log.info("Certificate selection cancelled");
            return;
        }

        TokenCertificate selected = selection.get();

        log.info(
                "Selected certificate: {}",
                selected.certificate().getSubjectX500Principal()
        );

        // 3. Initialize DSS using the library associated with
        //    the selected certificate.
        try (SigningToken token = new DssToken(
                new Pkcs11SignatureToken(
                        selected.library(),
                        prompt::pin,
                        (int) selected.slotId()
                ),
                () -> discovery.readPinState(selected.library(), selected.slotId())
        )) {
            roundTrip(token, prompt, selected);
        }
    }

    private static List<TokenCertificate> discoverCertificates(
            LibraryConfig config,
            Pkcs11Discovery discovery
    ) {

        List<TokenCertificate> certificates = new ArrayList<>();

        for (String library : config.libraries()) {

            Path path = Path.of(library);

            if (!Files.isRegularFile(path)) {
                log.debug("PKCS#11 library not found: {}", library);
                continue;
            }

            try {
                log.info("Discovering tokens using: {}", library);

                certificates.addAll(discovery.find(library));

            } catch (Exception e) {
                log.warn(
                        "Unable to discover certificates using PKCS#11 library: {}",
                        library,
                        e
                );
            }
        }

        return certificates;
    }

    private static void roundTrip(
            SigningToken token,
            UserPrompt prompt,
            TokenCertificate selected
    ) throws GeneralSecurityException {

        X509Certificate certificate = selected.certificate();

        if (!prompt.confirm(selected)) {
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
            log.info(
                    "{} -> valid",
                    certificate.getSubjectX500Principal()
            );
        } else {
            log.warn(
                    "{} -> INVALID",
                    certificate.getSubjectX500Principal()
            );
        }
    }
}
