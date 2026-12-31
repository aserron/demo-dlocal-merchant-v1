$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
$DistDir = Join-Path $RepoRoot "dist"
$StagingDir = Join-Path $DistDir "dlocal-merchant-payment-manager"
$ZipPath = Join-Path $DistDir "dlocal-merchant-payment-manager.zip"

if (Test-Path $DistDir) { Remove-Item $DistDir -Recurse -Force }
New-Item -ItemType Directory -Force -Path $StagingDir | Out-Null

$items = @(
    "pom.xml",
    "Makefile",
    "docker-compose.yml",
    ".env.example",
    "README.md",
    "docs",
    "docker",
    "scripts",
    "merchant-app",
    "payment-manager-app",
    "simulator-app"
)

foreach ($item in $items) {
    $src = Join-Path $RepoRoot $item
    if (Test-Path $src) {
        Copy-Item -Path $src -Destination $StagingDir -Recurse -Force
    }
}

# Remove compiled targets from deliverable ZIP
Get-ChildItem -Path $StagingDir -Directory -Recurse -Filter "target" | Remove-Item -Recurse -Force

Compress-Archive -Path "$StagingDir\*" -DestinationPath $ZipPath -Force
Remove-Item $StagingDir -Recurse -Force

Write-Host "Deliverable ZIP created at: $ZipPath" -ForegroundColor Green
