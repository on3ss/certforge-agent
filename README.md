# CertForge Agent

A Java desktop signing agent for discovering digital certificates on PKCS#11-compatible security tokens and performing cryptographic signing operations.

CertForge currently uses EU DSS for token integration and signing, Java PKCS#11 for token discovery, Swing with FlatLaf for its desktop interface, and bundled Poppins typography.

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
- SoftHSM2
- OpenSSL
- OpenSC (provides `pkcs11-tool`)

Verify installations:

```powershell
java -version
javac -version
mvn -version
git --version
openssl version
softhsm2-util --version
pkcs11-tool --version
```

Ensure Maven uses Java 25.

## 3. Project Structure

```text
certforge-agent/
│
├── pom.xml
├── learn.cfg
│
├── src/
│   ├── main/
│   │   ├── java/dev/certforge/agent/
│   │   │   ├── Agent.java
│   │   │   ├── crypto/
│   │   │   ├── prompt/
│   │   │   ├── token/
│   │   │   └── ui/swing/
│   │   │       ├── CertForgeTheme.java
│   │   │       ├── FontManager.java
│   │   │       ├── SwingUi.java
│   │   │       ├── SwingPrompt.java
│   │   │       ├── PinDialog.java
│   │   │       ├── CertificateRenderer.java
│   │   │       └── SwingCertificateSelectionPrompt.java
│   │   │
│   │   └── resources/
│   │       ├── fonts/
│   │       │   ├── Poppins-Regular.ttf
│   │       │   ├── Poppins-Medium.ttf
│   │       │   ├── Poppins-SemiBold.ttf
│   │       │   ├── Poppins-Bold.ttf
│   │       │   └── OFL.txt
│   │       └── logback.xml
│   │
│   └── test/java/
│
└── target/
```

The structure above describes the intended package organization. Keep it synchronized with the actual source tree.

---

# 4. SoftHSM2 Development Environment

SoftHSM2 provides a software implementation of a PKCS#11 cryptographic token.

It allows CertForge to be developed and tested without requiring a physical USB signing token.

For development, we use SoftHSM2 to simulate:

- Token discovery.
- Token authentication.
- Certificate discovery.
- Private key retrieval.
- RSA signing operations.
- Signature verification.

## 4.1 Install SoftHSM2

Install SoftHSM2 for Windows.

Project:

https://github.com/softhsm/SoftHSMv2

For this project, use the 64-bit PKCS#11 library.

Typical installation path:

```text
C:\SoftHSM2\
```

Expected library:

```text
C:\SoftHSM2\lib\softhsm2-x64.dll
```

Depending on the installer, the path may differ.

Verify installation:

```powershell
softhsm2-util --version
```

## 4.2 Install OpenSC

OpenSC provides `pkcs11-tool`, which allows interaction with PKCS#11 tokens from the command line.

Project:

https://github.com/OpenSC/OpenSC

Verify:

```powershell
pkcs11-tool --version
```

The tool will be used to import and inspect certificate objects.

## 4.3 Configure SoftHSM2

Create a dedicated development directory.

```powershell
New-Item -ItemType Directory -Force -Path "C:\certforge\softhsm\tokens"
New-Item -ItemType Directory -Force -Path "C:\certforge\certificates"
```

Create the SoftHSM configuration file:

`C:\certforge\softhsm\softhsm2.conf`

```ini
directories.tokendir = C:/certforge/softhsm/tokens
objectstore.backend = file
log.level = INFO
```

Configure the environment variable:

```powershell
$env:SOFTHSM2_CONF = "C:\certforge\softhsm\softhsm2.conf"
```

This setting applies to the current PowerShell session.

To persist it for your Windows user:

```powershell
[Environment]::SetEnvironmentVariable(
    "SOFTHSM2_CONF",
    "C:\certforge\softhsm\softhsm2.conf",
    "User"
)
```

Open a new terminal after setting the persistent variable.

**Important:** SoftHSM2 must use the same configuration file when initializing tokens and when CertForge accesses them. Otherwise, the application may discover a different token store.

## 4.4 Initialize a Development Token

Initialize a token named `CertForge-Dev`.

```powershell
softhsm2-util --init-token `
    --free `
    --label "CertForge-Dev" `
    --so-pin 5678 `
    --pin 1234
```

Development credentials:

| Setting | Value |
|---|---|
| Token label | CertForge-Dev |
| SO PIN | 5678 |
| User PIN | 1234 |

These are development-only example credentials. Never use them in production.

The two PINs serve different purposes:

- **SO PIN:** Security Officer authentication, including token administration.
- **User PIN:** Authentication used by CertForge when accessing private keys.

After initialization, SoftHSM2 may assign the initialized token a different slot number.

Do not assume that the original slot number remains unchanged.

## 4.5 Verify Token Initialization

List available slots:

```powershell
softhsm2-util --show-slots
```

Expected information includes:

```text
Slot ...
    Slot info:
        Description: SoftHSM slot
    Token info:
        Label: CertForge-Dev
        Initialized: yes
        User PIN init.: yes
```

The actual slot number and serial number depend on the installation.

For CertForge, the token label and certificate information are more useful identifiers than a hardcoded slot number.

---

# 5. Generate a Test Certificate and Private Key

CertForge needs a certificate and its corresponding private key to perform a signing operation.

We will generate a local RSA key pair and a self-signed X.509 certificate using OpenSSL.

The private key will subsequently be imported into SoftHSM2.

## 5.1 Generate RSA Private Key

Navigate to the development certificate directory:

```powershell
cd C:\certforge\certificates
```

Generate a 2048-bit RSA private key:

```powershell
openssl genpkey `
    -algorithm RSA `
    -pkeyopt rsa_keygen_bits:2048 `
    -out certforge-test-private.pem
```

This creates:

```text
certforge-test-private.pem
```

This file contains the temporary development private key.

## 5.2 Generate a Self-Signed Certificate

Create the certificate:

```powershell
openssl req -new -x509 `
    -key certforge-test-private.pem `
    -sha256 `
    -days 365 `
    -out certforge-test-certificate.pem `
    -subj "/CN=CertForge Test User/OU=Development/O=CertForge" `
    -addext "basicConstraints=critical,CA:FALSE" `
    -addext "keyUsage=critical,digitalSignature"
```

The certificate subject will be:

```text
CN=CertForge Test User
OU=Development
O=CertForge
```

Inspect the generated certificate:

```powershell
openssl x509 `
    -in certforge-test-certificate.pem `
    -noout `
    -text
```

Check its subject:

```powershell
openssl x509 `
    -in certforge-test-certificate.pem `
    -noout `
    -subject
```

This is a self-signed development certificate. It is not issued by a trusted Certificate Authority.

## 5.3 Convert the Private Key to PKCS#8

SoftHSM2's `--import` operation expects a PKCS#8 private key.

Convert the generated PEM private key to unencrypted DER-encoded PKCS#8:

```powershell
openssl pkcs8 `
    -topk8 `
    -nocrypt `
    -in certforge-test-private.pem `
    -outform DER `
    -out certforge-test-private.p8
```

The generated file is:

```text
certforge-test-private.p8
```

## 5.4 Convert the Certificate to DER

Convert the X.509 certificate:

```powershell
openssl x509 `
    -in certforge-test-certificate.pem `
    -outform DER `
    -out certforge-test-certificate.der
```

The generated file is:

```text
certforge-test-certificate.der
```

The directory now contains:

```text
C:\certforge\certificates\
│
├── certforge-test-private.pem
├── certforge-test-private.p8
├── certforge-test-certificate.pem
└── certforge-test-certificate.der
```

---

# 6. Import Private Key into SoftHSM2

Import the PKCS#8 private key:

```powershell
softhsm2-util --import certforge-test-private.p8 `
    --token "CertForge-Dev" `
    --label "CertForge Test User" `
    --id 01 `
    --pin 1234
```

This imports the key pair into the initialized token.

The object identifier is:

```text
01
```

The label is:

```text
CertForge Test User
```

SoftHSM2 imports the key pair using the supplied PKCS#8 file.

The public key is imported along with the private key unless `--no-public-key` is specified.

## 6.1 Verify the Private Key

```powershell
softhsm2-util --show-slots
```

Inspect token objects with OpenSC:

```powershell
pkcs11-tool `
    --module "C:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge-Dev" `
    --login `
    --pin 1234 `
    --list-objects
```

You should see the imported public and private key objects.

---

# 7. Import the X.509 Certificate

The certificate must be imported separately.

Use OpenSC's `pkcs11-tool`:

```powershell
pkcs11-tool `
    --module "C:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge-Dev" `
    --login `
    --pin 1234 `
    --write-object certforge-test-certificate.der `
    --type cert `
    --id 01 `
    --label "CertForge Test User"
```

The important requirement is that the certificate and private key use the same PKCS#11 object ID.

| Object | Type | ID | Label |
|---|---|---|---|
| Private key | Private key | `01` | CertForge Test User |
| Public key | Public key | `01` | CertForge Test User |
| Certificate | X.509 certificate | `01` | CertForge Test User |

Matching object IDs allow the application and DSS to associate the certificate with its corresponding private key.

## 7.1 Verify All Objects

```powershell
pkcs11-tool `
    --module "C:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge-Dev" `
    --login `
    --pin 1234 `
    --list-objects
```

Expected object types:

```text
Public Key Object
Private Key Object
Certificate Object
```

Verify the certificate specifically:

```powershell
pkcs11-tool `
    --module "C:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge-Dev" `
    --login `
    --pin 1234 `
    --list-objects `
    --type cert
```

Verify the private key:

```powershell
pkcs11-tool `
    --module "C:\SoftHSM2\lib\softhsm2-x64.dll" `
    --token-label "CertForge-Dev" `
    --login `
    --pin 1234 `
    --list-objects `
    --type privkey
```

---

# 8. Configure CertForge to Use SoftHSM2

Update the PKCS#11 library path in the application.

For the current implementation:

```java
private static String library() {
    return "C:/SoftHSM2/lib/softhsm2-x64.dll";
}
```

The path must match the actual installation.

The current `Pkcs11Discovery` implementation discovers certificates from all initialized tokens with present slots.

Ensure that the SoftHSM2 configuration environment variable is available to the process running CertForge.

Example:

```powershell
$env:SOFTHSM2_CONF = "C:\certforge\softhsm\softhsm2.conf"

mvn compile
```

## 8.1 Run CertForge

Light theme:

```powershell
mvn exec:java `
    -Dexec.mainClass="dev.certforge.agent.Agent" `
    -Dexec.jvmArgs="-Dcertforge.theme=light"
```

Dark theme:

```powershell
mvn exec:java `
    -Dexec.mainClass="dev.certforge.agent.Agent" `
    -Dexec.jvmArgs="-Dcertforge.theme=dark"
```

System theme:

```powershell
mvn exec:java `
    -Dexec.mainClass="dev.certforge.agent.Agent" `
    -Dexec.jvmArgs="-Dcertforge.theme=system"
```

These commands require the Maven Exec Plugin to be configured in `pom.xml`. Alternatively, run `Agent.main()` directly from IntelliJ with the appropriate VM options.

## 8.2 Expected Application Behavior

When CertForge starts:

1. The PKCS#11 module is loaded.
2. Initialized token slots are discovered.
3. Certificates are enumerated.
4. The CertForge Test User certificate appears in the identity selection screen.
5. The user selects the identity.
6. CertForge initializes DSS using the selected token slot.
7. The user enters the SoftHSM2 User PIN.
8. The application performs a signing operation.
9. The signature is verified against the certificate's public key.

Expected certificate identity:

```text
CertForge Test User
```

Expected token:

```text
CertForge-Dev
```

Expected PIN:

```text
1234
```

---

# 9. Reset or Recreate the Development Token

Sometimes it is useful to start with an empty token.

**Warning:** Reinitializing a token erases its existing objects.

First, inspect available slots:

```powershell
softhsm2-util --show-slots
```

Reinitialize the existing token:

```powershell
softhsm2-util --init-token `
    --token "CertForge-Dev" `
    --label "CertForge-Dev" `
    --so-pin 5678 `
    --pin 1234
```

Then repeat the key and certificate import steps.

Alternatively, create a fresh development token:

```powershell
softhsm2-util --init-token `
    --free `
    --label "CertForge-Dev-New" `
    --so-pin 5678 `
    --pin 1234
```

Do not delete the entire token storage directory while SoftHSM2 or CertForge is using it.

---

# 10. Common SoftHSM2 Commands

| Command | Purpose |
|---|---|
| `softhsm2-util --version` | Check SoftHSM2 version |
| `softhsm2-util --show-slots` | Show available slots and tokens |
| `softhsm2-util --init-token --free --label "CertForge-Dev"` | Initialize a new token |
| `softhsm2-util --import key.p8 --token "CertForge-Dev" --label "Test Key" --id 01 --pin 1234` | Import a PKCS#8 key pair |
| `pkcs11-tool --list-slots` | List PKCS#11 slots |
| `pkcs11-tool --list-objects` | List token objects |
| `pkcs11-tool --list-objects --type cert` | List certificates |
| `pkcs11-tool --list-objects --type privkey --login` | List private keys |
| `pkcs11-tool --test --login` | Test PKCS#11 operations |

For OpenSC commands, always specify the SoftHSM2 module when multiple PKCS#11 modules are installed.

---

# 11. Common Maven Commands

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

# 12. Common Git Commands

```bash
git status
git diff
git add .
git commit -m "Improve desktop UI"
git log --oneline -10
git pull
```

---

# 13. UI Development Guidelines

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

Typography:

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

# 14. Troubleshooting

## SoftHSM2 cannot find its token

Verify:

```powershell
$env:SOFTHSM2_CONF
softhsm2-util --show-slots
```

Ensure the same configuration file is used for token initialization and application execution.

## PKCS#11 module cannot be loaded

Verify:

- The DLL exists.
- The JVM and native library architectures match.
- The native library dependencies are available.
- The path is correct.

A 64-bit JVM requires compatible 64-bit native libraries.

## Certificate appears but signing fails

Check:

- A private key exists in the token.
- The certificate and private key have matching CKA_ID values.
- The private key supports signing.
- The User PIN is correct.
- The token is initialized.
- DSS can retrieve the corresponding private key entry.

## Certificate is not discovered

Inspect the certificate object:

```powershell
pkcs11-tool --module "C:\SoftHSM2\lib\softhsm2-x64.dll" --token-label "CertForge-Dev" --login --pin 1234 --list-objects --type cert
```

Check that the certificate is an X.509 certificate object.

## Signature verification fails

Verify that:

- The correct certificate is selected.
- The correct public/private key pair is installed.
- The signing digest and verification algorithm are compatible.
- The data supplied for verification is identical to the data originally signed.

## Fonts are missing

Inspect the packaged JAR:

```powershell
jar tf target/agent-1.0-SNAPSHOT.jar
```

Confirm the Poppins font resources are present.

---

# 15. Development Security Guidelines

- Never use development PINs in production.
- Never commit real private keys or production certificates.
- Do not log PINs or private key material.
- Clear sensitive PIN arrays after use.
- Keep private keys inside the token wherever possible.
- Use dedicated development tokens.
- Do not reuse development credentials for hardware tokens.
- Treat SoftHSM2 as a testing environment, not a hardware security boundary.
- Preserve the distinction between certificate discovery and private-key availability.

The generated test private key exists temporarily on disk before import. Delete the temporary private-key files after successful import if they are no longer needed.

---

# 16. Current Development Scope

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
- SoftHSM2 utility documentation: https://github.com/disig/SoftHSM2-for-Windows/blob/master/SoftHSM/misc/softhsm2-util.txt
- OpenSC: https://github.com/OpenSC/OpenSC
- OpenSC PKCS#11 usage: https://github.com/OpenSC/OpenSC/wiki/Using-pkcs11-tool-and-OpenSSL
- EU DSS: https://github.com/esig/dss
- FlatLaf: https://www.formdev.com/flatlaf/
- Poppins: https://fonts.google.com/specimen/Poppins

Retain applicable third-party license and attribution notices when redistributing CertForge.