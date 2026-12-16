package dev.certforge.agent;

import dev.certforge.agent.config.DefaultLibraryConfig;
import dev.certforge.agent.crypto.SignatureVerifier;
import dev.certforge.agent.token.ConfiguredCertificateCatalog;
import dev.certforge.agent.token.DssSigningTokenFactory;
import dev.certforge.agent.token.Pkcs11Discovery;
import dev.certforge.agent.ui.swing.CertForgeTheme;
import dev.certforge.agent.ui.swing.SwingCertificateSelectionPrompt;
import dev.certforge.agent.ui.swing.SwingPrompt;

/** Application composition root. */
public final class Agent {
    private Agent() { }

    static void main() throws Exception {
        CertForgeTheme.initialize();
        var prompt = new SwingPrompt();
        var discovery = new Pkcs11Discovery();
        var certificateCatalog = new ConfiguredCertificateCatalog(
                new DefaultLibraryConfig(), discovery);
        var application = new AgentApplication(
                certificateCatalog,
                new DssSigningTokenFactory(),
                new SwingCertificateSelectionPrompt(),
                prompt,
                new SignatureVerifier());
        application.run();
    }
}
