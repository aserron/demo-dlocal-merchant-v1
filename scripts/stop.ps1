param(
    [switch]$Docker
)

$ErrorActionPreference = "Stop"
$RepoRoot = Split-Path -Parent $PSScriptRoot
Push-Location $RepoRoot

try {
    foreach ($name in @("merchant", "pm")) {
        $pidFile = ".run\$name.pid"
        if (Test-Path $pidFile) {
            $procId = Get-Content $pidFile
            if ($procId -and (Get-Process -Id $procId -ErrorAction SilentlyContinue)) {
                Stop-Process -Id $procId -Force
                Write-Host "Stopped $name (PID $procId)" -ForegroundColor Yellow
            }
            Remove-Item $pidFile -Force
        }
    }

    if ($Docker) {
        docker compose down
    } else {
        docker compose stop mysql | Out-Null
    }
    Write-Host "Shutdown complete." -ForegroundColor Green
} finally {
    Pop-Location
}
