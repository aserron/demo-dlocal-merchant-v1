# Installs Temurin JDK 8 and Apache Maven on Windows if not present
$ErrorActionPreference = "Stop"

Write-Host "Checking Java compiler (javac)..." -ForegroundColor Cyan
if (-not (Get-Command javac -ErrorAction SilentlyContinue)) {
    if (Get-Command winget -ErrorAction SilentlyContinue) {
        winget install --id EclipseAdoptium.Temurin.8.JDK -e --accept-source-agreements --accept-package-agreements
    } elseif (Get-Command choco -ErrorAction SilentlyContinue) {
        choco install temurin8 -y
    } else {
        throw "No winget or choco found. Install Temurin JDK 8 manually."
    }
} else {
    Write-Host "javac already available." -ForegroundColor Green
}

Write-Host "Checking Maven (mvn)..." -ForegroundColor Cyan
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    if (Get-Command choco -ErrorAction SilentlyContinue) {
        choco install maven -y
    } elseif (Get-Command winget -ErrorAction SilentlyContinue) {
        winget install --id Apache.Maven -e --accept-source-agreements --accept-package-agreements
    } else {
        throw "No choco or winget found. Install Apache Maven manually."
    }
} else {
    Write-Host "mvn already available." -ForegroundColor Green
}

Write-Host "Restart your terminal so updated PATH / JAVA_HOME take effect." -ForegroundColor Yellow
