# PHS-03 Sign-in, refresh, logout

Status: ready-for-agent
Delivery: done
Priority: P1
Blocked by: 02
Decisions: OD-03 resolved 2026-12-10 (same-site subdomains; refresh cookie `SameSite=Strict`)

## Scope

`POST /auth/login`, `/auth/refresh`, `/auth/logout`; ES256 access token, refresh cookie, CSRF header and Origin check, CORS, lockout.

## Requirements

FR-AUTH-003, FR-AUTH-007 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-030..033, TC-API-040, TC-API-042..044, TC-API-048, TC-API-049, TC-SEC-050, TC-SEC-051, TC-SEC-056, TC-SEC-057, TC-SEC-059..061, TC-SEC-087, TC-SEC-074

## Acceptance criteria

- ES256 access token valid 5 min
- Refresh-cookie rotation requires `X-PHSMS-CSRF: 1` and an allowed `Origin`
- Lockout after 5 failures with 1→60 min back-off
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-SEC-074 from PHS-02. PHS-02 has no long-lived secret tokens; the first are refresh tokens.
- 2026-12-11: Done. `./mvnw verify` green (68 tests: 3 unit, 65 integration). Delivered: `POST /auth/login`, `/auth/refresh` and `/auth/logout` on the generated contract interfaces. ES256 access tokens (5 min; `kid` from `PHSMS_JWT_SIGNING_JWK`), checked on the injected clock with zero skew and against the session on every request. Refresh tokens are 32 random bytes stored as SHA-256 and rotate on use; reusing a used token revokes the session. The `__Secure-phsms_rt` cookie is `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`. Refresh and logout require `X-PHSMS-CSRF: 1` and an allowed `Origin`. CORS uses an exact-origin allow-list (`PHSMS_CORS_ORIGINS`), and browser calls to webhooks are refused. Lockout starts after 5 failures, with a 1→60 min back-off and one SMS notice per lock streak. Unknown identifiers lock the same way (in memory) and cost the same Argon2id run, so neither the message nor the lock reveals whether an account exists. Sign-in is limited to 10 per minute per IP, with `RateLimit-*` headers. 403 and 429 answers from the security filters are logged at WARN. Added the `iam.auth_session` and `iam.refresh_token` migrations.
- 2026-12-11: Spec changes: the contract adds `403` to `/auth/refresh` and the `RateLimit-*` header components on `429`. Responses omit null fields (`non_null`, SDS 04 §3). J13 also purges refresh tokens more than 1 day past expiry (SDS 08, TC-NJ-022). In STD TC-SEC-059, an expired genuine token is now `TOKEN_EXPIRED`, matching TC-API-042 and FI-03. SDS 06 §2.2 notes that R1 checks the session without a cache.
- 2026-12-11: Re-homed tests: TC-SEC-057 staff lifetimes → PHS-05 (the first staff context); TC-API-049 → PHS-21 (needs `/me/notifications`, `/me/pets`, `/staff-schedule`); TC-SEC-050 staff password lengths → PHS-07; TC-SEC-061 org SMS budget → PHS-13; TC-SEC-060 `/public/branches` part → PHS-11; TC-SEC-060 webhook part and the TC-API-032 webhook rejection beyond preflight → PHS-23. Owner session list and revoke (`/me/sessions`) → PHS-04.
- 2026-12-11: Tests that passed on their first run (they confirm behaviour, they were not red first): TC-SEC-074, TC-SEC-050, TC-NJ-022 refresh-token purge, and the FR-AUTH-003 AC3 same-message check.
- 2026-12-11: Left open: two tabs refreshing at the same moment present the same token, so the second counts as reuse and ends the session (needs a decision: a short grace window, or the frontend serialising refresh). There is no JWKS endpoint yet (one key, verified in process). `authz_epoch` and the session cache wait for role changes (PHS-07). Lock notices have no SMS budget beyond one per streak (PHS-13). The unknown-identifier lock is in memory and resets on restart (single instance, SDS 11 DA-03). The login limiter sits before authorization rather than where the SDS 06 §1 diagram shows it, so that 429 answers keep their CORS headers.
- 2026-12-11: Follow-up refactor (architecture review): the session code moved into one module, `identity.internal.session`. `Sessions` now starts, refreshes, ends and verifies sessions, and the controller only maps the session grant to HTTP. The access-token signing key and session lifetimes moved there too. Behaviour is unchanged: the L4 tests pass untouched. New L2 tests in `SessionsIT` cover idle expiry capped by absolute expiry, refresh after logout, expired vs ended vs invalid at verification, start outside a transaction, and two concurrent refreshes with one token (pins the open two-tab behaviour).
- 2026-12-11: Follow-up refactor (architecture review): the credential check and lockout moved into the User module (`identity.internal.user`, SDS 06 §2.1). `Users.authenticate` looks up the user, applies the lock (real and unknown identifiers alike), checks the password, counts failures and rehashes; `SignInService` keeps the audit events, the lock SMS and starting the session. Behaviour is unchanged: the L4 tests pass untouched. New L2 tests in `UsersIT` cover the first-lock-only notice phone, unknown identifiers locking like known ones, a successful sign-in clearing the count, and operations outside a transaction.
- 2026-12-12: Baseline review against Q01–Q70. Changes, behaviour unchanged (all L4 tests pass untouched):
  - Q42 closes the open "two tabs" item: clients serialise refresh per session, and replay of a used token ends the family, also for concurrent refreshes. The current behaviour is the agreed one.
  - Q42: platform sessions get their own limits, 15 min idle / 8 h absolute (`SessionLifetimes`, `SessionLifetimesTest`); before, PLATFORM fell back to the staff limits.
  - Q09: the `AuthSession` aggregate owns idle and absolute limits, rotation, reuse detection and revocation; `AuthSessions` persists it and its refresh tokens; `Sessions` keeps `start/refresh/end/verify`. New L1 tests in `AuthSessionTest`, written together with the aggregate.
  - Q08: `SignInService` → `identity.internal.signin`; web and security classes (controller, CORS, cookie guard, rate limit, entry point) → `identity.internal.web`.
  - Verified: `./mvnw verify` green, 23 unit and 80 integration tests (Docker Desktop, PostgreSQL 17 Testcontainers). Not run: migration upgrade from a database at the previous schema (the two new migrations only add or replace functions).
