<# Runs the agent. Use -Dev to run against the SoftHSM2 token from setup-softhsm.ps1. #>
param(
    [switch]$Dev,
    [ValidateSet('system', 'light', 'dark')][string]$Theme = 'system'
)
$root = Split-Path $PSScriptRoot
$java = Get-Command java -ErrorAction SilentlyContinue
if (-not $java) { throw 'Java 25 or newer is required. Install a JDK and add its bin folder to PATH.' }
$mavenWrapper = Join-Path $root 'mvnw.cmd'
if (-not (Test-Path -LiteralPath $mavenWrapper -PathType Leaf)) { throw 'Maven Wrapper is missing from the project root.' }
if ($Dev) {
    $environmentScript = Join-Path $root '.dev\env.ps1'
    if (-not (Test-Path $environmentScript)) { throw 'Run scripts\setup-softhsm.ps1 first.' }
    . $environmentScript
}
Push-Location $root
try {
    & $mavenWrapper compile exec:exec "-Dcertforge.theme=$Theme"
    if ($LASTEXITCODE -ne 0) { throw "Maven Wrapper failed with exit code $LASTEXITCODE." }
} finally { Pop-Location }
