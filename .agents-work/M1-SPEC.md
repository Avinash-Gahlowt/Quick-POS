# M1: Tenancy and Super Admin

## Scope

FR-AUTH-01 through FR-AUTH-04; FR-SA-01 through FR-SA-07; FR-OUT-01 through FR-OUT-04; FR-AUD-01.

## Vertical Slice for Testing

1. `GET /health` responds without authentication.
2. While `users` is empty, `POST /auth/bootstrap` creates the sole initial Super Admin.
3. Registration closes after the first Super Admin exists.
4. `POST /auth/login` issues access and refresh tokens for valid credentials.
5. Invalid credentials fail; the sixth consecutive failure locks the account for 15 minutes.
6. Super Admin creates, lists, edits, suspends, reactivates, and searches tenants.
7. Super Admin creates the first Tenant Admin and receives the temporary password email behavior.
8. Tenant Admin creates outlets with backend-generated 4-character Crockford-style codes.
9. Cross-tenant tenant and outlet requests return 404.
10. Admin/Super Admin endpoints reject BILLER credentials with 403.

## Confirmed Decisions

- Access token 30 minutes.
- Refresh token 14 days and rotated.
- Sixth failed login locks for 15 minutes.
- Temporary password 12 random characters.
- Tenant Admin password minimum 8 characters.
- GSTIN 15 characters with checksum and matching state code.
- Hosting remains local HTTP.
