package dev.certforge.agent.token;

import dev.certforge.agent.config.LibraryConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConfiguredCertificateCatalogTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void scansExistingDriversSkipsMissingAndContinuesAfterDriverFailure() throws Exception {
        Path firstLibrary = Files.createFile(temporaryDirectory.resolve("first.dll"));
        Path brokenLibrary = Files.createFile(temporaryDirectory.resolve("broken.dll"));
        Path lastLibrary = Files.createFile(temporaryDirectory.resolve("last.dll"));
        String missingLibrary = temporaryDirectory.resolve("missing.dll").toString();
        TokenCertificate first = certificate(firstLibrary.toString(), 1L);
        TokenCertificate last = certificate(lastLibrary.toString(), 3L);
        LibraryConfig config = () -> List.of(
                firstLibrary.toString(), missingLibrary,
                brokenLibrary.toString(), lastLibrary.toString());
        RecordingDiscovery discovery = new RecordingDiscovery() {
            @Override
            public List<TokenCertificate> find(String library) throws Exception {
                libraries.add(library);
                if (library.equals(firstLibrary.toString())) return List.of(first);
                if (library.equals(brokenLibrary.toString())) throw new IOException("driver failed");
                if (library.equals(lastLibrary.toString())) return List.of(last);
                fail("Unexpected library was scanned: " + library);
                return List.of();
            }
        };
        ConfiguredCertificateCatalog catalog = new ConfiguredCertificateCatalog(config, discovery);

        List<TokenCertificate> found = catalog.findAll();

        assertEquals(2, found.size());
        assertSame(first, found.get(0));
        assertSame(last, found.get(1));
        assertEquals(List.of(firstLibrary.toString(), brokenLibrary.toString(), lastLibrary.toString()),
                discovery.libraries);
    }

    @Test
    void readsPinStateForTheCertificateDriverAndSlot() throws Exception {
        TokenCertificate certificate = certificate("driver.dll", 42L);
        LibraryConfig config = List::of;
        RecordingDiscovery discovery = new RecordingDiscovery() {
            @Override
            public PinState readPinState(String library, long slotId) {
                this.library = library;
                this.slotId = slotId;
                return PinState.PIN_FINAL_TRY;
            }
        };
        ConfiguredCertificateCatalog catalog = new ConfiguredCertificateCatalog(config, discovery);

        PinState state = catalog.readPinState(certificate);

        assertEquals(PinState.PIN_FINAL_TRY, state);
        assertEquals("driver.dll", discovery.library);
        assertEquals(42L, discovery.slotId);
    }

    @Test
    void readsTokenSerialForTheCertificateDriverAndSlot() throws Exception {
        TokenCertificate certificate = certificate("driver.dll", 24L);
        RecordingDiscovery discovery = new RecordingDiscovery() {
            @Override
            public String readTokenSerial(String library, long slotId) {
                this.library = library;
                this.slotId = slotId;
                return "expected-serial";
            }
        };
        ConfiguredCertificateCatalog catalog = new ConfiguredCertificateCatalog(List::of, discovery);

        String serial = catalog.readTokenSerial(certificate);

        assertEquals("expected-serial", serial);
        assertEquals("driver.dll", discovery.library);
        assertEquals(24L, discovery.slotId);
    }

    private static TokenCertificate certificate(String library, long slotId) {
        return new TokenCertificate(library, slotId, "Test token", "serial",
                "object-id", null, PinState.PIN_OK);
    }

    private static class RecordingDiscovery implements CertificateDiscovery {
        final List<String> libraries = new ArrayList<>();
        String library;
        long slotId;

        @Override
        public List<TokenCertificate> find(String library) throws Exception {
            libraries.add(library);
            return List.of();
        }

        @Override
        public PinState readPinState(String library, long slotId) {
            this.library = library;
            this.slotId = slotId;
            return PinState.PIN_OK;
        }

        @Override
        public String readTokenSerial(String library, long slotId) {
            this.library = library;
            this.slotId = slotId;
            return "serial";
        }
    }
}
