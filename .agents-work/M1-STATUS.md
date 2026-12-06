# M1 Status

Date: 2026-12-06

## Implemented

- Public health endpoint.
- First-user Super Admin bootstrap.
- Email/password login with 30-minute JWT access tokens.
- 14-day refresh-token storage and rotation endpoint.
- Sixth-failed-login 15-minute account lock.
- Role-aware JWT security filter.
- Tenant create and list with GSTIN validation and state-code matching.
- Tenant suspend/reactivate endpoints.
- Tenant outlet create/list with backend-generated 4-character Crockford-style code.
- Audit rows for bootstrap, login, tenant creation, and outlet creation.
- RLS-enabled PostgreSQL foundation migration.
- M1 React test console for bootstrap, login, and tenant creation.

## Verified

- Backend unit/MVC tests: pass.
- GSTIN valid/invalid tests: pass.
- React, TypeScript, and backend builds: pass.
- PostgreSQL 16 Flyway migrations V1/V2: pass.
- Live health endpoint: pass.
- Live Super Admin bootstrap: pass.
- Live Super Admin login: pass.

## Remaining M1 Work

- Tenant Admin creation by Super Admin with SMTP temporary password and forced password change.
- Tenant list/search audit details and password reset endpoints.
- Full biller staff management and cross-tenant isolation sweep.
- Real PG RLS role bypass test and 403/404 sweep.
