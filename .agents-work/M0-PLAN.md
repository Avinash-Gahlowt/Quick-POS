# M0 Foundation Plan

## Milestone Exit Criteria

- Monorepo structure present for backend, web, contracts, tax package, test utilities, and infrastructure.
- Docker Compose provides PostgreSQL, API, web, reverse proxy, migration job, and Mailpit.
- Flyway migrations apply on a fresh database.
- Spring Boot API has an application entry point and health endpoints.
- OpenAPI is the contract source for generated server/client types.
- TFX-001 fixture exists and is executable in Java and TypeScript tax tests.
- One Makefile command runs migrations, tests, contract checks, lint/type checks, and container builds.
- A fresh clone reaches the running stack through the documented command.

## Implementation Sequence

1. Repository structure and toolchain.
2. Contract-first OpenAPI skeleton.
3. PostgreSQL, Flyway, RLS foundation, and migration test.
4. Spring Boot modular package boundaries and application entry point.
5. TFX-001 fixture and RED/GREEN tax engine test work.
6. Web Vite/React skeleton and TypeScript tax package.
7. Docker Compose and Mailpit.
8. Make quality-gate command and documentation.

## Open Items Requiring Product Owner Decisions

- Credit-note number format: deferred; void behavior will follow ADR-002 and will not emit credit notes.
- Production region, domain, TLS: deferred.
- Printer model list: needed in M4 only; no assumption is made for pilot hardware.
- CA-confirmed GST record retention: online minimum remains at least one year; longer policy is deferred.

## TDD Sequence

No production behavior is added before a failing test exists. M0 first adds tests for the tax fixture, migration/RLS foundation, application health, and module boundaries. Each test set is run RED, implemented minimally, run GREEN, and then refactored.
