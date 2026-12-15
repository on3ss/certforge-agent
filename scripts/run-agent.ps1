<# Runs the agent. Use -Dev to run against the SoftHSM2 token from setup-softhsm.ps1. #>
param(
    [switch]$Dev,
    [ValidateSet('system', 'light', 'dark')][string]$Theme = 'system'
)
$root = Split-Path $PSScriptRoot
if ($Dev) {
    $env = Join-Path $root '.dev\env.ps1'
    if (-not (Test-Path $env)) { throw 'Run scripts\setup-softhsm.ps1 first.' }
    . $env
}
Push-Location $root
try { mvn -q compile exec:exec "-Dcertforge.theme=$Theme" } finally { Pop-Location }