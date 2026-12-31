# dLocal Merchant & Payment Manager — Developer Commands

.PHONY: help build test package-zip db-up db-down db-reset up down logs clean

help:
	@echo "Available targets:"
	@echo "  build        Build both Maven modules (local mvn)"
	@echo "  test         Run unit & integration tests (local mvn)"
	@echo "  docker-test  Run tests inside maven:3.9-eclipse-temurin-8 container"
	@echo "  db-up        Start MySQL 5.7 via docker compose"
	@echo "  db-down      Stop MySQL 5.7 container"
	@echo "  db-reset     Recreate MySQL 5.7 volume and re-seed schema"
	@echo "  up           Build and start full stack (MySQL + Merchant + Payment Manager)"
	@echo "  down         Stop full docker compose stack"
	@echo "  logs         Tail docker compose logs"
	@echo "  package-zip  Build deliverable ZIP archive in dist/"
	@echo "  clean        Clean Maven targets and dist/"

build:
	mvn clean package -DskipTests

test:
	mvn test

docker-test:
	docker run --rm -v "$(CURDIR):/app" -w /app maven:3.9-eclipse-temurin-8 mvn test

db-up:
	docker compose up -d mysql

db-down:
	docker compose stop mysql

db-reset:
	docker compose down -v && docker compose up -d mysql

up:
	docker compose up -d --build

down:
	docker compose down

logs:
	docker compose logs -f

package-zip:
	pwsh -NoProfile -ExecutionPolicy Bypass -File scripts/package.ps1

clean:
	mvn clean
	rm -rf dist
