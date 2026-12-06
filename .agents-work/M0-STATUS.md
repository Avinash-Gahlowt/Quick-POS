# M0 Validation Status

Date: 2026-12-06

## Implemented

- Monorepo structure for API, web, contracts, tax package, test utilities directory, and infra.
- Spring Boot application and eight-module package structure.
- Flyway V1 foundation migration.
- PostgreSQL RLS foundation and append-only/immutable DB triggers.
- TFX-001 shared fixture and matching Java/TypeScript calculations.
- Contract-first OpenAPI skeleton.
- React/Vite/Capacitor web scaffold.
- Docker Compose and Dockerfiles.
- Make quality gate and README.

## Green

- Java architecture test.
- Java TFX-001 tax test.
- Web foundation test.
- TypeScript TFX-001 test.
- Backend JAR build.
- Web and tax package builds.

## Remaining M0 Hardening

- Apply and validate Flyway migration against a real PostgreSQL container.
- Run full Docker Compose stack.
- Add migration test and populated migration up/down test.
- Add missing login and health implementation as M1/M0 auth skeleton as directed.

## Deferred External Decisions

- Credit-note number format.
- Production region/domain/TLS.
- M4 printer hardware list.
