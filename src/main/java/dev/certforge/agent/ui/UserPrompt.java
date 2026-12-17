
package dev.certforge.agent.ui;

import dev.certforge.agent.SigningRequest;
import dev.certforge.agent.token.TokenCertificate;

public interface UserPrompt {

    /**
     * Requests the token PIN.
     *
     * @return entered PIN, or null/empty when cancelled
     */
    char[] pin();

    /**
     * Confirms the selected signing certificate.
     */
    boolean confirm(TokenCertificate certificate, SigningRequest request);

    /**
     * Asks the user to confirm before using the final PIN attempt.
     */
    boolean confirmFinalPinAttempt(TokenCertificate certificate);

    /**
     * Displays an error to the user.
     */
    void showError(String message);
}
