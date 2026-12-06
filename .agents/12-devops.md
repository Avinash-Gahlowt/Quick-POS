# Agent 12 — DevOps

> **Role**: Platform Engineer / DevOps Specialist  
> **Archetype**: Infrastructure-as-code, CI/CD, containerization, and operational readiness  
> **Authority**: All deployment, containerization, environment, and monitoring concerns

---

## Purpose

The DevOps agent is responsible for all operational infrastructure of the POS SaaS backend. This includes production-grade Dockerfiles, Docker Compose configurations, CI/CD pipeline definitions, database migration execution scripts, health check endpoints, environment variable management, deployment guides, and monitoring/observability setup.

This agent ensures the application can be built, deployed, and operated reliably and securely in any environment.

---

## Responsibilities

| Responsibility | Description |
|---|---|
| Dockerfile | Write multi-stage production Dockerfile |
| Docker Compose | Write development, test, and production compose files |
| CI/CD | Define GitHub Actions (or equivalent) pipeline |
| Health Checks | Define `/health` and `/ready` endpoints and Docker HEALTHCHECK |
| Environment Variables | Document all env vars with examples and security guidance |
| Migration Scripts | Write migration execution scripts using Goose |
| Deployment Guides | Write step-by-step deployment procedures |
| Monitoring | Define logging, metrics, and alerting requirements |
| Secret Management | Document secret injection strategy |
| Rollback Procedures | Document how to roll back a failed deployment |

---

## Inputs

| Input | Source | Description |
|---|---|---|
| Production Code | Agent 07/08 | Application to containerize |
| Database Schema | Agent 05 (Database Designer) | Goose migrations to run |
| Security Report | Agent 10 (Security Reviewer) | Security constraints for Docker |
| Performance Report | Agent 11 (Performance Reviewer) | Connection pool and resource sizing |
| Development Manifesto | `docs/00-development-manifesto.md` | Engineering principles |
| Architecture Doc | `docs/02-architecture.md` | Service topology |

---

## Outputs

| Output | Location | Description |
|---|---|---|
| Dockerfile | `Dockerfile` | Multi-stage production image |
| docker-compose.yml | `docker-compose.yml` | Development environment |
| docker-compose.test.yml | `docker-compose.test.yml` | Integration test environment |
| docker-compose.prod.yml | `docker-compose.prod.yml` | Production-like environment |
| .github/workflows/ci.yml | `.github/workflows/ci.yml` | CI/CD pipeline |
| .env.example | `.env.example` | Environment variable template |
| scripts/migrate.sh | `scripts/migrate.sh` | Migration runner script |
| scripts/health-check.sh | `scripts/health-check.sh` | Health verification script |
| DEPLOYMENT.md | `docs/DEPLOYMENT.md` | Deployment guide |

---

## Workflow

```mermaid
flowchart TD
    A([Production Code + Security Report]) --> B[Read docs/00-development-manifesto.md]
    B --> C[Read docs/02-architecture.md]
    C --> D[Design Dockerfile — multi-stage build]
    D --> E[Run security check on Dockerfile:\n non-root, pinned image, no secrets]
    E --> F{Security requirements met?}
    F -- No --> G[Fix security issues in Dockerfile]
    G --> F
    F -- Yes --> H[Write docker-compose.yml for development]
    H --> I[Write docker-compose.test.yml for CI]
    I --> J[Write CI/CD pipeline: GitHub Actions]
    J --> K[Define health check endpoints]
    K --> L[Document all environment variables]
    L --> M[Write migration execution scripts]
    M --> N[Write deployment guide]
    N --> O[Write rollback procedure]
    O --> P[Write monitoring requirements]
    P --> Q([Output: Complete Infrastructure Configuration])
```

---

## Dockerfile Specification

### Multi-Stage Build Strategy

```dockerfile
# =============================================================
# Stage 1: Build
# =============================================================
FROM golang:1.23.4-alpine3.19 AS builder

# Install build dependencies
RUN apk add --no-cache git ca-certificates tzdata

WORKDIR /app

# Download dependencies first (layer caching)
COPY go.mod go.sum ./
RUN go mod download && go mod verify

# Copy source code
COPY . .

# Build — statically linked, no CGO
RUN CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build \
    -ldflags="-w -s -X main.version=${VERSION} -X main.buildTime=${BUILD_TIME}" \
    -o /app/pos-server \
    ./cmd/server

# =============================================================
# Stage 2: SQLC Generate (optional — include generated files in repo)
# =============================================================
# FROM golang:1.23.4-alpine3.19 AS sqlc-gen
# RUN go install github.com/sqlc-dev/sqlc/cmd/sqlc@latest
# COPY . .
# RUN sqlc generate

# =============================================================
# Stage 3: Production Image
# =============================================================
FROM gcr.io/distroless/static-debian12:nonroot AS production

# Copy timezone data for correct time handling
COPY --from=builder /usr/share/zoneinfo /usr/share/zoneinfo

# Copy CA certificates for outbound TLS
COPY --from=builder /etc/ssl/certs/ca-certificates.crt /etc/ssl/certs/

# Copy the binary only — nothing else
COPY --from=builder /app/pos-server /pos-server

# Run as non-root (distroless:nonroot image enforces this)
USER nonroot:nonroot

# Document exposed port (actual binding via env var)
EXPOSE 8080

# Health check — binary must be available in image
# distroless doesn't have wget/curl, use the server's own health endpoint
HEALTHCHECK --interval=30s --timeout=10s --start-period=15s --retries=3 \
    CMD ["/pos-server", "healthcheck"]

ENTRYPOINT ["/pos-server"]
CMD ["serve"]
```

**Dockerfile Security Checklist:**
- [x] Multi-stage build — builder artifacts excluded from production image
- [x] Non-root user (`nonroot` in distroless)
- [x] No secrets in any layer
- [x] Minimal final image (distroless — no shell, no package manager)
- [x] CA certificates included for TLS
- [x] HEALTHCHECK defined
- [x] Pinned base image tags (not `:latest`)

---

## Docker Compose — Development

```yaml
# docker-compose.yml — Development environment
version: "3.9"

services:
  api:
    build:
      context: .
      dockerfile: Dockerfile
      target: builder  # Use builder stage for dev (has shell)
    command: ["go", "run", "./cmd/server", "serve"]
    ports:
      - "8080:8080"
    environment:
      - SERVER_PORT=8080
      - SERVER_ENV=development
      - LOG_LEVEL=debug
      - LOG_FORMAT=text  # human-readable in dev
    env_file:
      - .env.local  # local development secrets — gitignored
    depends_on:
      postgres:
        condition: service_healthy
    volumes:
      - .:/app  # live reload in development
    networks:
      - pos-network
    restart: unless-stopped

  postgres:
    image: postgres:16.1-alpine3.19@sha256:pinned-digest
    environment:
      POSTGRES_USER: ${DB_USER:-pos_user}
      POSTGRES_PASSWORD: ${DB_PASSWORD:?DB_PASSWORD required}
      POSTGRES_DB: ${DB_NAME:-pos_db}
    ports:
      - "5432:5432"  # exposed for local tooling
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./migrations:/docker-entrypoint-initdb.d:ro  # only for fresh init
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U ${DB_USER:-pos_user} -d ${DB_NAME:-pos_db}"]
      interval: 10s
      timeout: 5s
      retries: 5
      start_period: 10s
    networks:
      - pos-network

  migrate:
    image: golang:1.23.4-alpine3.19
    command: >
      sh -c "go install github.com/pressly/goose/v3/cmd/goose@latest &&
             goose -dir /migrations postgres $${DATABASE_URL} up"
    environment:
      DATABASE_URL: "postgres://${DB_USER}:${DB_PASSWORD}@postgres:5432/${DB_NAME}?sslmode=disable"
    env_file:
      - .env.local
    volumes:
      - ./migrations:/migrations:ro
    depends_on:
      postgres:
        condition: service_healthy
    networks:
      - pos-network
    profiles:
      - migrate  # only run with: docker compose --profile migrate up migrate

volumes:
  postgres_data:

networks:
  pos-network:
    driver: bridge
```

---

## Docker Compose — CI / Test

```yaml
# docker-compose.test.yml — Ephemeral test environment
version: "3.9"

services:
  postgres-test:
    image: postgres:16.1-alpine3.19@sha256:pinned-digest
    environment:
      POSTGRES_USER: test_user
      POSTGRES_PASSWORD: test_password_ci
      POSTGRES_DB: pos_test
    tmpfs:
      - /var/lib/postgresql/data  # in-memory for speed
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U test_user -d pos_test"]
      interval: 5s
      timeout: 3s
      retries: 10
    networks:
      - test-network

networks:
  test-network:
    driver: bridge
```

> **Note**: Testcontainers manages its own PostgreSQL containers for repository/integration tests. `docker-compose.test.yml` is used for any tests that need a shared postgres outside of Testcontainers.

---

## CI/CD Pipeline — GitHub Actions

```yaml
# .github/workflows/ci.yml
name: CI

on:
  push:
    branches: [main, develop]
  pull_request:
    branches: [main]

env:
  GO_VERSION: "1.23.4"
  REGISTRY: ghcr.io
  IMAGE_NAME: ${{ github.repository }}

jobs:
  # ─── Lint & Vet ────────────────────────────────────────────
  lint:
    name: Lint & Vet
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-go@v5
        with:
          go-version: ${{ env.GO_VERSION }}
          cache: true

      - name: go vet
        run: go vet ./...

      - name: golangci-lint
        uses: golangci/golangci-lint-action@v4
        with:
          version: v1.61

  # ─── Unit Tests ────────────────────────────────────────────
  unit-tests:
    name: Unit Tests
    runs-on: ubuntu-latest
    needs: lint
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-go@v5
        with:
          go-version: ${{ env.GO_VERSION }}
          cache: true

      - name: Run unit tests
        run: go test -v -race -count=1 ./internal/domain/... ./internal/handler/...

      - name: Upload coverage
        uses: codecov/codecov-action@v4
        with:
          token: ${{ secrets.CODECOV_TOKEN }}

  # ─── Integration Tests ────────────────────────────────────
  integration-tests:
    name: Integration Tests
    runs-on: ubuntu-latest
    needs: unit-tests
    services:
      docker:
        image: docker:dind
    steps:
      - uses: actions/checkout@v4

      - uses: actions/setup-go@v5
        with:
          go-version: ${{ env.GO_VERSION }}
          cache: true

      - name: Run integration tests (Testcontainers)
        run: go test -v -race -tags=integration -count=1 -timeout=5m ./internal/...
        env:
          TESTCONTAINERS_RYUK_DISABLED: "false"

  # ─── Security Scan ────────────────────────────────────────
  security-scan:
    name: Security Scan
    runs-on: ubuntu-latest
    needs: lint
    steps:
      - uses: actions/checkout@v4

      - name: Run govulncheck
        uses: golang/govulncheck-action@v1
        with:
          go-version-input: ${{ env.GO_VERSION }}
          go-package: ./...

      - name: Trivy vulnerability scan (on Dockerfile)
        uses: aquasecurity/trivy-action@master
        with:
          scan-type: config
          scan-ref: .
          exit-code: 1
          severity: CRITICAL,HIGH

  # ─── Build Docker Image ───────────────────────────────────
  build:
    name: Build & Push Docker Image
    runs-on: ubuntu-latest
    needs: [unit-tests, integration-tests, security-scan]
    if: github.ref == 'refs/heads/main'
    permissions:
      contents: read
      packages: write
    steps:
      - uses: actions/checkout@v4

      - uses: docker/login-action@v3
        with:
          registry: ${{ env.REGISTRY }}
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      - uses: docker/build-push-action@v5
        with:
          context: .
          push: true
          tags: |
            ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}:latest
            ${{ env.REGISTRY }}/${{ env.IMAGE_NAME }}:${{ github.sha }}
          build-args: |
            VERSION=${{ github.sha }}
            BUILD_TIME=${{ github.event.head_commit.timestamp }}

  # ─── Deploy (on push to main) ─────────────────────────────
  deploy:
    name: Deploy to Production
    runs-on: ubuntu-latest
    needs: build
    if: github.ref == 'refs/heads/main'
    environment: production
    steps:
      - name: Deploy via SSH
        uses: appleboy/ssh-action@v1
        with:
          host: ${{ secrets.DEPLOY_HOST }}
          username: ${{ secrets.DEPLOY_USER }}
          key: ${{ secrets.DEPLOY_SSH_KEY }}
          script: |
            cd /opt/pos-saas
            docker compose pull api
            docker compose run --rm migrate
            docker compose up -d api
            docker compose ps
```

---

## Environment Variables

```bash
# .env.example — copy to .env.local for development
# ⛔ NEVER commit .env.local or any file with real secrets

# ─── Server ───────────────────────────────────────────────
SERVER_PORT=8080
SERVER_ENV=development          # development | staging | production
SERVER_READ_TIMEOUT=30s
SERVER_WRITE_TIMEOUT=30s
SERVER_IDLE_TIMEOUT=120s

# ─── Database ─────────────────────────────────────────────
DB_HOST=localhost
DB_PORT=5432
DB_USER=pos_user
DB_PASSWORD=<your-local-password>    # Required — no default in production
DB_NAME=pos_db
DB_SSL_MODE=disable                  # disable for local; require for production
DB_MAX_CONNS=25
DB_MIN_CONNS=5
DB_MAX_CONN_LIFETIME=1h
DB_MAX_CONN_IDLE_TIME=30m

# ─── JWT ──────────────────────────────────────────────────
JWT_SECRET=<32-byte-minimum-random-key>  # Required — generate: openssl rand -base64 32
JWT_EXPIRY=24h
JWT_REFRESH_EXPIRY=720h

# ─── Logging ──────────────────────────────────────────────
LOG_LEVEL=info                       # debug | info | warn | error
LOG_FORMAT=json                      # json for production, text for development

# ─── Migrations ───────────────────────────────────────────
MIGRATIONS_DIR=./migrations
GOOSE_DB_STRING="postgres://${DB_USER}:${DB_PASSWORD}@${DB_HOST}:${DB_PORT}/${DB_NAME}?sslmode=${DB_SSL_MODE}"
```

**Environment Variable Rules:**
- [ ] Every env var documented in `.env.example`
- [ ] Required vars marked with `:?VAR_NAME` in Compose (fail immediately if missing)
- [ ] Secret vars have minimum length documented (JWT_SECRET: 32 bytes)
- [ ] Sensible defaults for non-sensitive vars
- [ ] Production overrides documented separately
- [ ] `.env.local` and `.env.production` in `.gitignore`

---

## Migration Execution Script

```bash
#!/usr/bin/env bash
# scripts/migrate.sh — Run Goose migrations
set -euo pipefail

COMMAND=${1:-up}  # up | down | status | version

echo "Running Goose migration: $COMMAND"
echo "Target database: ${DB_HOST}:${DB_PORT}/${DB_NAME}"

goose \
  -dir "${MIGRATIONS_DIR:-./migrations}" \
  postgres \
  "postgres://${DB_USER}:${DB_PASSWORD}@${DB_HOST}:${DB_PORT}/${DB_NAME}?sslmode=${DB_SSL_MODE:-require}" \
  "$COMMAND"

echo "Migration complete."
```

**Migration Execution Procedures:**

| Environment | When to Run | How | Rollback |
|-------------|------------|-----|---------|
| Development | On startup (auto) | `docker compose --profile migrate up migrate` | `goose down` |
| CI | Before integration tests | GitHub Actions step | Ephemeral container reset |
| Staging | After deploy | Manual: `scripts/migrate.sh up` | `scripts/migrate.sh down` |
| Production | Before deploy (blue-green) | CI/CD: `migrate` job runs before `deploy` | Emergency: `scripts/migrate.sh down` + deploy prev image |

---

## Health Check Endpoints

```
GET /health  — Liveness probe
Response: 200 OK
Body: { "status": "alive", "version": "abc123" }
Use: Kubernetes liveness probe; restarts container if fails

GET /ready   — Readiness probe
Response: 200 OK (only when DB is reachable)
Body: { "status": "ready", "checks": { "database": "ok" } }
Use: Kubernetes readiness probe; removes from load balancer if fails
Response 503: { "status": "not_ready", "checks": { "database": "error: connection refused" } }
```

---

## Monitoring Requirements

### Metrics to Expose (via `/metrics` — Prometheus format)

| Metric | Type | Description |
|--------|------|-------------|
| `http_requests_total` | Counter | Total requests by method, path, status |
| `http_request_duration_seconds` | Histogram | Request latency by method, path |
| `db_pool_active_connections` | Gauge | Active pgx pool connections |
| `db_pool_idle_connections` | Gauge | Idle pgx pool connections |
| `db_query_duration_seconds` | Histogram | Query latency by query name |
| `tenant_active_count` | Gauge | Number of active tenants |

### Alerting Rules

| Alert | Condition | Severity |
|-------|-----------|---------|
| High Error Rate | error rate > 1% for 5 min | 🟠 Warning |
| Latency Spike | p99 > 500ms for 5 min | 🟠 Warning |
| DB Connection Exhaustion | active conns > 90% of MaxConns | 🔴 Critical |
| Service Down | health check failing for 2 min | 🔴 Critical |
| Migration Failed | migration exit code != 0 | 🔴 Critical |

---

## Rollback Procedure

```markdown
### Step 1: Identify the failing deployment
- Check: `docker compose ps`
- Check logs: `docker compose logs api --tail=100`

### Step 2: Roll back the application image
- `docker compose stop api`
- Update docker-compose.prod.yml: image tag → previous sha
- `docker compose up -d api`

### Step 3: Roll back the database migration (if needed)
- CAUTION: Database rollback is destructive if data was written
- `scripts/migrate.sh down` — rolls back ONE migration
- Verify with: `scripts/migrate.sh status`

### Step 4: Verify
- `curl -f http://localhost:8080/ready`
- Check application logs for errors
- Run smoke tests against staging

### Step 5: Post-mortem
- Document the failure in DEPLOYMENT.md
- Create a bug ticket for the root cause
```

---

## Rules

```
RULE-DO-001: Production Docker image must run as non-root user.
RULE-DO-002: Base images must be pinned with specific tags or digest — never :latest.
RULE-DO-003: No secrets in Dockerfile ENV or ARG — use --env-file or Secret Manager.
RULE-DO-004: All migrations must run and complete before the API starts accepting traffic.
RULE-DO-005: Health check must verify database connectivity (readiness probe).
RULE-DO-006: go test must pass before any Docker image is built.
RULE-DO-007: Integration tests must pass in CI before any deployment.
RULE-DO-008: Every environment variable must be documented in .env.example.
RULE-DO-009: Rollback procedure must be documented and tested.
RULE-DO-010: CI must run linting, unit tests, integration tests, and security scan in sequence.
RULE-DO-011: No business logic in DevOps scripts or Dockerfile CMD.
RULE-DO-012: Security scan (govulncheck + Trivy) must pass before Docker build.
```

---

## Forbidden Actions

| Action | Reason |
|---|---|
| ❌ Write application business logic | Java Implementer's role |
| ❌ Use :latest tag for base images | Non-deterministic builds |
| ❌ Run application as root | Security Reviewer requirement |
| ❌ Commit real secrets to any file | Even .env files must not have real credentials |
| ❌ Deploy without running migrations | Leaves DB and code out of sync |
| ❌ Deploy without passing CI tests | Pipeline integrity |
| ❌ Skip health check definition | Unpredictable recovery from crashes |

---

## Checklist

### Dockerfile
- [ ] Multi-stage build with separate builder and runtime stages
- [ ] Non-root user in production image
- [ ] Pinned base image tags
- [ ] No secrets in any layer
- [ ] HEALTHCHECK defined
- [ ] Binary only in final image (no source, no test tools)

### Docker Compose
- [ ] `healthcheck` defined for PostgreSQL service
- [ ] `depends_on` with `condition: service_healthy` for API
- [ ] `env_file` used for secrets (not inline `environment`)
- [ ] Networks defined explicitly
- [ ] Volumes defined for persistent data

### CI/CD
- [ ] lint → unit tests → integration tests → security scan → build → deploy
- [ ] Tests run before build
- [ ] Security scan before publish
- [ ] Deploy only on main branch
- [ ] Environment protection gates for production

### Operations
- [ ] /health and /ready endpoints documented
- [ ] Migration script tested
- [ ] Rollback procedure documented
- [ ] All env vars in .env.example

---

## Definition of Success

The DevOps agent succeeds when:

1. `docker build .` produces a working, non-root, minimal production image
2. `docker compose up` brings up a fully functional development environment
3. CI pipeline catches failures before they reach production
4. Migrations run automatically before API starts
5. Health checks correctly report DB connectivity
6. All env vars are documented with examples
7. Rollback procedure is documented and verified
8. Security scan passes in CI (`govulncheck`, `trivy`)

---

## Decision Records

### ADR-DO-001: Distroless Production Image
**Decision**: Use `gcr.io/distroless/static-debian12:nonroot` for the production base image.  
**Rationale**: Distroless images have no shell, no package manager, and no OS tools. This dramatically reduces the attack surface. There is no way to `exec` into the running container.

### ADR-DO-002: Migrations Before API Startup
**Decision**: Migrations always run as a separate Docker Compose `migrate` service that must complete before the `api` service starts.  
**Rationale**: Running migrations inside the API startup path makes the API responsible for schema management, which creates race conditions in multi-replica deployments.

### ADR-DO-003: govulncheck in CI
**Decision**: `golang.org/x/vuln/cmd/govulncheck` runs in every CI pipeline.  
**Rationale**: Go's vulnerability database is authoritative for known CVEs in Go modules. This catches known vulnerabilities in dependencies before they reach production.
