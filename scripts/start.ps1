param(
    [switch]$Docker,
    [string]$PmProfiles = "local,mock-fx"
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $RepoRoot

try {
    if ($Docker) {
        Write-Host "Starting full stack via Docker Compose..." -ForegroundColor Cyan
        docker compose up -d --build
        Write-Host "Merchant App:        http://localhost:8081/check/merchant-1" -ForegroundColor Green
        Write-Host "Payment Manager App: http://localhost:8080" -ForegroundColor Green
        return
    }

    Write-Host "Starting MySQL 5.7 via Docker Compose..." -ForegroundColor Cyan
    docker compose up -d mysql

    $merchantJar = Get-ChildItem -Path "merchant-app\target\merchant-app-*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1
    $pmJar = Get-ChildItem -Path "payment-manager-app\target\payment-manager-app-*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1

    if (-not $merchantJar -or -not $pmJar) {
        Write-Host "Artifacts not found. Running build..." -ForegroundColor Yellow
        & "$PSScriptRoot\build.ps1" -SkipTests
        $merchantJar = Get-ChildItem -Path "merchant-app\target\merchant-app-*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1
        $pmJar = Get-ChildItem -Path "payment-manager-app\target\payment-manager-app-*.jar" | Where-Object { $_.Name -notlike "original-*" } | Select-Object -First 1
    }

    New-Item -ItemType Directory -Force -Path ".run" | Out-Null

    Write-Host "Launching merchant-app on :8081..." -ForegroundColor Cyan
    $merchantProc = Start-Process -FilePath "java" -ArgumentList "-Dspring.profiles.active=local", "-jar", $merchantJar.FullName -PassThru -RedirectStandardOutput ".run\merchant.log" -RedirectStandardError ".run\merchant.err.log"
    $merchantProc.Id | Out-File ".run\merchant.pid" -Encoding ascii

    Write-Host "Launching payment-manager-app on :8080 (profiles: $PmProfiles)..." -ForegroundColor Cyan
    $pmProc = Start-Process -FilePath "java" -ArgumentList "-Dspring.profiles.active=$PmProfiles", "-jar", $pmJar.FullName -PassThru -RedirectStandardOutput ".run\pm.log" -RedirectStandardError ".run\pm.err.log"
    $pmProc.Id | Out-File ".run\pm.pid" -Encoding ascii

    Write-Host "Started! Logs: .run\merchant.log & .run\pm.log" -ForegroundColor Green
} finally {
    Pop-Location
}
