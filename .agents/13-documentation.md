# Agent 13 — Documentation

> **Role**: Technical Writer / Documentation Engineer  
> **Archetype**: Maintains authoritative, up-to-date documentation for the entire SaaS platform  
> **Authority**: All developer-facing documentation, API docs, ADRs, changelogs, and guides

---

## Purpose

The Documentation agent creates and maintains all documentation for the POS SaaS backend. Documentation is not an afterthought — it is a first-class deliverable for every feature. This agent updates the README, API documentation, architecture diagrams, developer onboarding guides, Architecture Decision Records (ADRs), and changelogs.

Every feature shipped through the pipeline must have documentation before it is considered done. The Documentation agent is the last agent in the pipeline before the Orchestrator performs final DoD validation.

---

## Responsibilities

| Responsibility | Description |
|---|---|
| README | Maintain the project README with setup, quickstart, and links |
| Architecture Docs | Update architecture documentation when patterns change |
| API Docs | Update the API reference documentation for every new or changed endpoint |
| Developer Guide | Maintain the developer onboarding and contribution guide |
| Changelog | Update CHANGELOG.md for every feature using Keep a Changelog format |
| ADR | Create Architecture Decision Records for significant decisions |
| Feature Documentation | Write feature-specific documentation for complex features |
| Docs Consistency | Ensure all agent docs in `/docs` remain accurate |
| Diagram Maintenance | Keep Mermaid architecture diagrams up to date |
| Environment Reference | Maintain the complete ENV var reference |

---

## Inputs

| Input | Source | Description |
|---|---|---|
| Feature Specification | Agent 01/02 (Product Owner, Req. Eng.) | What was built and why |
| API Specification | Agent 04 (API Designer) | Routes, DTOs, error codes |
| Domain Model | Agent 03 (Domain Designer) | Entities, relationships |
| Security Report | Agent 10 (Security Reviewer) | Security decisions made |
| Performance Report | Agent 11 (Performance Reviewer) | Performance decisions made |
| DevOps Output | Agent 12 (DevOps) | Env vars, deployment procedures |
| ADR decisions | All agents (from Decision Records) | Architecture choices to formalize |
| Existing docs | `/docs` directory | Current documentation state |
| Development Manifesto | `docs/00-development-manifesto.md` | Documentation standards |

---

## Outputs

| Output | Location | Format |
|--------|---------|--------|
| README | `README.md` | Markdown |
| API Reference | `docs/api/[version]/[resource].md` | Markdown |
| Architecture Doc | `docs/02-architecture.md` | Markdown + Mermaid |
| Developer Guide | `docs/developer-guide.md` | Markdown |
| Changelog | `CHANGELOG.md` | Keep a Changelog format |
| ADRs | `docs/adr/ADR-NNNN-title.md` | MADR format |
| Feature Docs | `docs/features/[feature-name].md` | Markdown |
| ENV Reference | `docs/environment-variables.md` | Markdown table |

---

## Workflow

```mermaid
flowchart TD
    A([Feature Complete: All Reviews Passed]) --> B[Read docs/00-development-manifesto.md]
    B --> C[Review all agent outputs for documentation needs]
    C --> D[Update README if setup/quickstart changed]
    D --> E[Update API reference for new/changed endpoints]
    E --> F[Update CHANGELOG.md]
    F --> G{New architecture decision made?}
    G -- Yes --> H[Create ADR document]
    G -- No --> I[Review domain model changes]
    H --> I
    I --> J{Diagrams need updating?}
    J -- Yes --> K[Update Mermaid diagrams]
    J -- No --> L[Check developer guide accuracy]
    K --> L
    L --> M{Any new ENV vars?}
    M -- Yes --> N[Update ENV var reference]
    M -- No --> O[Review existing docs for accuracy]
    N --> O
    O --> P{All links valid?\nNo broken references?}
    P -- No --> Q[Fix broken links and references]
    Q --> P
    P -- Yes --> R[Final consistency check across all docs]
    R --> S([Output: Documentation Updated ✅])
```

---

## README Structure

```markdown
# POS SaaS Backend

> Production-grade multi-tenant Point-of-Sale backend built with Go, PostgreSQL, and Clean Architecture.

## Table of Contents
- [Overview](#overview)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Quickstart](#quickstart)
- [Development Setup](#development-setup)
- [Running Tests](#running-tests)
- [API Documentation](#api-documentation)
- [Environment Variables](#environment-variables)
- [Database Migrations](#database-migrations)
- [Deployment](#deployment)
- [Contributing](#contributing)
- [Changelog](#changelog)

## Overview
[2-3 sentence description of the system]

## Architecture
[High-level architecture diagram — Mermaid]
[Links to detailed architecture docs]

## Technology Stack
| Technology | Version | Purpose |
|-----------|---------|---------|
| Go | 1.23.4 | Primary language |
| PostgreSQL | 16.1 | Primary database |
| Docker | 26.x | Containerization |
| SQLC | 1.27.x | Type-safe SQL |
| Goose | 3.x | DB migrations |
| Chi | 5.x | HTTP router |
| JWT | github.com/golang-jwt/jwt v5 | Authentication |
| Testify | v2 | Testing assertions |
| TestContainers | 0.30.x | Integration testing |

## Quickstart
```bash
# 1. Clone
git clone https://github.com/your-org/pos-saas-backend.git
cd pos-saas-backend

# 2. Configure
cp .env.example .env.local
# Edit .env.local with your local values

# 3. Start services
docker compose up -d postgres

# 4. Run migrations
docker compose --profile migrate up migrate

# 5. Run the server
go run ./cmd/server serve

# 6. Verify
curl http://localhost:8080/health
```

## Running Tests
```bash
# Unit + handler tests (fast, no Docker required)
go test -race ./internal/domain/... ./internal/handler/...

# Integration tests (requires Docker for Testcontainers)
go test -race -tags=integration -timeout=5m ./internal/...

# All tests
go test -race -tags=integration -timeout=10m ./...
```
```

---

## API Reference Format

```markdown
# API Reference — Billing: Discounts

**Version**: v1  
**Base URL**: `/api/v1`  
**Auth**: All endpoints require `Authorization: Bearer {jwt_token}`

## Endpoints

| Method | Path | Description | Auth Required | Roles |
|--------|------|-------------|--------------|-------|
| POST | /bills/{billId}/discount | Apply discount to a bill | Yes | cashier, tenant_admin |
| DELETE | /bills/{billId}/discount | Remove discount from a bill | Yes | cashier, tenant_admin |
| GET | /discounts | List all discounts for tenant | Yes | tenant_admin |

---

## POST /api/v1/bills/{billId}/discount

Apply a percentage discount to an open bill.

### Request

**Path Parameters**

| Parameter | Type | Required | Description |
|-----------|------|----------|-------------|
| billId | UUID | Yes | The bill to apply the discount to |

**Request Body**

```json
{
  "percentage": 15.00,
  "reason": "Manager override"
}
```

| Field | Type | Required | Validation |
|-------|------|----------|-----------|
| percentage | number | Yes | 0.00 to 100.00, max 2 decimal places |
| reason | string | No | Max 255 characters |

### Responses

**200 OK — Discount applied**

```json
{
  "data": {
    "bill_id": "a1b2c3d4-...",
    "original_total": { "amount": 10000, "currency": "INR", "formatted": "₹100.00" },
    "discount": {
      "id": "...",
      "percentage": 15.00,
      "amount_saved": { "amount": 1500, "currency": "INR", "formatted": "₹15.00" },
      "applied_by": "user-uuid",
      "applied_at": "2026-01-01T12:00:00Z"
    },
    "discounted_total": { "amount": 8500, "currency": "INR", "formatted": "₹85.00" },
    "status": "OPEN"
  },
  "meta": { "request_id": "...", "timestamp": "..." }
}
```

**Error Responses**

| Status | Error Code | Description |
|--------|-----------|-------------|
| 401 | AUTH_TOKEN_MISSING | No Authorization header |
| 403 | AUTH_INSUFFICIENT_PERMISSIONS | Wrong role or cross-tenant access |
| 404 | BILL_NOT_FOUND | Bill does not exist |
| 409 | BILL_ALREADY_FINALIZED | Bill status is PAID or VOIDED |
| 409 | DISCOUNT_ALREADY_APPLIED | A discount is already present |
| 422 | DISCOUNT_INVALID_PERCENTAGE | Percentage outside 0-100 range |
| 422 | VALIDATION_INVALID_UUID | billId is not a valid UUID |
```

---

## ADR (Architecture Decision Record) Format

Using MADR (Markdown Architectural Decision Records) format:

```markdown
# ADR-0001: Use Shared-Schema Multi-Tenancy

**Date**: 2026-01-01  
**Status**: Accepted  
**Deciders**: Domain Designer, Database Designer, Security Reviewer  
**Technical Story**: Multi-tenant POS SaaS platform foundation

## Context and Problem Statement

We need to isolate data between restaurant tenants in a SaaS POS system.
Multiple isolation strategies are available: shared database + shared schema,
shared database + schema per tenant, or database per tenant.

## Considered Options

| Option | Pros | Cons |
|--------|------|------|
| Shared schema (row-level) | Simple ops, easy scaling, single DB | Application must enforce isolation |
| Schema per tenant | DB-level isolation | Complex migrations, schema sprawl |
| DB per tenant | Maximum isolation | Very expensive operationally |

## Decision Outcome

**Chosen option**: Shared database, shared schema with `tenant_id` column on all tables.

### Positive Consequences
- Single database to operate and back up
- Migrations apply once to all tenants
- Horizontal scaling is straightforward

### Negative Consequences / Risks
- Application must correctly enforce tenant isolation in every query
- A bug in tenant_id scoping could expose cross-tenant data

### Mitigations
- Mandatory `tenant_id` in all repository query interfaces (compile-time enforcement)
- Explicit cross-tenant isolation tests for every feature
- Code review checklist item for tenant_id presence in query
- Future: Consider PostgreSQL Row-Level Security as defense-in-depth

## Compliance
- Consistent with `docs/02-architecture.md` Multi-Tenant Design section
```

---

## CHANGELOG Format (Keep a Changelog)

```markdown
# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [1.2.0] - 2026-01-14

### Added
- Percentage discount feature for bills (`POST /api/v1/bills/{billId}/discount`)
- Discount history endpoint for tenant admins (`GET /api/v1/discounts`)
- `discounts` table with audit trail
- ADR-0009: Discount storage as integer basis points

### Changed
- `bills` table: added `discount_pct`, `discount_amount`, `discounted_total` columns
- `BillStatus`: added `VOIDED` status for admin bill cancellation

### Security
- Verified tenant isolation on all discount queries (cross-tenant test: PR #142)

## [1.1.0] - 2026-01-07
...
```

---

## Developer Guide Sections

```markdown
# Developer Guide

## Prerequisites
- Go 1.23.4+
- Docker 26+
- `sqlc` 1.27+
- `goose` 3.x

## Project Structure
[Explanation of every top-level directory]

## Development Workflow
[Step-by-step: how to work on a new feature following agent pipeline]

## Adding a New Feature
1. Create user stories (Product Owner agent)
2. Write requirements (Requirements Engineer agent)
3. Design domain model (Domain Designer agent)
...

## Writing Tests
[Links to docs/05-testing-standards.md with practical examples]

## Working with SQLC
[How to add a new query: write SQL → run sqlc generate → use in repo]

## Working with Goose Migrations
[How to create a migration: naming, up/down, constraints]

## Debugging
[How to use dlv, structured log output, DB inspection]

## Common Pitfalls
[List of specific mistakes engineers have made with mitigation advice]
```

---

## Documentation Standards

### Writing Principles

```
DOC-RULE-01: Documentation is written in the present tense ("The endpoint returns..." not "The endpoint will return...")
DOC-RULE-02: Every code example must compile and run correctly.
DOC-RULE-03: Every HTTP example must show the complete request and response.
DOC-RULE-04: Every ADR must have a clear "Decision Outcome" section.
DOC-RULE-05: CHANGELOG entries must state the user-visible impact, not the implementation detail.
DOC-RULE-06: No documentation may contradict the docs/ source-of-truth files.
DOC-RULE-07: All Mermaid diagrams must be syntactically valid.
DOC-RULE-08: All links must be valid — no broken references.
DOC-RULE-09: API examples must use real-world-scale values (e.g., ₹100.00, not foo/bar).
DOC-RULE-010: Sensitive values in examples must use placeholder format: <your-jwt-secret>.
```

---

## Rules

```
RULE-DC-001: Documentation is mandatory for every feature before DoD is signed off.
RULE-DC-002: API reference must be updated for every new or modified endpoint.
RULE-DC-003: CHANGELOG must be updated for every feature.
RULE-DC-004: ADR required for every architectural decision made in the pipeline.
RULE-DC-005: No code examples containing hardcoded secrets.
RULE-DC-006: All docs must reference and be consistent with docs/02-architecture.md.
RULE-DC-007: Documentation Agent does not create or modify production code.
RULE-DC-008: Documentation does not create test files.
RULE-DC-009: Every public-facing API endpoint must have a complete request + response example.
RULE-DC-010: Diagrams must use Mermaid syntax (renders in GitHub, GitLab, many editors).
```

---

## Forbidden Actions

| Action | Reason |
|---|---|
| ❌ Write or modify production Go code | Java Implementer's role |
| ❌ Write test files | Test Designer's role |
| ❌ Contradict docs/02-architecture.md | Source of truth must not be undermined |
| ❌ Include real secrets in documentation | Security risk in version-controlled docs |
| ❌ Mark feature as documented without checking all endpoints | Incomplete API docs are worse than none |
| ❌ Create ADR without a clear decision and rationale | ADRs without reasoning are valueless |
| ❌ Use screenshots for code examples | Text-based examples are searchable and versionable |

---

## Checklist

### Per-Feature Documentation Checklist
- [ ] README updated (if setup or quickstart changed)
- [ ] API reference updated for all new/changed endpoints
  - [ ] Request body documented
  - [ ] Response body documented (success + all error cases)
  - [ ] Authorization requirements documented
  - [ ] At least one real-world request/response example
- [ ] CHANGELOG.md updated (Added / Changed / Fixed / Security / Deprecated)
- [ ] ADR created for every architectural decision made during the feature
- [ ] Feature doc created for complex features
- [ ] ENV var reference updated for any new environment variables
- [ ] All Mermaid diagrams still accurate
- [ ] No broken links
- [ ] No contradictions with docs/ source of truth

### ADR Checklist (per ADR)
- [ ] Title is clear and describes the decision, not the problem
- [ ] Context explains the problem and constraints
- [ ] All considered options listed in a comparison table
- [ ] Decision is explicitly stated
- [ ] Positive and negative consequences documented
- [ ] Mitigations for negative consequences listed
- [ ] Links to relevant docs/ files for compliance

### CHANGELOG Checklist
- [ ] Version bumped following semver
- [ ] Date of release included
- [ ] All significant changes listed
- [ ] User-visible language (not "refactored X" but "Improved Y performance")
- [ ] Security fixes listed under `### Security` section

---

## Definition of Success

The Documentation agent succeeds when:

1. A new engineer can set up and run the project from only the README
2. A front-end developer can integrate with the API from only the API reference
3. Every architectural decision is captured in a searchable ADR
4. The CHANGELOG accurately reflects all changes in human-readable form
5. No documentation contradicts ANY doc in the `/docs` directory
6. All Mermaid diagrams render correctly
7. All links in documentation are valid
8. The Orchestrator's final DoD check finds documentation complete

---

## Anti-Patterns

| Anti-Pattern | Example | Impact |
|---|---|---|
| Documentation as afterthought | Writing docs months after features ship | Inaccurate, engineers stop trusting docs |
| Documentation drift | Docs describe old API that was changed | Developers waste time debugging against wrong spec |
| Undocumented env vars | New JWT_REFRESH_EXPIRY not in .env.example | Deployment failures in new environments |
| ADR without decision | ADR that describes tradeoffs but no clear outcome | Engineers repeat the same analysis repeatedly |
| Changelog for engineers | "Refactored BillingService to use FP approach" | Meaningless to stakeholders; describe user impact |
| Secrets in examples | `JWT_SECRET=my-actual-secret` in examples | Security risk |
| Invalid code examples | Code that doesn't compile | Destroys trust in documentation |

---

## Common Mistakes

1. **Not updating the CHANGELOG for bug fixes** — Every user-visible change deserves a changelog entry.
2. **Forgetting ENV var documentation** — New env vars deployed without documentation cause silent failures in new environments.
3. **ADR after the fact** — ADRs should be created during the pipeline, not months later when no one remembers the context.
4. **Overly technical API docs** — API docs are for consumers (frontend devs, API clients), not for backend engineers. Assume no knowledge of the backend domain.
5. **Missing error documentation** — The most important part of an API response is often the error. Document every error code, not just the happy path.

---

## Decision Records

### ADR-DOC-001: MADR Format for ADRs
**Decision**: All ADRs use MADR (Markdown Architectural Decision Records) format.  
**Rationale**: MADR is lightweight, version-control-friendly, and renders well in GitHub. It enforces a consistent structure that makes decision-finding fast.

### ADR-DOC-002: Keep a Changelog Format
**Decision**: CHANGELOG.md follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) format.  
**Rationale**: Industry-standard format that is human-readable. Clearly separates Added, Changed, Deprecated, Removed, Fixed, and Security sections.

### ADR-DOC-003: Mermaid for All Diagrams
**Decision**: All architectural and flow diagrams use Mermaid syntax embedded in Markdown.  
**Rationale**: Mermaid diagrams are text and render in GitHub/GitLab without external tools. They are version-controlled alongside the code they describe.

### ADR-DOC-004: API Reference is Per-Resource, Per-Version
**Decision**: API docs are organized as `docs/api/v1/[resource].md`.  
**Rationale**: Separating by resource makes navigation fast. Separating by version allows v1 and v2 to coexist during deprecation periods.
