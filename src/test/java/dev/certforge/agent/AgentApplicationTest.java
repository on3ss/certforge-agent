package dev.certforge.agent;

import dev.certforge.agent.crypto.SignatureVerification;
import dev.certforge.agent.token.PinState;
import dev.certforge.agent.token.SigningCertificateCatalog;
import dev.certforge.agent.token.SigningToken;
import dev.certforge.agent.token.SigningTokenFactory;
import dev.certforge.agent.token.TokenAuthenticationException;
import dev.certforge.agent.token.TokenCertificate;
import dev.certforge.agent.ui.CertificateSelectionPrompt;
import dev.certforge.agent.ui.UserPrompt;
import org.junit.jupiter.api.Test;

import javax.security.auth.x500.X500Principal;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Principal;
import java.security.PublicKey;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AgentApplicationTest {
    private static final byte[] SIGNATURE = {3, 1, 4};
    private static final String UNVERIFIED =
            "The selected token could not be verified. Please select the certificate again.";

    @Test
    @SuppressWarnings("resource")
        // AgentApplication closes the token.
    void signsConfirmedCertificateAndVerifiesOriginalData() throws Exception {
        TestCertificate certificate = new TestCertificate();
        TokenCertificate selected = tokenCertificate(certificate);
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(true);
        FakeSigningToken token = new FakeSigningToken(SIGNATURE);
        byte[] expectedData = "hello".getBytes(StandardCharsets.UTF_8);
        byte[] expectedHash = MessageDigest.getInstance("SHA-256").digest(expectedData);
        List<byte[]> verifiedData = new ArrayList<>();

        SigningTokenFactory factory = (received, pinProvider, pinStateReader) -> {
            assertSame(selected, received);
            assertArrayEquals(prompt.pinValue, pinProvider.requestPin());
            try {
                assertEquals(PinState.PIN_OK, pinStateReader.read());
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            return token;
        };
        SignatureVerification verifier = (data, signature, publicKey) -> {
            verifiedData.add(data.clone());
            assertArrayEquals(SIGNATURE, signature);
            assertNull(publicKey);
            return true;
        };
        CertificateSelectionPrompt selection = certificates -> {
            assertEquals(List.of(selected), certificates);
            return Optional.of(selected);
        };

        new AgentApplication(catalog, factory, selection, prompt, verifier).run();

        assertEquals(1, catalog.findCalls);
        assertEquals(2, catalog.pinStateReads);
        assertEquals(2, catalog.serialReads);
        assertEquals(1, prompt.confirmCalls);
        assertEquals(0, prompt.errors.size());
        assertEquals(1, token.signCalls);
        assertArrayEquals(expectedHash, token.signedHash);
        assertSame(certificate, token.signedCertificate);
        assertTrue(token.closed);
        assertEquals(1, verifiedData.size());
        assertArrayEquals(expectedData, verifiedData.getFirst());
    }

    @Test
    void cancelledSelectionDoesNotOpenToken() throws Exception {
        FakeCatalog catalog = new FakeCatalog(List.of());
        FakePrompt prompt = new FakePrompt(true);
        CertificateSelectionPrompt selection = certificates -> {
            assertTrue(certificates.isEmpty());
            return Optional.empty();
        };

        new AgentApplication(catalog, (_, _, _) -> fail("Token must not be opened"),
                selection, prompt,
                (_, _, _) -> fail("Nothing should be verified"))
                .run();

        assertEquals(1, catalog.findCalls);
        assertEquals(0, prompt.confirmCalls);
        assertEquals(0, catalog.pinStateReads);
    }

    @Test
    void declinedConfirmationDoesNotOpenToken() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(false);

        run(catalog, prompt, selected);

        assertEquals(1, prompt.confirmCalls);
        assertEquals(0, catalog.serialReads);
    }

    @Test
    void authenticationFailureIsShownToTheUser() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(true);
        TokenAuthenticationException failure = new TokenAuthenticationException(
                TokenAuthenticationException.Reason.WRONG_PIN,
                "The PIN entered is incorrect.");

        new AgentApplication(catalog, (_, _, _) -> {
            throw failure;
        },
                _ -> Optional.of(selected), prompt,
                (_, _, _) -> fail("Nothing should be signed"))
                .run();

        assertEquals(List.of(failure.getMessage()), prompt.errors);
        assertEquals(1, prompt.confirmCalls);
    }

    @Test
    void changedTokenSerialStopsSigning() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.currentSerial = "replacement-token-serial";
        FakePrompt prompt = new FakePrompt(true);

        run(catalog, prompt, selected);

        assertEquals(1, catalog.serialReads);
        assertEquals(List.of(
                        "The token in the selected slot has changed. Please select the certificate again."),
                prompt.errors);
    }

    @Test
    void unreadableTokenSerialStopsSigning() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.serialReadFailure = new IOException("slot is unavailable");
        FakePrompt prompt = new FakePrompt(true);

        run(catalog, prompt, selected);

        assertEquals(1, catalog.serialReads);
        assertEquals(List.of(UNVERIFIED), prompt.errors);
    }

    @Test
    void lockedPinDoesNotOpenToken() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinState = PinState.PIN_LOCKED;
        FakePrompt prompt = new FakePrompt(true);

        run(catalog, prompt, selected);

        assertEquals(List.of("The token pin is locked."), prompt.errors);
    }

    @Test
    void declinedFinalAttemptDoesNotOpenToken() throws Exception {
        TokenCertificate selected = tokenCertificate(new TestCertificate());
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinState = PinState.PIN_FINAL_TRY;
        FakePrompt prompt = new FakePrompt(true);

        run(catalog, prompt, selected);

        assertEquals(List.of(), prompt.errors);
    }

    /**
     * Runs the application in a scenario where the token must never be opened.
     */
    private static void run(FakeCatalog catalog, FakePrompt prompt,
                            TokenCertificate selected) throws Exception {
        new AgentApplication(catalog, (_, _, _) -> fail("Token must not be opened"),
                _ -> Optional.of(selected), prompt,
                (_, _, _) -> fail("Nothing should be signed"))
                .run();
    }

    private static TokenCertificate tokenCertificate(X509Certificate certificate) {
        return new TokenCertificate("token.dll", 17L, "Test token", "serial",
                "object-id", certificate, PinState.PIN_OK);
    }

    private static final class FakeCatalog implements SigningCertificateCatalog {
        private final List<TokenCertificate> certificates;
        private int findCalls;
        private int pinStateReads;
        private int serialReads;
        private PinState pinState = PinState.PIN_OK;
        private String currentSerial = "serial";
        private Exception serialReadFailure;

        private FakeCatalog(List<TokenCertificate> certificates) {
            this.certificates = certificates;
        }

        @Override
        public List<TokenCertificate> findAll() {
            findCalls++;
            return certificates;
        }

        @Override
        public PinState readPinState(TokenCertificate certificate) {
            pinStateReads++;
            assertEquals("token.dll", certificate.library());
            assertEquals(17L, certificate.slotId());
            return pinState;
        }

        @Override
        public String readTokenSerial(TokenCertificate certificate) throws Exception {
            serialReads++;
            assertEquals("token.dll", certificate.library());
            assertEquals(17L, certificate.slotId());
            if (serialReadFailure != null) throw serialReadFailure;
            return currentSerial;
        }
    }

    private static final class FakePrompt implements UserPrompt {
        private final boolean confirmed;
        private final char[] pinValue = {'1', '2', '3', '4'};
        private final List<String> errors = new ArrayList<>();
        private int confirmCalls;

        private FakePrompt(boolean confirmed) {
            this.confirmed = confirmed;
        }

        @Override
        public char[] pin() {
            return pinValue.clone();
        }

        @Override
        public boolean confirm(TokenCertificate certificate, SigningRequest request) {
            confirmCalls++;
            return confirmed;
        }

        @Override
        public boolean confirmFinalPinAttempt(TokenCertificate certificate) {
            return false;
        }

        @Override
        public void showError(String message) {
            errors.add(message);
        }
    }

    private static final class FakeSigningToken implements SigningToken {
        private final byte[] signature;
        private int signCalls;
        private byte[] signedHash;
        private X509Certificate signedCertificate;
        private boolean closed;

        private FakeSigningToken(byte[] signature) {
            this.signature = signature.clone();
        }

        @Override
        public List<X509Certificate> certificates() {
            return List.of();
        }

        @Override
        public byte[] sign(byte[] hash, X509Certificate certificate) {
            signCalls++;
            signedHash = hash.clone();
            signedCertificate = certificate;
            return signature.clone();
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private static final class TestCertificate extends X509Certificate {
        private final X500Principal principal = new X500Principal("CN=Unit Test Signer");

        @Override
        public void checkValidity() {
        }

        @Override
        public void checkValidity(Date date) {
        }

        @Override
        public int getVersion() {
            return 3;
        }

        @Override
        public BigInteger getSerialNumber() {
            return BigInteger.ONE;
        }

        @Override
        @Deprecated
        public Principal getIssuerDN() {
            return principal;
        }

        @Override
        @Deprecated
        public Principal getSubjectDN() {
            return principal;
        }

        @Override
        public X500Principal getIssuerX500Principal() {
            return principal;
        }

        @Override
        public X500Principal getSubjectX500Principal() {
            return principal;
        }

        @Override
        public Date getNotBefore() {
            return new Date(0);
        }

        @Override
        public Date getNotAfter() {
            return new Date(Long.MAX_VALUE);
        }

        @Override
        public byte[] getTBSCertificate() {
            return new byte[0];
        }

        @Override
        public byte[] getSignature() {
            return new byte[0];
        }

        @Override
        public String getSigAlgName() {
            return "none";
        }

        @Override
        public String getSigAlgOID() {
            return "0.0";
        }

        @Override
        public byte[] getSigAlgParams() {
            return null;
        }

        @Override
        public boolean[] getIssuerUniqueID() {
            return null;
        }

        @Override
        public boolean[] getSubjectUniqueID() {
            return null;
        }

        @Override
        public boolean[] getKeyUsage() {
            return null;
        }

        @Override
        public int getBasicConstraints() {
            return -1;
        }

        @Override
        public boolean hasUnsupportedCriticalExtension() {
            return false;
        }

        @Override
        public Set<String> getCriticalExtensionOIDs() {
            return Set.of();
        }

        @Override
        public Set<String> getNonCriticalExtensionOIDs() {
            return Set.of();
        }

        @Override
        public byte[] getExtensionValue(String oid) {
            return null;
        }

        @Override
        public byte[] getEncoded() {
            return new byte[0];
        }

        @Override
        public void verify(PublicKey key) {
        }

        @Override
        public void verify(PublicKey key, String sigProvider) {
        }

        @Override
        public String toString() {
            return principal.toString();
        }

        @Override
        public PublicKey getPublicKey() {
            return null;
        }
    }
}