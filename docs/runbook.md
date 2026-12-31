# Runbook

## Prerequisites

- **Local mode**: JDK 8 + Maven 3.8+ (run `.\scripts\install-tooling.ps1` on Windows to install Temurin JDK 8 and Maven).
- **Docker mode**: Docker Engine / Docker Desktop with Compose v2.

## Quickstart (Docker — Full Stack)

```powershell
# Builds both services and starts MySQL 5.7 + merchant-app (:8081) + payment-manager-app (:8080)
.\scripts\start.ps1 -Docker
# or with make
make up
```

Default compose profile enables `mock-fx` so you can test immediately without a fixer.io API key. To use live fixer.io rates:

```powershell
$env:PM_PROFILES = "docker"
$env:FIXER_API_KEY = "<your-key>"
docker compose up -d --build payment-manager-app
```

## Quickstart (Local JVM + Docker MySQL)

```powershell
make db-up
.\scripts\build.ps1
.\scripts\start.ps1
```

Stop services:

```powershell
.\scripts\stop.ps1
# or
make down
```

## Running Tests

```powershell
# Local Maven
mvn test

# Containerized Maven (Java 8)
make docker-test
```

## Deliverable ZIP

```powershell
make package-zip
# Output: dist/dlocal-merchant-payment-manager.zip
```
