#!/usr/bin/env bash
set -euo pipefail
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$REPO_ROOT"

docker compose up -d --build
echo "Merchant App:        http://localhost:8081/check/merchant-1"
echo "Payment Manager App: http://localhost:8080"
