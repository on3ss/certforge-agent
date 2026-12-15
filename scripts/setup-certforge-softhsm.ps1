
[CmdletBinding()]
param(
    [string] $TokenLabel = "CertForge Dev",
    [string] $KeyAlias = "certforge-test",
    [string] $Subject = "CN=CertForge Test User, OU=Development, O=CertForge",
    [int] $KeySize = 2048,
    [int] $ValidityDays = 365
)

$ErrorActionPreference = "Stop"

# ------------------------------------------------------------
# 1. Resolve paths and tools
# ------------------------------------------------------------

$Root = if ($env:CERTFORGE_SOFTHSM_ROOT) {
    $env:CERTFORGE_SOFTHSM_ROOT
} else {
    Join-Path $PSScriptRoot "softhsm"
}

$SoftHsmHome = $env:CERTFORGE_SOFTHSM_HOME

if (-not $SoftHsmHome) {
    $util = Get-Command softhsm2-util.exe -ErrorAction Stop
    $SoftHsmHome = Split-Path (Split-Path $util.Source -Parent) -Parent
}

$SoftHsmUtil = (Get-Command softhsm2-util.exe -ErrorAction Stop).Source
$Keytool = if ($env:JAVA_HOME) {
    Join-Path $env:JAVA_HOME "bin\keytool.exe"
} else {
    (Get-Command keytool.exe -ErrorAction Stop).Source
}

$Pkcs11Tool = (Get-Command pkcs11-tool.exe -ErrorAction SilentlyContinue).Source

$SoftHsmLibrary = Join-Path $SoftHsmHome "lib\softhsm2-x64.dll"

if (-not (Test-Path $SoftHsmLibrary)) {
    throw "SoftHSM library not found: $SoftHsmLibrary"
}

$TokenDirectory = Join-Path $Root "tokens"
$ConfigFile = Join-Path $Root "softhsm2.conf"
$Pkcs11Config = Join-Path $Root "softhsm-pkcs11.cfg"

New-Item -ItemType Directory -Force -Path $TokenDirectory | Out-Null

# ------------------------------------------------------------
# 2. Configure SoftHSM
# ------------------------------------------------------------

@"
directories.tokendir = $($TokenDirectory.Replace('\', '/'))
objectstore.backend = file
log.level = INFO
slots.removable = false
"@ | Set-Content $ConfigFile -Encoding ASCII

$PreviousConfig = $env:SOFTHSM2_CONF

try {
    $env:SOFTHSM2_CONF = $ConfigFile

    Write-Host "SoftHSM: $SoftHsmHome"
    Write-Host "Data:    $Root"

    # --------------------------------------------------------
    # 3. Find existing token
    # --------------------------------------------------------

    function Get-TokenSlot {
        $output = & $SoftHsmUtil --show-slots 2>&1

        if ($LASTEXITCODE -ne 0) {
            throw "Unable to read SoftHSM slots."
        }

        $content = $output -join "`n"
        $blocks = [regex]::Split(
                $content,
                '(?m)(?=^Slot[ \t]+\d+[ \t]*$)'
        )

        $slots = @()

        foreach ($block in $blocks) {
            $slot = [regex]::Match(
                    $block,
                    '(?m)^Slot[ \t]+(\d+)[ \t]*$'
            )

            $initialized = [regex]::IsMatch(
                    $block,
                    '(?m)^[ \t]*Initialized:[ \t]*yes[ \t]*$'
            )

            $label = [regex]::Match(
                    $block,
                    '(?m)^[ \t]*Label:[ \t]*(.*?)[ \t]*$'
            )

            if (
            $slot.Success -and
                    $initialized -and
                    $label.Success -and
                    $label.Groups[1].Value.Trim() -eq $TokenLabel
            ) {
                $slots += [long]$slot.Groups[1].Value
            }
        }

        if ($slots.Count -gt 1) {
            throw "Multiple initialized tokens found with label '$TokenLabel'."
        }

        if ($slots.Count -eq 1) {
            return $slots[0]
        }

        return $null
    }

    $SlotId = Get-TokenSlot

    if ($null -eq $SlotId) {
        if (@(Get-ChildItem $TokenDirectory -Force).Count -gt 0) {
            throw "Token directory contains data, but token '$TokenLabel' was not found. Refusing to initialize."
        }

        Write-Host "Initializing token '$TokenLabel'..." -ForegroundColor Yellow

        & $SoftHsmUtil --init-token --free --label $TokenLabel

        if ($LASTEXITCODE -ne 0) {
            throw "Token initialization failed."
        }

        $SlotId = Get-TokenSlot

        if ($null -eq $SlotId) {
            throw "Unable to locate the newly initialized token."
        }
    } else {
        Write-Host "Reusing token '$TokenLabel' in slot $SlotId." -ForegroundColor Green
    }

    # --------------------------------------------------------
    # 4. Generate SunPKCS11 configuration
    # --------------------------------------------------------

    @"
name = CertForgeSoftHSM
library = $($SoftHsmLibrary.Replace('\', '/'))
slot = $SlotId
"@ | Set-Content $Pkcs11Config -Encoding ASCII

    # --------------------------------------------------------
    # 5. Check / generate key pair and certificate
    # --------------------------------------------------------

    Write-Host "Checking key alias '$KeyAlias'..."

    & $Keytool `
        -list `
        -keystore NONE `
        -storetype PKCS11 `
        -providerClass sun.security.pkcs11.SunPKCS11 `
        -providerArg $Pkcs11Config

    if ($LASTEXITCODE -ne 0) {
        throw "Unable to access token keystore. Check the User PIN and PKCS#11 configuration."
    }

    # Query the specific alias. keytool prompts for the PIN if required.
    $aliasOutput = & $Keytool `
        -list `
        -alias $KeyAlias `
        -keystore NONE `
        -storetype PKCS11 `
        -providerClass sun.security.pkcs11.SunPKCS11 `
        -providerArg $Pkcs11Config 2>&1

    $aliasExists = $LASTEXITCODE -eq 0

    if ($aliasExists) {
        Write-Host "Key alias already exists. Skipping generation." -ForegroundColor Green
    } else {
        Write-Host "Generating RSA key pair and self-signed certificate..."

        & $Keytool `
            -genkeypair `
            -alias $KeyAlias `
            -keyalg RSA `
            -keysize $KeySize `
            -sigalg SHA256withRSA `
            -dname $Subject `
            -validity $ValidityDays `
            -keystore NONE `
            -storetype PKCS11 `
            -providerClass sun.security.pkcs11.SunPKCS11 `
            -providerArg $Pkcs11Config

        if ($LASTEXITCODE -ne 0) {
            throw "Key generation failed."
        }
    }

    # --------------------------------------------------------
    # 6. Verify certificate
    # --------------------------------------------------------

    & $Keytool `
        -list -v `
        -alias $KeyAlias `
        -keystore NONE `
        -storetype PKCS11 `
        -providerClass sun.security.pkcs11.SunPKCS11 `
        -providerArg $Pkcs11Config

    if ($LASTEXITCODE -ne 0) {
        throw "Certificate verification failed."
    }

    # --------------------------------------------------------
    # 7. Inspect PKCS#11 objects
    # --------------------------------------------------------

    if ($Pkcs11Tool) {
        & $Pkcs11Tool `
            --module $SoftHsmLibrary `
            --token-label $TokenLabel `
            --login `
            --list-objects

        if ($LASTEXITCODE -ne 0) {
            throw "PKCS#11 object inspection failed."
        }
    }

    Write-Host ""
    Write-Host "SoftHSM provisioning complete." -ForegroundColor Green
    Write-Host "Token:  $TokenLabel"
    Write-Host "Slot:   $SlotId"
    Write-Host "Alias:  $KeyAlias"
    Write-Host "Config: $Pkcs11Config"

} finally {
    if ($null -eq $PreviousConfig) {
        Remove-Item Env:\SOFTHSM2_CONF -ErrorAction SilentlyContinue
    } else {
        $env:SOFTHSM2_CONF = $PreviousConfig
    }
}
