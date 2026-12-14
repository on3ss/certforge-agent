
package dev.certforge.agent.prompt;

import dev.certforge.agent.token.TokenCertificate;

public interface UserPrompt {

    char[] pin();

    boolean confirm(TokenCertificate certificate);
}
