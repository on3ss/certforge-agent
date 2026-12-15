<# Checks the local tools and development token configuration. #>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Continue'
$failed = $false

function Write-Check([string]$label, [bool]$ok, [string]$detail) {
    $color = if ($ok) { 'Green' } else { 'Red' }
    $mark = if ($ok) { 'OK' } else { 'MISSING' }
    Write-Host "[$mark] $label - $detail" -ForegroundColor $color
}

$java = Get-Command java -ErrorAction SilentlyContinue
if ($java) {
    $versionOutput = (& $java.Source -version 2>&1 | Out-String)
    $version = [regex]::Match($versionOutput, 'version "(?<version>\d+)').Groups['version'].Value
    $javaOk = $version -and [int]$version -ge 25
    Write-Check 'Java' $javaOk "found $($versionOutput.Trim() -split "`n" | Select-Object -First 1)"
} else {
    $javaOk = $false
    Write-Check 'Java' $false 'install JDK 25 or newer and add its bin folder to PATH'
}

$maven = Get-Command mvn -ErrorAction SilentlyContinue
if ($maven) {
    $mavenOutput = (& $maven.Source -version 2>&1 | Out-String)
    $mavenVersion = [regex]::Match($mavenOutput, 'Apache Maven (?<version>\d+\.\d+)').Groups['version'].Value
    $mavenOk = $mavenVersion -and [version]$mavenVersion -ge [version]'3.9'
    Write-Check 'Maven' $mavenOk "found Maven $mavenVersion (3.9 or newer required)"
} else {
    $mavenOk = $false
    Write-Check 'Maven' $false 'install Maven 3.9 or newer and add it to PATH'
}

$libraryPaths = @($env:CERTFORGE_PKCS11_LIBS -split ';' | Where-Object { $_ })
if ($libraryPaths.Count -gt 0) {
    $missing = @($libraryPaths | Where-Object { -not (Test-Path -LiteralPath $_ -PathType Leaf) })
    $tokenOk = $missing.Count -eq 0
    $detail = if ($tokenOk) { "$($libraryPaths.Count) PKCS#11 library path(s) configured" }
              else { "missing: $($missing -join ', ')" }
    Write-Check 'PKCS#11' $tokenOk $detail
} else {
    Write-Host '[INFO] PKCS#11 - CERTFORGE_PKCS11_LIBS is unset; built-in Windows locations will be checked at runtime.' -ForegroundColor Cyan
}

$softHsmConf = $env:SOFTHSM2_CONF
if ($softHsmConf) {
    Write-Check 'SoftHSM2' (Test-Path -LiteralPath $softHsmConf -PathType Leaf) "config: $softHsmConf"
} else {
    Write-Host '[INFO] SoftHSM2 - not configured; run scripts\setup-softhsm.ps1 for the development token.' -ForegroundColor Cyan
}

if (-not $javaOk -or -not $mavenOk) { exit 1 }
