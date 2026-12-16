# Production checklist

Status as of 2026-12-15. Tick an item (`[x]`) in the same commit that completes it, and mention its ID (for example `SEC-3`) in the commit message or pull request.

Items marked **blocker** must be done before any release to real users.

---

## Security (SEC)

- [x] **SEC-1** The PIN is typed only into the agent's own dialog and is never logged.
- [x] **SEC-2** No automatic PIN retries; the token's retry state is read before asking for a PIN.
- [ ] **SEC-3** Overwrite PIN arrays with `Arrays.fill` once the token has used them.
- [ ] **SEC-4** (blocker) The confirmation dialog shows what is being signed: requesting site, document name and a short hash. It currently shows only the certificate.
- [ ] **SEC-5** Reject any digest that is not a known SHA-2 length, and allow only the intended algorithms.
- [ ] **SEC-6** Re-check the token serial number at signing time, in case the slot ID changed after discovery.
- [ ] **SEC-7** Time out idle sessions and PIN dialogs; handle one signing request at a time.
- [ ] **SEC-8** Log minimally: certificate subjects can contain personal names.
- [ ] **SEC-9** (blocker) Remove development artifacts from releases: SoftHSM2 is never a default driver, and no dev PINs or `.dev/` folder are shipped.

## Tokens and drivers (TOK)

- [ ] **TOK-1** (blocker) Test on a real HyperPKI token and on every other make customers use. Drivers differ in file name, 32 versus 64-bit, and behaviour.
- [ ] **TOK-2** Test unplugging mid-operation, two tokens at once, and the same certificate on two tokens.
- [ ] **TOK-3** Map every PIN failure a user can hit (wrong, locked, expired, token uninitialised). Test lockout on an expendable real token, since SoftHSM2 cannot do it.
- [ ] **TOK-4** Support the algorithms the certificates use: RSA, ECDSA, and possibly RSA-PSS.
- [ ] **TOK-5** Decide what happens when a driver hangs; add a watchdog or timeout so the agent cannot freeze.
- [ ] **TOK-6** Manage the risk of the internal `sun.security.pkcs11.wrapper` API: pin the bundled Java version and re-test on every upgrade, or plan a move to a supported wrapper.

## Browser integration (WEB)

Not built yet.

- [ ] **WEB-1** (blocker) Native Messaging host manifest with `allowed_origins` set to the exact extension ID, plus registry keys for Chrome, Edge and Firefox.
- [ ] **WEB-2** Keep standard output free for the protocol; bound the size of incoming messages.
- [ ] **WEB-3** (blocker) The extension accepts requests only from approved website origins, and every signature still needs the user's click.
- [ ] **WEB-4** Version handshake between extension, agent and server.
- [ ] **WEB-5** Publish the extension to the browser stores; prepare enterprise force-install instructions.
- [ ] **WEB-6** Have the message parser reviewed and fuzzed.

## Packaging and distribution, Windows (PKG)

- [ ] **PKG-1** Build with `jpackage`, bundling a trimmed Java runtime that includes `jdk.crypto.cryptoki`, with `Add-Exports` in the JAR manifest.
- [ ] **PKG-2** The installer registers the native-messaging keys and removes them on uninstall. Prefer a per-user install that needs no admin rights.
- [ ] **PKG-3** (blocker) Sign the installer and executable with a code-signing certificate and a timestamp, so SmartScreen and antivirus do not flag it.
- [ ] **PKG-4** Plan signed automatic updates.
- [ ] **PKG-5** Test on clean Windows 10 and 11 machines, as a standard user, with high-DPI screens and both themes.
- [ ] **PKG-6** Ship licence notices: check what DSS's LGPL requires of the distribution, and keep the Poppins OFL text.

## Operations (OPS)

- [ ] **OPS-1** Write logs to a rotating file under `%LOCALAPPDATA%\CertForge\logs` with adjustable levels. Keep stderr free for the protocol.
- [ ] **OPS-2** Show users a plain message for every failure, never a stack trace; install a global uncaught-exception handler.
- [ ] **OPS-3** An "export diagnostics" option for support that leaves out PINs and documents.
- [ ] **OPS-4** Dependency vulnerability scanning in CI, with pinned versions and an SBOM.

## Testing (TST)

- [x] **TST-1** SoftHSM2 tests cover discovery, signing and wrong PIN (`SoftHsmTest`).
- [ ] **TST-2** Run the build and fake-token tests in CI on Windows.
- [ ] **TST-3** Keep a written manual test matrix (tokens, Windows versions, browsers) and run it for each release.

## Server (SRV)

For when the signing server is built.

- [ ] **SRV-1** (blocker) Per-client API keys with rotation, an origin allowlist, HTTPS only, and short one-time sessions.
- [ ] **SRV-2** (blocker) Verify the certificate chain and revocation against the correct trust anchors (for Indian DSCs, CCA India's). Add a timestamp authority and move beyond PAdES-B to LT or LTA.
- [ ] **SRV-3** Persistent session storage, an audit trail, size limits and rate limits.
- [ ] **SRV-4** (blocker) A lawyer confirms the signatures meet the legal requirements for the intended use.