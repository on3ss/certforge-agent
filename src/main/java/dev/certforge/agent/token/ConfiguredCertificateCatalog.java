package dev.certforge.agent.token;

import dev.certforge.agent.config.LibraryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Resolves configured PKCS#11 drivers and collects their signing certificates. */
public final class ConfiguredCertificateCatalog implements SigningCertificateCatalog {
    private static final Logger log = LoggerFactory.getLogger(ConfiguredCertificateCatalog.class);

    private final LibraryConfig config;
    private final CertificateDiscovery discovery;

    public ConfiguredCertificateCatalog(LibraryConfig config, CertificateDiscovery discovery) {
        this.config = config;
        this.discovery = discovery;
    }

    @Override
    public List<TokenCertificate> findAll() {
        List<TokenCertificate> certificates = new ArrayList<>();
        for (String library : config.libraries()) {
            if (!Files.isRegularFile(Path.of(library))) {
                log.debug("PKCS#11 library not found: {}", library);
                continue;
            }
            try {
                log.info("Discovering tokens using: {}", library);
                certificates.addAll(discovery.find(library));
            } catch (Exception e) {
                log.warn("Unable to discover certificates using PKCS#11 library: {}", library, e);
            }
        }
        return certificates;
    }

    @Override
    public PinState readPinState(TokenCertificate certificate) throws Exception {
        return discovery.readPinState(certificate.library(), certificate.slotId());
    }

    @Override
    public String readTokenSerial(TokenCertificate certificate) throws Exception {
        return discovery.readTokenSerial(certificate.library(), certificate.slotId());
    }
}
