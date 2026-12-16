# CertForge Agent

A Java desktop signing agent. It discovers certificates on PKCS#11 security tokens, lets the user choose one, authenticates with the token PIN and signs a digest. The private key never leaves the token.

| Component | Technology |
|---|---|
| Language / build | Java 25, Maven Wrapper (Maven 3.10.3) |
| Signing | EU DSS 6.5.1 |
| Token discovery | Java's internal PKCS#11 wrapper (needs two JVM flags, see Configuration) |
| UI | Swing, FlatLaf, Poppins |
| Logging | SLF4J / Logback (to stderr) |
| Development token | SoftHSM2 |

---

## 1. Quick start (Windows, SoftHSM2)

Prerequisites: JDK 25 and [SoftHSM2 for Windows](https://github.com/disig/SoftHSM2-for-Windows) (64-bit). The Maven Wrapper downloads the pinned Maven version automatically. OpenSC is optional and only useful for inspecting a token.

```powershell
Set-ExecutionPolicy -Scope Process Bypass     # only if scripts are blocked
\.\scripts\doctor.ps1                       # check JDK, wrapper, and token paths
.\scripts\setup-softhsm.ps1                   # once: creates the dev token and certificate
. .\.dev\env.ps1                              # per terminal: note the leading dot
.\mvnw.cmd test                               # includes the SoftHSM2 tests
.\scripts\run-agent.ps1 -Dev                  # theme: -Theme light | dark | system
```

The build pins the Maven compiler plugin, Maven distribution and Java 25 release. `doctor.ps1` reports a missing JDK, wrapper configuration, or invalid PKCS#11 paths before you start the agent.

The development PIN is `1234`. SoftHSM2 is found through `-SoftHsmHome`, `CERTFORGE_SOFTHSM_HOME`, `softhsm2-util` on `PATH`, or `C:\SoftHSM2`, in that order.

## 2. What the setup script does

Everything goes in `.dev/` (ignored by git). Your other SoftHSM2 tokens and configuration are never touched.

| Item | Value |
|---|---|
| SoftHSM2 config and tokens | `.dev/softhsm/` |
| Token label | `CertForge Dev` |
| PINs | user `1234`, security officer `5678` |
| Key and certificate | RSA 2048, alias `certforge-test`, 365 days, created by `keytool` |
| Subject | `CN=CertForge Test User, OU=Development, O=CertForge` |
| Key usage | digitalSignature, nonRepudiation |
| Environment file | `.dev/env.ps1` |

The certificate must carry one of those key usages, or discovery skips it.

The script is safe to re-run. Options: `-Reset` (delete and recreate), `-UserPin`, `-SoPin`, `-TokenLabel`, `-Alias`, `-SoftHsmHome`. These PINs are for development only.

## 3. Configuration

| Variable | Purpose |
|---|---|
| `CERTFORGE_PKCS11_LIBS` | PKCS#11 driver DLLs, separated by `;` |
| `SOFTHSM2_CONF` | Tells SoftHSM2 which token store to use |
| `CERTFORGE_TEST_PIN` | PIN used by the tests |
| `CERTFORGE_SOFTHSM_HOME` | SoftHSM2 location for the setup script |

`.dev/env.ps1` sets the first three for the current terminal.

Driver lookup order: `CERTFORGE_PKCS11_LIBS`, then `pkcs11.libraries` in `%APPDATA%\CertForge\agent.properties`, then built-in vendor defaults (SoftHSM2 is never a default).

**Running from IntelliJ:** copy the three values from `.dev/env.ps1` into the run configuration's environment variables, and add these VM options:

```text
--add-modules jdk.crypto.cryptoki
--add-exports jdk.crypto.cryptoki/sun.security.pkcs11.wrapper=ALL-UNNAMED
```

The Maven scripts already pass them. The theme is `-Dcertforge.theme=light|dark|system`.

## 4. Tests

`SoftHsmTest` checks discovery, a signature that verifies, and wrong-PIN handling against the dev token. Without the SoftHSM2 environment, its tests are skipped, so check the skipped count in the Maven output.

SoftHSM2 never locks a token after wrong PINs, so locked and final-try states can't be tested with it. Use fakes for those.

## 5. Useful commands

```powershell
softhsm2-util --show-slots                       # tokens in the current SOFTHSM2_CONF
pkcs11-tool --module $env:CERTFORGE_PKCS11_LIBS --login --list-objects
.\mvnw.cmd clean compile        .\mvnw.cmd test        .\mvnw.cmd dependency:tree
```

## 6. Project structure

```text
scripts/            setup-softhsm.ps1, run-agent.ps1
../extension/       Sibling Chrome and Edge Manifest V3 scaffold
src/main/java/dev/certforge/agent/
  Agent.java        wiring only
  config/           where the PKCS#11 libraries come from
  crypto/           signature verification
  ui/               user interaction ports (interfaces)
  token/            discovery, DSS signing, PIN errors
  ui/swing/         Swing adapters and presentation components
src/test/           fakes and SoftHSM2 tests
```

## 7. Troubleshooting

| Problem | Check |
|---|---|
| No certificates found | `. .\.dev\env.ps1` run in this terminal; `softhsm2-util --show-slots` lists `CertForge Dev`; certificate has the key usages above |
| `IllegalAccessError` for `sun.security.pkcs11.wrapper` | The two JVM flags are missing (IntelliJ run configuration) |
| Library fails to load | The DLL exists and matches the JVM: a 64-bit JVM needs 64-bit drivers (`System32`, not `SysWOW64`) |
| Token appears but signing fails | The key and certificate share one `CKA_ID`; the PIN is correct |
| Different tokens in setup and agent | Both must use the same `SOFTHSM2_CONF` |
| Start over | `.\scripts\setup-softhsm.ps1 -Reset` |

## 8. Development guidelines

- Never log PINs, and never use development PINs or keys with real tokens.
- Do not send wrong PINs automatically: real tokens lock after a limited number of attempts.
- Slow PKCS#11 work must stay off the Swing event thread.
- Keep Swing in `ui/swing`, DSS and PKCS#11 in `token`.
- Initialise FlatLaf before creating components; load fonts through `FontManager`.
- Keep shared Swing colors, spacing, typography and component styles in `SwingDesignSystem`.

## 9. Current scope

Discovery, certificate selection, PIN authentication with wrong-PIN handling, DSS digest signing and verification. The signing demo uses sample data; it is not yet a document workflow.

References: [SoftHSM2](https://github.com/softhsm/SoftHSMv2), [OpenSC](https://github.com/OpenSC/OpenSC), [EU DSS](https://github.com/esig/dss), [FlatLaf](https://www.formdev.com/flatlaf/), [Poppins](https://fonts.google.com/specimen/Poppins) (SIL OFL licence in `src/main/resources/fonts`).
