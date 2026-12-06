# Project Status

Date: 2026-12-06

## PRD and Prior Work

- Source PRD: `PRD_Multi-Tenant_POS__Phase_1__Production_Launch_.pdf`
- Extracted text: `.agents-work/PRD-extracted.txt`
- Scope: Phase 1, milestones M0 through M6, as recorded in `docs/adr/ADR-002-product-decisions.md`.
- Current repository state: only foundation files exist. There is no Java source, migration, OpenAPI specification, web app, Docker Compose, Makefile, or test suite yet.
- Existing foundation: Maven backend dependencies, base Spring configuration, JSON Logback logging, ADR-001, and ADR-002.
- Git policy: do not commit unless explicitly requested.

## Decisions to Follow as Confirmed

- Java 21 / Spring Boot 3 modular monolith.
- React + Vite + TypeScript web app and Capacitor Android packaging.
- PostgreSQL 16, Flyway, jOOQ, RLS, integer paise, and BigDecimal HALF_UP.
- Docker/local HTTP development.
- Phase 1 scope includes M0-M6.
- Credit notes: deferred until the credit-note number format is supplied; voiding a bill is implemented without a credit note for now.
- Voids use categories: wrong items, wrong payment mode, customer cancelled, duplicate bill, and other.
- Login lock: sixth consecutive failure, 15-minute lock.
- Access token: 30 minutes. Refresh token: 14 days, rotated on every use.
- Outlet code: Crockford base32-style UUID-derived 4-character code with collision handling.
- GSTIN: 15-character Indian GSTIN with checksum and state-code prefix match.
- Menu copy: included.
- Customer name limit: 80 characters. Line note limit: 60 characters.

## Confirmed Open Items

- Credit-note number format.
- Production region, domain, and TLS.
- Postgres backup retention policy with CA confirmation for longer GST records.
- Defined printer hardware/model list for M4 is not present in the repository or PRD.

## Current Plan

1. Establish M0: monorepo structure, Docker Compose, migrations, auth skeleton, test harness, OpenAPI contract, and one-command quality gate.
2. Continue through M1-M6 in milestone order.
3. Write implementation work and decisions under `.agents-work/` after every milestone.

## Stop Conditions

Implementation stops and asks the product owner when a requirement is ambiguous, conflicts with an earlier decision, or requires external facts (CA format, production hosting, or physical printer compatibility).
