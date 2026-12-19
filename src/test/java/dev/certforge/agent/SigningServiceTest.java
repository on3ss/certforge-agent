package dev.certforge.agent;

import dev.certforge.agent.token.PinState;
import dev.certforge.agent.token.SigningTokenFactory;
import dev.certforge.agent.token.TokenAuthenticationException;
import dev.certforge.agent.token.TokenAuthenticationException.Reason;
import dev.certforge.agent.token.TokenCertificate;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SigningServiceTest {
    private static final byte[] SIGNATURE = {3, 1, 4};
    private static final SigningTokenFactory NEVER_OPENED =
            (_, _, _) -> fail("Token must not be opened");

    // ---- success ----

    @Test
    @SuppressWarnings("resource") // SigningService closes the token.
    void signsTheApprovedDigestAndClosesTheToken() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(true);
        FakeSigningToken token = new FakeSigningToken(SIGNATURE);
        byte[] digest = new byte[32];
        digest[0] = 7;

        SignOutcome outcome = service(catalog, opening(token, prompt), prompt)
                .sign(selected, new SigningRequest("https://app.example.com", "contract.pdf", digest));

        assertSigned(SIGNATURE, outcome);
        assertEquals(1, token.signCalls);
        assertArrayEquals(digest, token.signedHash);
        assertSame(selected.certificate(), token.signedCertificate);
        assertTrue(token.closed);
        assertEquals(2, catalog.serialReads);          // before the PIN and before signing
        assertTrue(prompt.errors.isEmpty());
    }

    @Test
    @SuppressWarnings("resource")
    void acceptedFinalAttemptStillSigns() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinState = PinState.PIN_FINAL_TRY;
        FakePrompt prompt = new FakePrompt(true);
        prompt.finalAttemptAccepted = true;
        FakeSigningToken token = new FakeSigningToken(SIGNATURE);

        SignOutcome outcome = service(catalog, opening(token, prompt), prompt)
                .sign(selected, request());

        assertSigned(SIGNATURE, outcome);
    }

    // ---- stopped before the PIN ----

    @Test
    void declinedConfirmationIsCancellation() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(false);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.USER_CANCELLED, outcome);
        assertEquals(1, prompt.confirmCalls);
        assertEquals(0, catalog.serialReads);           // nothing touched the token
        assertTrue(prompt.errors.isEmpty());
    }

    @Test
    void changedSerialIsReportedAsTokenChanged() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.currentSerial = "replacement-token-serial";
        FakePrompt prompt = new FakePrompt(true);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.TOKEN_CHANGED, outcome);
        assertEquals(List.of(
                        "The token in the selected slot has changed. Please select the certificate again."),
                prompt.errors);
    }

    @Test
    void unreadableSerialIsReportedAsTokenUnavailable() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.serialReadFailure = new IOException("slot is unavailable");
        FakePrompt prompt = new FakePrompt(true);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.TOKEN_UNAVAILABLE, outcome);
        assertEquals(List.of(UNVERIFIED), prompt.errors);
    }

    @Test
    void blankDiscoveredSerialIsReportedAsTokenUnavailable() {
        TokenCertificate noSerial = new TokenCertificate("token.dll", 17L, "Test token", " ",
                "object-id", new TestCertificate(), PinState.PIN_OK);
        FakeCatalog catalog = new FakeCatalog(List.of(noSerial));
        FakePrompt prompt = new FakePrompt(true);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(noSerial, request());

        assertFailed(SignFailure.TOKEN_UNAVAILABLE, outcome);
        assertEquals(0, catalog.serialReads);           // refused without asking the token
    }

    @Test
    void lockedTokenIsReportedAsPinLocked() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinState = PinState.PIN_LOCKED;
        FakePrompt prompt = new FakePrompt(true);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.PIN_LOCKED, outcome);
        assertEquals(List.of("The token pin is locked."), prompt.errors);
    }

    @Test
    void declinedFinalAttemptIsCancellationNotLocked() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinState = PinState.PIN_FINAL_TRY;
        FakePrompt prompt = new FakePrompt(true);       // finalAttemptAccepted stays false

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.USER_CANCELLED, outcome);
        assertTrue(prompt.errors.isEmpty());
    }

    @Test
    void unreadablePinStateIsReportedAsTokenUnavailable() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        catalog.pinStateFailure = new IllegalStateException("driver error");
        FakePrompt prompt = new FakePrompt(true);

        SignOutcome outcome = service(catalog, NEVER_OPENED, prompt).sign(selected, request());

        assertFailed(SignFailure.TOKEN_UNAVAILABLE, outcome);
        assertEquals(List.of(UNVERIFIED), prompt.errors);
    }

    // ---- the PIN step ----

    @Test
    void closedPinDialogIsCancellationAndNeverReachesTheToken() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(true);
        prompt.closePinDialog = true;                   // pin() returns null
        List<char[]> pinsSeenByDriver = new ArrayList<>();

        SignOutcome outcome = service(catalog, (_, pins, _) -> {
            pinsSeenByDriver.add(pins.requestPin());    // what a driver would do
            return fail("Token must not open without a PIN");
        }, prompt).sign(selected, request());

        assertFailed(SignFailure.USER_CANCELLED, outcome);
        assertTrue(pinsSeenByDriver.isEmpty());         // null never got out
        assertTrue(prompt.errors.isEmpty());            // cancelling is not an error to show
    }

    @Test
    void wrongPinIsReportedAndShown() {
        SignOutcome outcome = authenticationFails(Reason.WRONG_PIN, "The PIN entered is incorrect.");
        assertFailed(SignFailure.WRONG_PIN, outcome);
    }

    @Test
    void tokenLockedDuringLoginIsReportedAsPinLocked() {
        SignOutcome outcome = authenticationFails(Reason.PIN_LOCKED, "The token pin is locked.");
        assertFailed(SignFailure.PIN_LOCKED, outcome);
    }

    @Test
    @SuppressWarnings("resource")
    void tokenSwappedWhilePinDialogIsOpenIsNotSignedAndIsClosed() {
        TokenCertificate selected = cert();
        FakeCatalog catalog = new FakeCatalog(List.of(selected));
        FakePrompt prompt = new FakePrompt(true);
        prompt.onPin = () -> catalog.currentSerial = "replacement-token-serial";
        FakeSigningToken token = new FakeSigningToken(SIGNATURE);

        SignOutcome outcome = service(catalog, opening(token, prompt), prompt)
                .sign(selected, request());

        assertFailed(SignFailure.TOKEN_CHANGED, outcome);
        assertEquals(0, token.signCalls);
        assertTrue(token.closed);                       // never left logged in
    }

    @Test
    void unexpectedFailuresAreNotHiddenAsUserErrors() {
        TokenCertificate selected = cert();
        FakePrompt prompt = new FakePrompt(true);
        SigningService service = service(new FakeCatalog(List.of(selected)),
                (_, _, _) -> {
                    throw new IllegalStateException("driver crashed");
                }, prompt);

        assertThrows(IllegalStateException.class, () -> service.sign(selected, request()));
    }

    // ---- helpers ----

    private static final String UNVERIFIED =
            "The selected token could not be verified. Please select the certificate again.";

    private static SignOutcome authenticationFails(Reason reason, String message) {
        TokenCertificate selected = cert();
        FakePrompt prompt = new FakePrompt(true);
        TokenAuthenticationException failure = new TokenAuthenticationException(reason, message);

        SignOutcome outcome = service(new FakeCatalog(List.of(selected)),
                (_, _, _) -> {
                    throw failure;
                }, prompt).sign(selected, request());

        assertEquals(List.of(message), prompt.errors);
        return outcome;
    }

    /** Like a real driver, asks for the PIN while opening, then hands back the token. */
    private static SigningTokenFactory opening(FakeSigningToken token, FakePrompt prompt) {
        return (_, pins, _) -> {
            pins.requestPin();
            return token;
        };
    }

    private static SigningService service(FakeCatalog catalog, SigningTokenFactory factory,
                                          FakePrompt prompt) {
        return new SigningService(catalog, factory, prompt);
    }

    private static void assertFailed(SignFailure expected, SignOutcome actual) {
        assertEquals(new SignOutcome.Failed(expected), actual);
    }

    private static void assertSigned(byte[] expected, SignOutcome actual) {
        assertInstanceOf(SignOutcome.Signed.class, actual);
        assertArrayEquals(expected, ((SignOutcome.Signed) actual).signature());
    }

    private static TokenCertificate cert() {
        return new TokenCertificate("token.dll", 17L, "Test token", "serial",
                "object-id", new TestCertificate(), PinState.PIN_OK);
    }

    private static SigningRequest request() {
        return new SigningRequest("https://app.example.com", "contract.pdf", new byte[32]);
    }
}