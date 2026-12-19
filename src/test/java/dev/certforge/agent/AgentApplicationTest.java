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
}