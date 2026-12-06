# ADR-002: Product decisions confirmed while starting Phase 1

Confirmed by the product owner on 6 December 2026. These close gaps the PRD left open. They are not guesses.

| Topic | Decision |
|---|---|
| Stack vs. the old agent docs | Follow the PRD stack, and retarget the agent pipeline at Java |
| Scope | Phase 1, milestones M0 through M6 |
| Git | Do not commit unless the product owner asks |
| Credit notes (FR-VOID-02) | Not implemented until the product owner supplies the credit-note number format. Voiding a bill (FR-VOID-01) is implemented without a credit note |
| Account lock | On the 6th consecutive failed login, lock the account for 15 minutes |
| Tokens | Access token 30 minutes. Refresh token 14 days, rotated on every use |
| Passwords | Tenant and super admins: minimum 8 characters. Billers: a numeric PIN of at least 4 digits, or a password of at least 4 characters. Temporary password: 12 random characters |
| First user | While the user table is empty, the first account created (email + password) is the Super Admin. Registration then closes. Super Admin creates tenant admins. Tenant admins create billers |
| Outlet code | Crockford base32 of the outlet UUID, 4 characters. On a collision inside the tenant, take the next 4-character window, then a counter |
| Menu copy | Included. Copies are independent afterwards |
| Void categories | Wrong items, wrong payment mode, customer cancelled, duplicate bill, other |
| GSTIN | 15-character Indian GSTIN, including the checksum. The first two digits must match the tenant's state code |

## Still deliberately open

- Credit-note number format (FR-VOID-02).
- Production region, domain, and TLS (OQ-12). Hosting stays local HTTP.
- Login is rate-limited at 30 attempts per minute per IP address, in addition to the account lock. The PRD requires rate limiting and does not give a number. This value is an engineering control and can be changed.
- Customer name is limited to 80 characters. Line notes stay at 60, which the PRD specifies.
- FSSAI, when present, must be 14 digits.
