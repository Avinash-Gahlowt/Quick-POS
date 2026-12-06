# ADR-001: Java modular monolith and a TypeScript tax port

## Status

Accepted. Decided in the PRD, section 6.6 and OQ-8.

## Decision

The backend is Java 21 and Spring Boot 3, structured as a Spring Modulith modular monolith. Modules are identity, tenancy, catalog, billing, reporting, audit, notifications, and platform. Modules call each other's public interfaces only.

PostgreSQL 16 is the system of record. Schema changes go through Flyway. Queries go through jOOQ. Amounts are stored as integer paise. Tax arithmetic uses `BigDecimal` with half-up rounding.

The web app and the Android app are one React + Vite codebase. Android packaging is Capacitor. A TypeScript port of the tax rules (`packages/pos-tax`) drives live cart totals and must match the Java engine on the shared fixtures, starting with TFX-001.

Go was considered and was not chosen. The agent pipeline's implementer is the Java Implementer.

## Consequences

There is no shared runtime between the Java engine and the TypeScript port. The JSON fixtures are the contract between them.
