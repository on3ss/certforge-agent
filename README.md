# CertForge Agent

A Java desktop signing agent for discovering digital certificates on PKCS#11-compatible security tokens and performing cryptographic signing operations.

CertForge uses EU DSS for token integration and signing, Java PKCS#11 for token discovery, Swing with FlatLaf for its desktop interface, and bundled Poppins typography.

---

## 1. Technology Stack

| Component | Technology |
|---|---|
| Language | Java 25 |
| Build tool | Apache Maven |
| Signature framework | EU DSS 6.5.1 |
| Token integration | PKCS#11 |
| Desktop UI | Java Swing |
| Look and feel | FlatLaf |
| Typography | Poppins |
| Logging | SLF4J / Logback |
| Development HSM | SoftHSM2 |

## 2. Prerequisites

Install:

- JDK 25
- Apache Maven 3.9+
- Git
- IntelliJ IDEA (recommended)
- SoftHSM2 for Windows
- OpenSC (provides `pkcs11-tool`)

Verify the installations:

```powershell
java -version
javac -version
mvn -version
git --version
softhsm2-util --version
pkcs11-tool --version
```

Ensure Maven uses JDK 25. OpenSC is optional for provisioning but useful for inspecting PKCS#11 objects.

## 3. Project Structure

```text
certforge-agent/
├── pom.xml
├── scripts/
│   └── setup-certforge-softhsm.ps1
└── src/
    ├── main/
    │   ├── java/dev/certforge/agent/
    │   │   ├── Agent.java
    │   │   ├── config/
    │   │   ├── crypto/
    │   │   ├── prompt/
    │   │   ├── token/
    │   │   └── ui/swing/
    │   └── resources/
    │       ├── fonts/
    │       └── logback.xml
    └── test/java/
```

The tree is representative. Consult the source tree for the current implementation.

---

# 4. SoftHSM2 Development Setup

SoftHSM2 provides a software implementation of a PKCS#11 cryptographic token. It allows CertForge to exercise token discovery, certificate discovery, PIN authentication, private-key access, signing, and signature verification without a physical USB token.

The repository includes a PowerShell provisioning script:

```text
scripts/setup-certforge-softhsm.ps1
```

Use this script as the standard development setup. The script creates the RSA key pair and self-signed certificate directly in the token using Java `keytool`.

There is no need to follow a separate manual OpenSSL key-generation and object-import workflow.

## 4.1 Installation and default paths

Install the 64-bit Windows build of SoftHSM2.

The default installation used by this setup is:

| Purpose | Path |
|---|---|
| SoftHSM2 installation | `E:\SoftHSM2` |
| PKCS#11 library | `E:\SoftHSM2\lib\softhsm2-x64.dll` |
| SoftHSM2 configuration | `E:\SoftHSM2\etc\softhsm2.conf` |
| Token storage | `E:\SoftHSM2\var\softhsm2\tokens` |

If SoftHSM2 is installed elsewhere, pass its installation directory using `-SoftHsmHome` or configure `CERTFORGE_SOFTHSM_HOME`.

Verify the installation:

```powershell
softhsm2-util --version

Test-Path "E:\SoftHSM2\lib\softhsm2-x64.dll"
```

## 4.2 Provision the development token

From the repository root, execute:

```powershell
.\scripts\setup-certforge-softhsm.ps1
```

For a non-default installation:

```powershell
.\scripts\setup-certforge-softhsm.ps1 `
    -SoftHsmHome "D:\Tools\SoftHSM2"
```

The provisioning script:

1. Resolves the SoftHSM2 installation, native PKCS#11 library, and JDK `keytool`.
2. Creates or updates `E:\SoftHSM2\etc\softhsm2.conf` to use the default token directory.
3. Looks for the configured development token before attempting initialization.
4. Initializes the token if it does not exist and the token directory is empty.
5. Generates a SunPKCS11 provider configuration containing the discovered slot.
6. Checks whether the certificate alias already exists.
7. Generates an RSA key pair and self-signed certificate when the alias is absent.
8. Verifies the alias and, when OpenSC is installed, lists the token objects.

The default development identity is:

| Setting | Default |
|---|---|
| Token label | `CertForge Dev` |
| Certificate/key alias | `certforge-test` |
| Subject | `CN=CertForge Test User, OU=Development, O=CertForge` |
| Key algorithm | RSA |
| Key size | 2048 bits |
| Signature algorithm | SHA256withRSA |
| Key Usage | digitalSignature, nonRepudiation |
| Validity | 365 days |

The certificate is generated with the following Key Usage extension:

```powershell
-ext "KU=digitalSignature,nonRepudiation"
```

This is important because CertForge's certificate discovery policy requires at least one of these Key Usage bits:

- `digitalSignature`
- `nonRepudiation` (contentCommitment)

Certificates without a Key Usage extension are not eligible for discovery.

### PIN handling

The script prompts interactively for the Security Officer (SO) PIN and User PIN when initializing a token, and for the User PIN when accessing the token through `keytool` or OpenSC.

PINs are not supplied as command-line arguments by the provisioning script.

The two PINs serve different purposes:

- **SO PIN:** Security Officer authentication for token administration.
- **User PIN:** Authentication used by CertForge when accessing private keys.

Use development-only PINs. Never reuse these credentials for production tokens.

## 4.3 Configuration and environment variables

The setup uses the following environment variables:

| Variable | Purpose |
|---|---|
| `CERTFORGE_SOFTHSM_HOME` | Optional SoftHSM2 installation directory |
| `CERTFORGE_PKCS11_LIBS` | PKCS#11 library path(s) used by CertForge; separate multiple paths with semicolons |
| `JAVA_HOME` | JDK installation directory |
| `SOFTHSM2_CONF` | SoftHSM2 configuration file used by SoftHSM2 processes |

The provisioning script sets `SOFTHSM2_CONF` for its own execution and restores the previous process value when it exits. It does not permanently change the user's environment.

For a CertForge process launched from PowerShell, set the runtime variables in that session:

```powershell
$env:SOFTHSM2_CONF = "E:\SoftHSM2\etc\softhsm2.conf"

$env:CERTFORGE_PKCS11_LIBS = "E:\SoftHSM2\lib\softhsm2-x64.dll"
```

Then launch CertForge from the same session.

If using IntelliJ IDEA, configure the same variables in the Run Configuration's environment.

**Important:** SoftHSM2 uses `SOFTHSM2_CONF` to locate its token store. The provisioning utility and CertForge must use the same configuration file. If this variable points to another configuration, SoftHSM2 may show a different set of tokens.

## 4.4 Verify the token and objects

Check the token:

```powershell
$env:SOFTHSM2_CONF = "E:\SoftHSM2\etc\softhsm2.conf"

softhsm2-util --show-slots
```

Confirm that the `CertForge Dev` token is present, initialized, and has its User PIN initialized.

Inspect its objects with OpenSC:

```powershell
pkcs11-tool `
    --module "E:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge Dev" `
    --login `
    --list-objects
```

Enter the User PIN when prompted.

The token should contain a private key and an X.509 certificate with the same CKA_ID.

Inspect only certificates or private keys:

```powershell
pkcs11-tool `
    --module "E:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge Dev" `
    --list-objects `
    --type cert
```

```powershell
pkcs11-tool `
    --module "E:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge Dev" `
    --login `
    --list-objects `
    --type privkey
```

To inspect the certificate's Key Usage extension, export it:

```powershell
pkcs11-tool `
    --module "E:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge Dev" `
    --read-object `
    --type cert `
    --id 63657274666f7267652d74657374 `
    --output-file certificate.cer
```

Then inspect it:

```powershell
keytool -printcert -file certificate.cer
```

The certificate should show the Key Usage extension with `DigitalSignature` and `Non_repudiation`.

## 4.5 Generated files

The provisioning script uses the following locations:

| File or directory | Location |
|---|---|
| SoftHSM configuration | `E:\SoftHSM2\etc\softhsm2.conf` |
| Token data | `E:\SoftHSM2\var\softhsm2\tokens` |
| Java PKCS#11 configuration | `scripts\softhsm-pkcs11.cfg` |

The token directory is persistent cryptographic data. Do not commit token files, PINs, private keys, or generated local configuration files to source control.

## 4.6 Existing token data and migration

The token directory is persistent data. Changing `directories.tokendir` does not move tokens from another directory.

If you previously used a project-local token directory, for example:

```text
E:\CertForge\softhsm
```

preserve or migrate its token files before switching to the default directory.

Recommended migration procedure:

1. Stop CertForge and all SoftHSM utilities.
2. Back up the old token directory.
3. Copy its token files into the new default token directory.
4. Update the SoftHSM configuration.
5. Run `softhsm2-util --show-slots` to verify the token.
6. Inspect the certificate and private-key objects.
7. Keep the original backup until the new setup has been verified.

Do not merge token stores or delete the old data until the new configuration has been verified.

The provisioning script refuses to initialize a new token when the configured token directory already contains data but the requested token label cannot be found. This avoids overwriting or mixing existing token data.

## 4.7 Resetting the development token

Reinitializing a token destroys the objects stored in that token.

Only do this when the development identity can be recreated.

Inspect the token first:

```powershell
$env:SOFTHSM2_CONF = "E:\SoftHSM2\etc\softhsm2.conf"

softhsm2-util --show-slots
```

Use the SO PIN to perform token administration. Follow the SoftHSM2 utility's prompts and documentation for token reinitialization.

Do not delete the entire token storage directory as a routine reset procedure.

---

# 5. Run CertForge

Set the runtime environment in the PowerShell session:

```powershell
$env:SOFTHSM2_CONF = "E:\SoftHSM2\etc\softhsm2.conf"

$env:CERTFORGE_PKCS11_LIBS = "E:\SoftHSM2\lib\softhsm2-x64.dll"
```

Compile:

```powershell
mvn clean compile
```

Run the application using the configured Maven Exec Plugin or the IntelliJ run configuration.

The theme is selected with the JVM system property:

```text
-Dcertforge.theme=light
-Dcertforge.theme=dark
-Dcertforge.theme=system
```

When CertForge starts:

1. It loads the configured PKCS#11 library.
2. It discovers token slots.
3. It enumerates eligible certificates.
4. It presents available signing identities for selection.
5. It initializes DSS using the selected token.
6. It prompts for the User PIN when required.
7. It performs the signing operation.
8. It verifies the signature against the certificate's public key.

---

# 6. Common Maven Commands

| Command | Purpose |
|---|---|
| `mvn clean` | Remove generated build output |
| `mvn compile` | Compile application |
| `mvn test` | Run tests |
| `mvn package` | Build application artifact |
| `mvn clean package` | Clean and package |
| `mvn dependency:tree` | Inspect dependencies |
| `mvn dependency:resolve` | Resolve dependencies |
| `mvn help:effective-pom` | Inspect effective Maven configuration |
| `mvn -U clean package` | Force dependency updates |
| `mvn -DskipTests package` | Package without running tests |

---

# 7. UI Development Guidelines

CertForge uses Swing with FlatLaf.

Follow these conventions:

- Initialize FlatLaf before creating Swing components.
- Load bundled Poppins fonts through `FontManager`.
- Use `SwingUi.call()` for synchronous EDT dispatch.
- Never perform slow PKCS#11 operations on the EDT.
- Keep UI implementations separate from token and signing logic.
- Prefer dedicated dialogs for primary workflows.
- Use understandable messages instead of exposing cryptographic exceptions directly.
- Keep technical certificate information out of the primary user-facing presentation.

Typography helpers:

```java
FontManager.regular(13f);
FontManager.medium(13f);
FontManager.semiBold(14f);
FontManager.bold(16f);
```

Theme options:

```text
-Dcertforge.theme=light
-Dcertforge.theme=dark
-Dcertforge.theme=system
```

---

# 8. Troubleshooting

## SoftHSM2 shows no initialized token

Check the active configuration and token directory:

```powershell
$env:SOFTHSM2_CONF

Get-Content $env:SOFTHSM2_CONF

softhsm2-util --show-slots
```

Make sure the configuration points to the expected token directory and that the same `SOFTHSM2_CONF` is used by the provisioning script and CertForge.

## CertForge does not discover the SoftHSM2 library

Check the runtime library configuration:

```powershell
$env:CERTFORGE_PKCS11_LIBS

Test-Path "E:\SoftHSM2\lib\softhsm2-x64.dll"
```

Restart the application after changing environment variables.

When launching from an IDE, configure the variables in the IDE's Run Configuration.

## Certificate is present but not discovered

Inspect the certificate object:

```powershell
pkcs11-tool `
    --module "E:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge Dev" `
    --list-objects `
    --type cert
```

Check that:

- The certificate is an X.509 certificate object.
- Its CKA_ID is populated and matches the corresponding private key's CKA_ID.
- Its Key Usage extension contains `digitalSignature` or `nonRepudiation`.

## Certificate is discovered but signing fails

Check that:

- The corresponding private key exists in the token.
- The certificate and private key have matching CKA_ID values.
- The private key supports signing.
- The User PIN is correct.
- The token is initialized and accessible.
- DSS can retrieve the matching private-key entry.

## PKCS#11 module cannot be loaded

Verify:

- The DLL exists.
- The JVM and native library architectures match.
- Native library dependencies are available.
- The configured path is correct.

A 64-bit JVM requires a compatible 64-bit native library.

## Signature verification fails

Verify that the correct certificate and key pair are selected, the signing and verification algorithms are compatible, and the exact data supplied for verification matches the data originally signed.

## Fonts are missing

Inspect the packaged JAR:

```powershell
jar tf target/agent-1.0-SNAPSHOT.jar
```

Confirm that the Poppins font resources are present.

---

# 9. Development Security Guidelines

- Never use development PINs in production.
- Never commit real private keys, token data, PINs, or production certificates.
- Do not log PINs or private key material.
- Clear sensitive PIN arrays after use.
- Keep private keys inside the token wherever possible.
- Use dedicated development tokens.
- Do not reuse development credentials for hardware tokens.
- Treat SoftHSM2 as a testing environment, not a hardware security boundary.
- Preserve the distinction between certificate discovery and private-key availability.

SoftHSM2 is a development tool. A self-signed test certificate does not establish a trusted identity and must not be used as a production signing credential.

---

# 10. Current Development Scope

The current implementation focuses on:

- PKCS#11 token discovery.
- X.509 certificate discovery.
- Certificate selection.
- Token PIN authentication.
- DSS-based digest signing.
- Signature verification.
- FlatLaf desktop appearance.
- Bundled Poppins typography.
- SoftHSM2 development integration.

The current signing demonstration uses sample data and is not yet a complete document-signing workflow.

## Third-Party References

- SoftHSM2: https://github.com/softhsm/SoftHSMv2
- OpenSC: https://github.com/OpenSC/OpenSC
- EU DSS: https://github.com/esig/dss
- FlatLaf: https://www.formdev.com/flatlaf/
- Poppins: https://fonts.google.com/specimen/Poppins

Retain applicable third-party license and attribution notices when redistributing CertForge.