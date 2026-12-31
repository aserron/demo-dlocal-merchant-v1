#!/usr/bin/env bash
set -euo pipefail
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$REPO_ROOT"

if [[ "${1:-}" == "--docker" ]] || ! command -v mvn >/dev/null 2>&1; then
  docker run --rm -v "$REPO_ROOT:/app" -w /app maven:3.9-eclipse-temurin-8 mvn clean package
else
  mvn clean package
fi
