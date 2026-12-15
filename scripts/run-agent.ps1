<# Runs the agent. Use -Dev to run against the SoftHSM2 token from setup-softhsm.ps1. #>
param(
    [switch]$Dev,
    [ValidateSet('system', 'light', 'dark')][string]$Theme = 'system'
)
$root = Split-Path $PSScriptRoot
$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) { throw 'Java 25 or newer is required. Install a JDK and add its bin folder to PATH.' }
$maven = Get-Command mvn -ErrorAction SilentlyContinue
if (-not $maven) { throw 'Maven 3.9 or newer is required. Install Maven and add it to PATH.' }
if ($Dev) {
    $environmentScript = Join-Path $root '.dev\env.ps1'
    if (-not (Test-Path $environmentScript)) { throw 'Run scripts\setup-softhsm.ps1 first.' }
    . $environmentScript
}
Push-Location $root
try {
    & $maven.Source compile exec:exec "-Dcertforge.theme=$Theme"
    if ($LASTEXITCODE -ne 0) { throw "Maven failed with exit code $LASTEXITCODE." }
} finally { Pop-Location }
