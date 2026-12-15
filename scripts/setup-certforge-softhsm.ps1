
<#
.SYNOPSIS
    Provisions a CertForge development token in the default SoftHSM2
    token storage directory.

.DESCRIPTION
    - Detects SoftHSM2 installation and required tools.
    - Uses the default SoftHSM2 token directory.
    - Creates the SoftHSM configuration if it does not exist.
    - Initializes a token if one does not already exist.
    - Generates a PKCS#11 configuration for Java.
    - Creates an RSA key pair and self-signed certificate if the alias
      does not already exist.
    - Verifies the certificate using keytool.
    - Optionally lists PKCS#11 objects using OpenSC.

.NOTES
    Environment variables:
      CERTFORGE_SOFTHSM_HOME  SoftHSM installation directory.
      JAVA_HOME               JDK installation directory.

    SOFTHSM2_CONF is managed by this script for the current process.

    Default paths:
      E:\SoftHSM2
      E:\SoftHSM2\etc\softhsm2.conf
      E:\SoftHSM2\var\softhsm2\tokens
#>

[CmdletBinding()]
param(
    [string]$SoftHsmHome = $env:CERTFORGE_SOFTHSM_HOME,

    [string]$TokenLabel = "CertForge Dev",

    [string]$Alias = "certforge-test",

    [string]$DistinguishedName =
    "CN=CertForge Test User, OU=Development, O=CertForge",

    [ValidateSet(2048, 3072, 4096)]
    [int]$KeySize = 2048,

    [ValidateRange(1, 36500)]
    [int]$ValidityDays = 3650,

    [switch]$SkipOpenSc
)

Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

# ---------------------------------------------------------------------
# Utility functions
# ---------------------------------------------------------------------

function Write-Section {
    param([string]$Message)

    Write-Host ""
    Write-Host "========================================" -ForegroundColor Cyan
    Write-Host " $Message" -ForegroundColor Cyan
    Write-Host "========================================" -ForegroundColor Cyan
}

function Write-Step {
    param([string]$Message)

    Write-Host ""
    Write-Host ">> $Message" -ForegroundColor Yellow
}

function Write-Success {
    param([string]$Message)

    Write-Host "[OK] $Message" -ForegroundColor Green
}

function Write-WarningMessage {
    param([string]$Message)

    Write-Host "[WARN] $Message" -ForegroundColor Yellow
}

function Resolve-Executable {
    param(
        [string]$Name,
        [string[]]$Candidates = @()
    )

    foreach ($candidate in $Candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate -PathType Leaf)) {
            return (Resolve-Path -LiteralPath $candidate).Path
        }
    }

    $command = Get-Command $Name -ErrorAction SilentlyContinue

    if ($command) {
        return $command.Source
    }

    return $null
}

function Invoke-External {
    param(
        [Parameter(Mandatory)]
        [string]$Executable,

        [string[]]$Arguments = @(),

        [string]$Description = "External command"
    )

    Write-Host ""
    Write-Host "> $Description" -ForegroundColor DarkGray

    # Do not pipe or redirect output here.
    # Native stderr must remain connected to the console because tools
    # such as keytool and pkcs11-tool may prompt for PINs through stderr.
    & $Executable @Arguments

    $exitCode = $LASTEXITCODE

    if ($exitCode -ne 0) {
        throw "$Description failed with exit code $exitCode."
    }
}

function Convert-ToForwardSlash {
    param([string]$Path)

    return $Path.Replace("\", "/")
}

function Get-TokenSlot {
    param(
        [Parameter(Mandatory)]
        [string]$SoftHsmUtil,

        [Parameter(Mandatory)]
        [string]$Label
    )

    $output = & $SoftHsmUtil --show-slots 2>&1

    if ($LASTEXITCODE -ne 0) {
        throw "Unable to retrieve SoftHSM slots."
    }

    $content = $output -join "`n"

    # Match each slot block and identify the initialized token by label.
    $matches = [regex]::Matches(
            $content,
            '(?ms)^Slot\s+(\d+)\s*$([\s\S]*?)(?=^Slot\s+\d+\s*$|\z)'
    )

    foreach ($match in $matches) {
        $slotId = [long]$match.Groups[1].Value
        $block = $match.Groups[2].Value

        if (
        $block -match '(?im)Initialized:\s+yes' -and
                $block -match ('(?im)Label:\s*' + [regex]::Escape($Label) + '\s*$')
        ) {
            return $slotId
        }
    }

    return $null
}

function Test-KeyAliasExists {
    param(
        [Parameter(Mandatory)]
        [string]$Keytool,

        [Parameter(Mandatory)]
        [string]$ProviderConfig,

        [Parameter(Mandatory)]
        [string]$Alias
    )

    $arguments = @(
        "-list",
        "-keystore", "NONE",
        "-storetype", "PKCS11",
        "-providerClass", "sun.security.pkcs11.SunPKCS11",
        "-providerArg", $ProviderConfig
    )

    Write-Host ""
    Write-Host "Checking for alias '$Alias'..." -ForegroundColor DarkGray

    # Capture stdout only. Do NOT redirect stderr.
    # keytool's interactive PIN prompt may be written to stderr.
    $output = & $Keytool @arguments
    $exitCode = $LASTEXITCODE

    if ($exitCode -ne 0) {
        throw "Unable to inspect the PKCS#11 token using keytool. Exit code: $exitCode"
    }

    $content = $output -join "`n"
    $escapedAlias = [regex]::Escape($Alias)

    return [regex]::IsMatch(
            $content,
            "(?im)^[ \t]*$escapedAlias[ \t]*,"
    )
}

# ---------------------------------------------------------------------
# Resolve installation and tool paths
# ---------------------------------------------------------------------

Write-Section "CertForge SoftHSM provisioning"

Write-Step "Checking prerequisites..."

if (-not $SoftHsmHome) {
    $SoftHsmHome = "E:\SoftHSM2"
}

$SoftHsmHome = [System.IO.Path]::GetFullPath($SoftHsmHome)

if (-not (Test-Path -LiteralPath $SoftHsmHome -PathType Container)) {
    throw "SoftHSM installation directory not found: $SoftHsmHome"
}

$SoftHsmConfigDirectory = Join-Path $SoftHsmHome "etc"
$SoftHsmConfig = Join-Path $SoftHsmConfigDirectory "softhsm2.conf"

$TokenDirectory = Join-Path $SoftHsmHome "var\softhsm2\tokens"

$SoftHsmLibraryCandidates = @(
    (Join-Path $SoftHsmHome "lib\softhsm2-x64.dll"),
    (Join-Path $SoftHsmHome "lib\softhsm2.dll")
)

$SoftHsmLibrary = $SoftHsmLibraryCandidates |
        Where-Object {
            Test-Path -LiteralPath $_ -PathType Leaf
        } |
        Select-Object -First 1

if (-not $SoftHsmLibrary) {
    throw "SoftHSM2 PKCS#11 library not found under $SoftHsmHome."
}

$SoftHsmUtilCandidates = @(
    (Join-Path $SoftHsmHome "bin\softhsm2-util.exe"),
    (Join-Path $SoftHsmHome "softhsm2-util.exe")
)

$SoftHsmUtil = Resolve-Executable `
    -Name "softhsm2-util.exe" `
    -Candidates $SoftHsmUtilCandidates

if (-not $SoftHsmUtil) {
    throw "softhsm2-util.exe was not found."
}

if (-not $env:JAVA_HOME) {
    throw "JAVA_HOME is not set. Configure JAVA_HOME to point to your JDK."
}

$Keytool = Resolve-Executable `
    -Name "keytool.exe" `
    -Candidates @(
    (Join-Path $env:JAVA_HOME "bin\keytool.exe")
)

if (-not $Keytool) {
    throw "keytool.exe was not found. Check JAVA_HOME."
}

$OpenScTool = Resolve-Executable `
    -Name "pkcs11-tool.exe" `
    -Candidates @(
    (Join-Path $env:ProgramFiles "OpenSC Project\OpenSC\tools\pkcs11-tool.exe"),
    (Join-Path $env:ProgramFiles "OpenSC Project\OpenSC\bin\pkcs11-tool.exe")
)

Write-Success "SoftHSM home: $SoftHsmHome"
Write-Success "PKCS#11 library: $SoftHsmLibrary"
Write-Success "SoftHSM utility: $SoftHsmUtil"
Write-Success "JDK keytool: $Keytool"
Write-Success "Token directory: $TokenDirectory"

# ---------------------------------------------------------------------
# Configure SoftHSM
# ---------------------------------------------------------------------

Write-Step "Preparing the default SoftHSM configuration..."

New-Item -ItemType Directory -Force -Path $SoftHsmConfigDirectory |
        Out-Null

New-Item -ItemType Directory -Force -Path $TokenDirectory |
        Out-Null

if (Test-Path -LiteralPath $SoftHsmConfig) {
    $existingConfig = Get-Content -LiteralPath $SoftHsmConfig -Raw

    $expectedTokenDirectory = $TokenDirectory.Replace("\", "/")

    if (
    $existingConfig -notmatch
            ('(?m)^\s*directories\.tokendir\s*=\s*' +
                    [regex]::Escape($expectedTokenDirectory) +
                    '\s*$') -and
            $existingConfig -notmatch
                    ('(?m)^\s*directories\.tokendir\s*=\s*' +
                            [regex]::Escape($TokenDirectory) +
                            '\s*$')
    ) {
        $backup = "$SoftHsmConfig.$(Get-Date -Format 'yyyyMMddHHmmss').bak"

        Copy-Item -LiteralPath $SoftHsmConfig -Destination $backup

        Write-WarningMessage "Existing configuration uses a different token directory."
        Write-WarningMessage "Backup created: $backup"

        $configContent = @"
# CertForge SoftHSM2 configuration
directories.tokendir = $TokenDirectory
objectstore.backend = file
log.level = INFO
"@

        Set-Content -LiteralPath $SoftHsmConfig -Value $configContent -Encoding ASCII

        Write-Success "Updated SoftHSM configuration."
    }
    else {
        Write-Success "Existing SoftHSM configuration already uses the default token directory."
    }
}
else {
    $configContent = @"
# CertForge SoftHSM2 configuration
directories.tokendir = $TokenDirectory
objectstore.backend = file
log.level = INFO
"@

    Set-Content -LiteralPath $SoftHsmConfig -Value $configContent -Encoding ASCII

    Write-Success "Created SoftHSM configuration."
}

# Use this configuration for all SoftHSM processes launched by this script.
$previousSoftHsmConf = $env:SOFTHSM2_CONF
$env:SOFTHSM2_CONF = $SoftHsmConfig

# ---------------------------------------------------------------------
# Provision token and certificate
# ---------------------------------------------------------------------

try {

    # ---------------------------------------------------------------
    # Find or initialize token
    # ---------------------------------------------------------------

    Write-Step "Looking for token '$TokenLabel'..."

    $slotId = Get-TokenSlot `
        -SoftHsmUtil $SoftHsmUtil `
        -Label $TokenLabel

    if ($null -eq $slotId) {

        $tokenFiles = @(
            Get-ChildItem -LiteralPath $TokenDirectory -Force -ErrorAction Stop
        )

        if ($tokenFiles.Count -gt 0) {
            throw @"
The default token directory contains data, but token '$TokenLabel'
was not found.

No token will be initialized automatically to avoid overwriting
or mixing existing token data.

Inspect the directory before proceeding:
$TokenDirectory
"@
        }

        Write-WarningMessage "Token not found. Initializing a new token."

        Write-Host ""
        Write-Host "You will be prompted to enter:" -ForegroundColor Yellow
        Write-Host "  1. Security Officer (SO) PIN"
        Write-Host "  2. User PIN"
        Write-Host ""

        Invoke-External `
            -Executable $SoftHsmUtil `
            -Arguments @(
            "--init-token",
            "--free",
            "--label", $TokenLabel
        ) `
            -Description "Initialize SoftHSM token"

        $slotId = Get-TokenSlot `
            -SoftHsmUtil $SoftHsmUtil `
            -Label $TokenLabel

        if ($null -eq $slotId) {
            throw "Token initialization completed, but token '$TokenLabel' could not be located."
        }
    }

    Write-Success "Token found: $TokenLabel"
    Write-Success "Token slot: $slotId"

    # ---------------------------------------------------------------
    # Generate Java SunPKCS11 provider configuration
    # ---------------------------------------------------------------

    Write-Step "Generating Java PKCS#11 configuration..."

    $ProviderConfig = Join-Path $PSScriptRoot "softhsm-pkcs11.cfg"

    $libraryPath = Convert-ToForwardSlash $SoftHsmLibrary

    $providerContent = @"
name = CertForgeSoftHSM
library = $libraryPath
slot = $slotId
"@

    Set-Content `
        -LiteralPath $ProviderConfig `
        -Value $providerContent `
        -Encoding ASCII

    Write-Success "Provider configuration: $ProviderConfig"

    # ---------------------------------------------------------------
    # Check certificate alias
    # ---------------------------------------------------------------

    Write-Step "Checking for certificate alias '$Alias'..."

    $aliasExists = Test-KeyAliasExists `
        -Keytool $Keytool `
        -ProviderConfig $ProviderConfig `
        -Alias $Alias

    if ($aliasExists) {
        Write-Success "Alias '$Alias' already exists. Skipping key generation."
    }
    else {

        Write-Step "Generating RSA key pair and self-signed certificate..."

        Write-Host ""
        Write-Host "keytool will request the token User PIN." -ForegroundColor Yellow

        Invoke-External `
            -Executable $Keytool `
            -Arguments @(
                    "-genkeypair",
                    "-alias", $Alias,
                    "-keyalg", "RSA",
                    "-keysize", "$KeySize",
                    "-sigalg", "SHA256withRSA",
                    "-dname", $DistinguishedName,
                    "-validity", "$ValidityDays",
                    "-ext", "KU=digitalSignature,nonRepudiation",
                    "-keystore", "NONE",
                    "-storetype", "PKCS11",
                    "-providerClass", "sun.security.pkcs11.SunPKCS11",
                    "-providerArg", $ProviderConfig
                ) `
            -Description "Generate token key pair and certificate"

        Write-Success "Key pair and certificate generated."
    }

    # ---------------------------------------------------------------
    # Verify certificate
    # ---------------------------------------------------------------

    Write-Step "Verifying certificate in SoftHSM..."

    $verifyArguments = @(
        "-list",
        "-v",
        "-alias", $Alias,
        "-keystore", "NONE",
        "-storetype", "PKCS11",
        "-providerClass", "sun.security.pkcs11.SunPKCS11",
        "-providerArg", $ProviderConfig
    )

    Invoke-External `
        -Executable $Keytool `
        -Arguments $verifyArguments `
        -Description "Verify certificate using keytool"

    Write-Success "Certificate verification completed."

    # ---------------------------------------------------------------
    # Optional OpenSC inspection
    # ---------------------------------------------------------------

    if (-not $SkipOpenSc) {

        if ($OpenScTool) {

            Write-Step "Listing PKCS#11 objects using OpenSC..."

            Write-Host ""
            Write-Host "OpenSC will request the token User PIN." -ForegroundColor Yellow

            Invoke-External `
                -Executable $OpenScTool `
                -Arguments @(
                "--module", $SoftHsmLibrary,
                "--token-label", $TokenLabel,
                "--login",
                "--list-objects"
            ) `
                -Description "Inspect PKCS#11 token objects"

            Write-Success "OpenSC inspection completed."
        }
        else {
            Write-WarningMessage "OpenSC pkcs11-tool.exe was not found. Skipping object inspection."
        }
    }

    # ---------------------------------------------------------------
    # Summary
    # ---------------------------------------------------------------

    Write-Section "Provisioning completed"

    Write-Success "SoftHSM home: $SoftHsmHome"
    Write-Success "Configuration: $SoftHsmConfig"
    Write-Success "Token directory: $TokenDirectory"
    Write-Success "Token label: $TokenLabel"
    Write-Success "Token slot: $slotId"
    Write-Success "PKCS#11 library: $SoftHsmLibrary"
    Write-Success "Provider config: $ProviderConfig"
    Write-Success "Certificate alias: $Alias"

    Write-Host ""
    Write-Host "CertForge PKCS#11 library configuration:" -ForegroundColor Cyan
    Write-Host "`$env:CERTFORGE_PKCS11_LIBS = `"$SoftHsmLibrary`""

    Write-Host ""
    Write-Host "CertForge is ready to use the provisioned token."

}
finally {

    # Restore the previous process-level configuration.
    if ($null -eq $previousSoftHsmConf) {
        Remove-Item Env:\SOFTHSM2_CONF -ErrorAction SilentlyContinue
    }
    else {
        $env:SOFTHSM2_CONF = $previousSoftHsmConf
    }
}
