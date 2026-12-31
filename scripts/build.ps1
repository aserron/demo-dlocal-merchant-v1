param(
    [switch]$Docker,
    [switch]$SkipTests
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $RepoRoot

try {
    $mvnArgs = @("clean", "package")
    if ($SkipTests) { $mvnArgs += "-DskipTests" }

    if ($Docker -or -not (Get-Command mvn -ErrorAction SilentlyContinue)) {
        Write-Host "Building with Docker (maven:3.9-eclipse-temurin-8)..." -ForegroundColor Cyan
        docker run --rm -v "${RepoRoot}:/app" -w /app maven:3.9-eclipse-temurin-8 mvn @mvnArgs
    } else {
        Write-Host "Building with local Maven..." -ForegroundColor Cyan
        mvn @mvnArgs
    }
} finally {
    Pop-Location
}
