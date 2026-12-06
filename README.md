# Multi-Tenant POS

Phase 1 implementation of the PRD for a Java/Spring modular monolith with a React/Vite web app and Capacitor Android packaging.

## Source of Truth

- PRD: `PRD_Multi-Tenant_POS__Phase_1__Production_Launch_.pdf`
- Architecture decisions: `docs/adr/`
- Extracted and implementation work logs: `.agents-work/`

## Foundation

- Backend: Java 21, Spring Boot 3, Spring Modulith, jOOQ, Flyway, PostgreSQL 16
- Web: React, Vite, TypeScript
- Android: Capacitor packaging of the web app
- Local services: Docker Compose and Mailpit

## Commands

- `make test` — run backend and TypeScript tests
- `make build` — build backend and web/typeScript packages
- `make up` — start the Docker stack
- `make down` — stop and remove local containers and volumes

Production hosting, TLS, the credit-note number format, and the M4 printer model list remain explicitly deferred.
