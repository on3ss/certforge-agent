<#
.SYNOPSIS
    Creates an isolated SoftHSM2 development token with a signing certificate.
.DESCRIPTION
    Everything lives in <repo>\.dev\softhsm, so your other SoftHSM2 tokens are untouched.
    Safe to re-run; use -Reset to start over. Writes .dev\env.ps1 for the agent and tests.
    Development only: the PINs are passed on the command line.
#>
[CmdletBinding()]
param(
    [string]$SoftHsmHome = $env:CERTFORGE_SOFTHSM_HOME,
    [string]$TokenLabel  = 'CertForge Dev',
    [string]$Alias       = 'certforge-test',
    [string]$UserPin     = '1234',
    [string]$SoPin       = '5678',
    [switch]$Reset
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

function Step($m) { Write-Host ">> $m" -ForegroundColor Yellow }
function Find-Tool($name, $path) {
    if (Test-Path -LiteralPath $path) { return $path }
    $c = Get-Command $name -ErrorAction SilentlyContinue
    if ($c) { return $c.Source }
    throw "$name not found (looked in $path)."
}
function Invoke-Tool([string]$exe, [string[]]$arguments) {
    & $exe @arguments
    if ($LASTEXITCODE -ne 0) { throw "$([IO.Path]::GetFileName($exe)) failed (exit code $LASTEXITCODE)." }
}
function Get-Slot([string]$util, [string]$label) {
    $slot = $null
    foreach ($line in (& $util --show-slots)) {
        if ($line -match '^Slot\s+(\d+)\s*$') { $slot = [long]$Matches[1] }
        elseif ($line -match '^\s+Label:\s*(.*?)\s*$' -and $Matches[1] -eq $label) { return $slot }
    }
    return $null
}

# --- locate tools --------------------------------------------------------
if (-not $SoftHsmHome) {
    $onPath = Get-Command softhsm2-util -ErrorAction SilentlyContinue
    $SoftHsmHome = if ($onPath) { Split-Path (Split-Path $onPath.Source) } else { 'C:\SoftHSM2' }
}
$lib = Join-Path $SoftHsmHome 'lib\softhsm2-x64.dll'
if (-not (Test-Path -LiteralPath $lib)) { throw "SoftHSM2 library not found: $lib (use -SoftHsmHome)." }
$util = Find-Tool 'softhsm2-util' (Join-Path $SoftHsmHome 'bin\softhsm2-util.exe')
$javaBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin\keytool.exe' } else { 'keytool.exe' }
$keytool = Find-Tool 'keytool' $javaBin

# --- isolated store ------------------------------------------------------
$dev = Join-Path (Split-Path $PSScriptRoot) '.dev\softhsm'
if ($Reset -and (Test-Path $dev)) { Step "Removing $dev"; Remove-Item -Recurse -Force $dev }
New-Item -ItemType Directory -Force "$dev\tokens" | Out-Null
$conf = Join-Path $dev 'softhsm2.conf'
Set-Content -Encoding ascii $conf ("directories.tokendir = " + "$dev\tokens".Replace('\', '/') + "`nobjectstore.backend = file")
$env:SOFTHSM2_CONF = $conf

# --- token ---------------------------------------------------------------
Step "Token '$TokenLabel'"
$slot = Get-Slot $util $TokenLabel
if ($null -eq $slot) {
    Invoke-Tool $util @('--init-token', '--free', '--label', $TokenLabel, '--so-pin', $SoPin, '--pin', $UserPin)
    $slot = Get-Slot $util $TokenLabel
    if ($null -eq $slot) { throw 'Token was initialised but could not be found.' }
}

# --- certificate ---------------------------------------------------------
$provider = Join-Path $dev 'provider.cfg'
Set-Content -Encoding ascii $provider "name = CertForgeDev`nlibrary = $($lib.Replace('\', '/'))`nslot = $slot"
$store = @('-keystore', 'NONE', '-storetype', 'PKCS11', '-providerClass', 'sun.security.pkcs11.SunPKCS11',
'-providerArg', $provider, '-storepass', $UserPin)

$old = $ErrorActionPreference; $ErrorActionPreference = 'Continue'
& $keytool -list -alias $Alias @store *> $null
$exists = ($LASTEXITCODE -eq 0)
$ErrorActionPreference = $old

if ($exists) { Step "Alias '$Alias' already exists" }
else {
    Step "Generating key pair and certificate '$Alias'"
    Invoke-Tool $keytool (@('-genkeypair', '-alias', $Alias, '-keyalg', 'RSA', '-keysize', '2048',
    '-sigalg', 'SHA256withRSA', '-validity', '365', '-ext', 'KU=digitalSignature,nonRepudiation',
    '-dname', 'CN=CertForge Test User, OU=Development, O=CertForge') + $store)
}

# --- environment for the agent and tests ---------------------------------
$q = { param($s) "'" + $s.Replace("'", "''") + "'" }
Set-Content -Encoding ascii (Join-Path (Split-Path $dev) 'env.ps1') @(
    "`$env:SOFTHSM2_CONF = $(& $q $conf)"
    "`$env:CERTFORGE_PKCS11_LIBS = $(& $q $lib)"
    "`$env:CERTFORGE_TEST_PIN = $(& $q $UserPin)"
)
Write-Host "[OK] Token '$TokenLabel' (slot $slot), PIN $UserPin. Next: . .\.dev\env.ps1" -ForegroundColor Green