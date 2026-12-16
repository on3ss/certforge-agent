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

$root = Split-Path $PSScriptRoot
$wrapper = Join-Path $root 'mvnw.cmd'
$wrapperProperties = Join-Path $root '.mvn\wrapper\maven-wrapper.properties'
$wrapperOk = (Test-Path -LiteralPath $wrapper -PathType Leaf) -and
             (Test-Path -LiteralPath $wrapperProperties -PathType Leaf)
if ($wrapperOk) {
    $distributionUrl = (Get-Content -LiteralPath $wrapperProperties | Where-Object { $_ -match '^distributionUrl=' } | Select-Object -First 1) -replace '^distributionUrl=', ''
    $mavenVersion = [regex]::Match($distributionUrl, 'apache-maven-(?<version>\d+\.\d+\.\d+)-bin\.zip').Groups['version'].Value
    $wrapperOk = [bool]$mavenVersion
    Write-Check 'Maven Wrapper' $wrapperOk "configured for Maven $mavenVersion; downloaded on first use"
} else {
    Write-Check 'Maven Wrapper' $false 'wrapper scripts or .mvn\wrapper\maven-wrapper.properties are missing'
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

if (-not $javaOk -or -not $wrapperOk) { exit 1 }
