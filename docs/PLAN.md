# CertForge: Product Plan

Draft, 16 December 2026

## 1. Summary

CertForge lets people sign documents with the digital-signature certificate on their USB security token, directly from a web application. A small desktop agent talks to the token, a browser extension connects it to web pages, and a signing server prepares and assembles the signed document. The private key never leaves the token, and the signer always sees and approves what is being signed.

## 2. Who it is for

| User | Need |
| --- | --- |
| Signer | Sign a document in a browser with the token they already own, without understanding certificates or technical tools |
| Client application developer | Add token signing to an existing web app with one SDK call and one server API |
| Organisation or administrator | Roll the agent out to many machines, control which sites may request signatures, and keep an audit trail |

## 3. Product components

| Component | Role | Status |
| --- | --- | --- |
| Desktop agent | Finds tokens and certificates, asks for the PIN, signs a hash | Working prototype |
| Browser extension | Lets approved web pages talk to the agent through Native Messaging | Scaffolded; bridge not started |
| Signing server | Holds the document, computes the hash to sign, builds the signed PDF (PAdES) with EU DSS | Designed, to be rebuilt |
| Integration SDK | One JavaScript call plus a server API for client applications | Not started |

**How a signature happens**

1. The client application’s backend uploads the PDF to the signing server and receives a session.
2. The web page calls the SDK. The extension asks the agent to list certificates, and the signer picks one.
3. The server computes the hash to sign for that certificate.
4. The agent shows the requesting site, document name and a short hash. The signer confirms and types the PIN, and the token signs the hash.
5. The server verifies the signature, embeds it in the PDF and returns the signed document.

## 4. Principles

- The private key never leaves the token. The agent only ever receives a hash.
- The PIN is typed only into the agent’s own window, never into a web page, and never logged.
- The signer approves each signature knowing which site asked and what is being signed.
- Only approved sites, through one named extension, can reach the agent.
- Standards first: PKCS#11, PAdES and EU DSS.
- No automatic PIN retries, because real tokens lock after a limited number of failures.
- Small interfaces, so tokens, signature formats and dialogs can be swapped and tested without hardware.

## 5. Where we are

**Done**

- Certificate discovery across configured drivers, without asking for a PIN
- Certificate selection showing validity
- PIN dialog, wrong-PIN handling and reading the token’s retry state
- Signing through DSS and independent signature verification
- SoftHSM2 development token, setup scripts and tests
- Driver configuration (environment variable, user file, built-in defaults)
- Production checklist with item IDs

**Not yet**

- Testing on a real HyperPKI token
- Showing what is being signed
- Browser bridge, signing server, SDK
- Installer, code signing and updates

## 6. Roadmap

The phases are in order of dependency, not dates.

### Phase 1: Harden the agent

- **Work:** test on real tokens; the confirmation dialog shows site, document and hash; verify EC certificate support; timeouts; file logging; plain-language errors; re-check the token serial at signing time.
- **Done when:** the agent signs reliably with HyperPKI and one other token model on clean Windows machines, and every failure gives a plain message.

### Phase 2: Browser bridge

- **Work:** Native Messaging channel; message protocol (list certificates, sign); extension with an origin allowlist; host manifest and registry keys.
- **Done when:** a test web page lists certificates and obtains a signature in Chrome and Edge, and unapproved sites are rejected.

### Phase 3: Signing server and SDK

- **Work:** short-lived sessions; PAdES baseline B; API keys; JavaScript SDK; demo client application.
- **Done when:** the demo application signs a PDF end to end and a PDF reader shows the signature as intact.

### Phase 4: Trust and compliance

- **Work:** certificate chain and revocation checks against the correct trust anchors (CCA India for Indian certificates); timestamp authority; PAdES LT or LTA; audit log; legal review.
- **Done when:** signed PDFs validate in a recognised validator and the legal review is signed off.

### Phase 5: Release

- **Work:** installer with a bundled Java runtime; code signing; automatic updates; extension store publication; support diagnostics; manual test matrix.
- **Done when:** pilot customers install without help and every blocker in the production checklist is complete.

### Horizon (not committed)

- Aadhaar eSign through an eSign service provider. It needs onboarding and compliance work, and it is a separate signing path from tokens.
- More token vendors, and a macOS or Linux agent.
- Enterprise policy and central configuration.

## 7. Key decisions

| Decision | Choice | Reason and trade-off |
| --- | --- | --- |
| Browser to agent | Native Messaging | No open network port, and only the named extension can start the agent. Needs an extension per browser and store publishing. |
| Signing library | EU DSS | Mature PAdES implementation. Adds a large dependency. |
| Token discovery | Java’s internal PKCS#11 wrapper | Lists tokens and certificates without a PIN. It is an internal API that needs JVM flags, so pin the Java version and re-test on every upgrade. |
| What the agent receives | A hash only | Documents never reach the agent. The dialog must therefore get the document name from the server. |
| First signature format | PAdES baseline B for PDF | Smallest useful step. LT or LTA comes in Phase 4. |
| Development token | SoftHSM2 | Free and scriptable, but it cannot simulate PIN lockout. |

## 8. Risks

| Risk | Mitigation |
| --- | --- |
| Real tokens behave differently from SoftHSM2 | Test early on real tokens; keep driver details behind the token interface |
| The internal PKCS#11 API breaks on a Java upgrade | Pin the Java version, test on every upgrade, evaluate a supported wrapper |
| A misleading site tricks a user into signing the wrong document | Confirmation shows site, document name and hash; origin allowlist |
| Token lockout from repeated wrong PINs | No automatic retries; read the retry state; warn on the final try |
| Installer flagged by SmartScreen or antivirus | Code signing with a timestamp; submit to vendors if flagged |
| Signatures not accepted legally | Correct trust anchors, timestamps, LT or LTA, legal review |
| Attacks on the message parser | Size limits, code review, fuzzing |

## 9. Success measures (proposed)

Set targets after a pilot.

- Share of signing attempts that succeed first time, per token model
- Time from clicking sign to a signed document, excluding PIN typing
- Support requests per 100 signers
- Number of supported token models
- Zero incidents of PIN or key exposure

## 10. Open questions

1. Which token models besides HyperPKI are needed at launch?
2. Which formats beyond PDF (XML, CMS) are needed, and when?
3. Who hosts the signing server: us or each customer?
4. Which browsers are required at launch: Chrome, Edge, Firefox?
5. Which legal framework must the signatures satisfy, and do customers also need Aadhaar eSign?
6. Which administrator features are needed for company-wide rollout?

## 11. Milestone checklist

Release-readiness items are tracked separately by ID in docs/PRODUCTION\_CHECKLIST.md.

**Phase 0: Foundation**

- ☑ Certificate discovery without a PIN
- ☑ Certificate selection dialog
- ☑ PIN dialog and wrong-PIN handling
- ☑ DSS signing and verification
- ☑ SoftHSM2 setup scripts and tests
- ☑ Driver configuration

**Phase 1: Harden the agent**

- ☐ Test on a real HyperPKI token
- ☐ Test on a second token model
- ☐ Confirmation dialog shows site, document name and hash
- ☐ Verify EC certificate signing
- ☐ Timeouts for dialogs and driver calls
- ☐ Rotating file logs
- ☐ Plain-language errors and a global exception handler
- ☐ Re-check the token serial before signing
- ☐ Test unplugging and two tokens at once

**Phase 2: Browser bridge**

- ☐ Native Messaging channel with message size limits
- ☐ Message protocol defined and versioned
- ☐ Extension with origin allowlist and user approval
- ☐ Host manifest and registry keys for Chrome and Edge
- ☐ Test page signs end to end

**Phase 3: Signing server and SDK**

- ☐ Sessions with expiry and one-time use
- ☐ PAdES baseline B signing
- ☐ API keys and origin allowlist
- ☐ JavaScript SDK
- ☐ Demo client application

**Phase 4: Trust and compliance**

- ☐ Chain and revocation validation with the correct trust anchors
- ☐ Timestamp authority
- ☐ PAdES LT or LTA
- ☐ Audit log
- ☐ Legal review

**Phase 5: Release**

- ☐ Installer with bundled Java runtime
- ☐ Code-signing certificate and signed builds
- ☐ Automatic updates
- ☐ Extension published to browser stores
- ☐ Diagnostics export for support
- ☐ Manual test matrix run on a clean machine
- ☐ Pilot with real customers
