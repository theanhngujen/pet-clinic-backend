# 06 – Authentication, Authorization and Security

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-06 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 17 Security & Privacy](../requirements/17-security-and-privacy.md), [SRS 03 §6 Role matrix](../requirements/03-stakeholders-and-actors.md#6-rolepermission-matrix-role-templates), [SRS Global Rules](../requirements/06-business-rules/global-business-rules.md), [04 §7–8](04-api-design.md#7-frontend-authentication-integration) |

## 1. Security architecture overview

```mermaid
flowchart LR
  B["Browser (frontend repo)"] -->|"TLS 1.2+ / HSTS"| P["Reverse proxy (Caddy)<br/>TLS, body size limit"]
  P --> F1["RequestIdFilter"] --> F2["RateLimitFilter"] --> F3["CORS"] --> F4["BearerTokenFilter<br/>(JWT ES256)"] --> F5["SessionCheck<br/>(check on every request)"] --> F6["ContextFilter<br/>(RequestContext, app.org_id)"]
  F6 --> C["Controller"] --> S["Application service<br/>AuthorizationService.require(...)"]
  S --> DB[("PostgreSQL + RLS")]
```

## 2. Authentication

### 2.1 Mechanisms (ADR-005)

| Item | Design | Requirement |
|---|---|---|
| Identity store | Own `iam` schema; one platform identity per person | DEC-01, BR-DAT-012 |
| Password hashing | Argon2id (m = 19 MiB, t = 2, p = 1; parameters in config, rehash on login when they change) | NFR-SEC-01 |
| Password policy | Min 8 (owner) / 10 (staff), max 128, no composition rules, breached-password check against a local list (OD-08) | NFR-SEC-01 |
| Contact verification | 6-digit OTP, hashed, 5 min expiry, ≤ 5 attempts, 60 s resend cooldown, per-destination and per-IP limits | FR-AUTH-002, NFR-SEC-06 |
| Lockout | After N consecutive failures (N = 5, configurable) the account is temporarily locked with exponential back-off (1, 2, 4 … min, max 60 min) and the user is notified. Wrong second factors at sign-in or step-up count towards the same N, and a right password does not clear the counter while a second factor is still due; a completed sign-in or step-up after the lock ends, or a password reset, clears it. The per-identifier rate limit (§9) is aligned with N | FR-AUTH-003.AC2, THR-12 |
| Second factor | TOTP (preferred), SMS or email OTP fallback, 10 single-use recovery codes. Available to every user. Mandatory for PLATFORM_ADMIN, PLATFORM_SUPPORT, ORG_OWNER and any role the organization flags as privileged (organization setting listing privileged role codes; off by default for other templates) — exactly the BR-SEC-010 scope. Enrolment asks for the password again (counted by the lockout), so an access token alone cannot put a second factor on the account | NFR-SEC-02, BR-SEC-010, THR-12 |
| Step-up | Re-authentication (password + second factor) valid 5 min; required for role grants, exports, merges, refunds above threshold, break-glass approval | BR-SEC-010 |
| Social sign-in | Google OIDC authorization code + PKCE, code exchanged by the backend; `id_token` verified (iss, aud, nonce); sign-in only for an already linked identity or new registration; never auto-link by email | FR-AUTH-004, EXT-05 |
| Account recovery | OTP to a verified channel; on success revokes all sessions and removes TOTP and its recovery codes (a lost or planted factor must not outlive the reset; the user enrols again, and privileged functions stay blocked until then, FR-AUTH-006 AC1); the SMS notice says whether 2FA was removed | FR-AUTH-005, BR-SEC-006, THR-12 |

- **Code shape (User module, `identity.internal.user`):** The `UserAccount` aggregate holds the account status, profile, password hash, contacts and lockout and owns their transitions (Q09); `UserAccounts` persists it in `user_account`, `credential` and `user_contact`; `Users` runs each use case (load, transition, save). Together they own account status, password hashing and rehash, lockout (including the in-memory counters for unknown identifiers) and the contact rules (a phone verified by an open user, takeover of a pending phone, BR-DAT-012). Three operations, each inside the caller's transaction: `register` (registered, or phone taken), `verifyContact` (verified, or held elsewhere; a concurrent verification of the same contact ends in `DUPLICATE` through the unique index) and `authenticate` (authenticated, or refused as invalid credentials or locked; for a user with a second factor a right password keeps the failure count, with the lock this attempt started and, on the first lock of a streak, the phone to notify). The use cases keep OTP, consent, audit, sessions and outbound messages. PHS-04 adds `findRecoveryContact` (the verified phone or email of an active user, or nothing), `resetPassword` (new hash, lockout cleared; refused for a user no longer active) `reauthenticate` (the step-up password check, with the sign-in lockout) and `completeSecondStep` (refuses a user closed or locked since the password step, counts a wrong second factor like a wrong password, clears the count on success). Identifiers are compared as `citext`, so emails match in any case. Password change for a signed-in user has no endpoint yet.
- **Code shape (PHS-04):** `PasswordRecoveryService` (`identity.internal.recovery`) sends a `PASSWORD_RESET` OTP to the verified contact, or stores a decoy challenge whose code is never sent and never matches, so unknown identifiers get the same answer, limits and work (FR-AUTH-005 AC2); a matching code resets the password, ends every session (`PASSWORD_RESET`), cancels open second-factor steps, removes TOTP (`TwoFactor.removeForPasswordReset`) and notifies the verified phone. The second-factor module (`identity.internal.twofactor`): the `SecondFactor` aggregate owns enrolment, confirmation, TOTP replay protection (`last_used_step`) and single-use recovery codes; `SecondFactors` stores the secret through the shared `FieldEncryption` (AES-256-GCM envelope, KEKs from `PHSMS_FIELD_ENCRYPTION_KEYS`, first one active, row id as associated data); `TwoFactor` enrols, confirms, disables and verifies. `SignInService` answers `202` with a `login_challenge` when a second factor is confirmed, checks the password before TOTP enrolment (`startTotpEnrolment`) and runs step-up: password (counted by the lockout) plus TOTP or recovery code, then `Sessions.stepUp` sets `step_up_at`. Sensitive operations check `VerifiedSession.steppedUp(now)` and answer `403 STEP_UP_REQUIRED`. SMS or email OTP as a second factor, and `PASSWORD_AND_OTP` step-up, wait for the organization 2FA policy.

### 2.2 Tokens and sessions

| Token | Format | Lifetime | Storage (browser) |
|---|---|---|---|
| Access token | JWT, ES256, `kid` header; claims `sub`, `sid`, `ctx {type, org, emp, branches}`, `amr`, `auth_time`, `exp`, `iat`, `jti` | 5 min | Memory only |
| Refresh token | 256-bit random, stored as SHA-256 hash, rotated on every use, family-based reuse detection | Staff: 30 min idle / 12 h absolute; Owner: 30 days idle / 90 days absolute. Platform Admin: 15 min idle / 8 h absolute | Cookie `__Secure-phsms_rt`; `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth` |

- **Revocation (Q49).** Check session validity and the authoritative scope/version on each request. A cached permission set is usable only for the current version. Every instance rejects revoked access on the next request after commit. PHS-03 already reads sessions from PostgreSQL. Scope version checks are PHS-07 work.
- **Permissions are not in the token.** They are resolved per request from the active context's role assignments (cached with the same 30 s TTL), so role changes take effect without re-login.
- **Signing keys:** ES256 key pair from the secret store; JWKS endpoint `/.well-known/jwks.json` for future consumers; rotation with overlapping `kid`s.
- **Code shape (session module, `identity.internal.session`):** The `AuthSession` aggregate owns the idle and absolute limits, rotation, reuse detection and revocation (Q09, Q42); `AuthSessions` persists it with its refresh tokens; `Sessions` starts (inside the caller's transaction), refreshes, ends and verifies sessions. Success returns a *session grant* (access token and refresh token, each with its expiry, and the active context); a refused refresh or access token returns a *session rejection* reason: `INVALID` (unknown or forged), `EXPIRED` (genuine access token past `exp`), `ENDED` (revoked, timed out or reuse detected). The web layer maps them to `TOKEN_INVALID`, `TOKEN_EXPIRED` and `SESSION_REVOKED`. Authenticated requests carry the verified session as their principal; nothing outside the module reads token claims.

### 2.3 Sign-in sequence with 2FA

```mermaid
sequenceDiagram
  autonumber
  participant FE as Frontend
  participant API as identity
  participant DB as PostgreSQL
  FE->>API: POST /auth/login {identifier, password}
  API->>DB: load user + credential, check lockout
  API->>API: Argon2id verify (constant-time path for unknown users)
  alt 2FA required
    API->>DB: create LOGIN_2FA challenge
    API-->>FE: 202 {challengeId, methods}
    FE->>API: POST /auth/login/2fa {challengeId, method, code}
    API->>DB: verify, consume challenge
  end
  API->>DB: create auth_session + refresh_token (family)
  API->>DB: audit LOGIN_SUCCESS
  API-->>FE: 200 {accessToken, context} + Set-Cookie refresh
  Note over FE,API: later
  FE->>API: POST /auth/refresh (cookie, X-PHSMS-CSRF)
  API->>DB: token used? → revoke family (theft) : mark used, issue new
  API-->>FE: 200 {accessToken} + rotated cookie
```

### 2.4 Context switching (FR-AUTH-012, BR-SEC-003)

- A session has one active context: `OWNER`, `STAFF(org, employee, branch scope)` or `PLATFORM`.
- `POST /auth/context` validates membership and active role assignments, updates the session, and returns a new access token and invalidates the previous context token for that session. Permissions from different organizations, or from owner and staff contexts, are never combined.
- `/me/**` has two kinds of endpoints. **Account endpoints** (`/me/sessions`, `/me/2fa/**`, `/me/contexts`, `/me/notifications`, `/me/notification-preferences`, `/me/consents`, `/me/invitations/**`, `/me/data-subject-requests`) accept any context, because they act on the user, not on tenant data. **Owner endpoints** (pets, appointments, payments, quotations, approvals, timeline) require `OWNER` context. Staff endpoints reject `OWNER` tokens. The staff day schedule is `/staff-schedule` (STAFF context), not under `/me`.

## 3. Browser integration: CORS, cookies, CSRF

| Topic | Design |
|---|---|
| CORS | Exact origin allow-list per environment ([04 §8](04-api-design.md#8-cors)). Credentials allowed. |
| Site topology (OD-03, resolved 2026-12-10: same-site subdomains) | **Chosen:** frontend and API on subdomains of one registrable domain → refresh cookie is first-party (`SameSite=Strict`). **Fallback A:** frontend host proxies `/api/*` to the backend (same origin; works on Vercel/Netlify/Cloudflare Pages rewrites). **Fallback B (not recommended):** cross-site cookie `SameSite=None; Partitioned` — breaks in browsers that block third-party cookies. |
| CSRF | Bearer-token endpoints are not CSRF-exposed (no ambient credentials). The two cookie endpoints (`/auth/refresh`, `/auth/logout`) require `X-PHSMS-CSRF: 1` (forces a CORS preflight) **and** an `Origin` in the allow-list. |
| XSS impact limits | Access token in memory only; refresh token unreadable by JS; short token lifetime. CSP is the frontend's responsibility. |
| API response headers | `Strict-Transport-Security: max-age=31536000; includeSubDomains`, `X-Content-Type-Options: nosniff`, `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store` (NFR-SEC-04) |
| Return URLs | Payment `returnUrl` and OAuth `redirectUri` must match the origin allow-list (open-redirect protection). |

## 4. Tenant isolation

Defence in depth for BR-SEC-001 / THR-03 / RSK-04:

| Layer | Control |
|---|---|
| 1 Token | Organization comes from the session's active context, never from URL or body |
| 2 Service | `AuthorizationService.require(permission, target)` checks `target.orgId == ctx.orgId` and branch scope (BR-SEC-002) |
| 3 Repository | Base repository adds `org_id = :ctxOrg` to every tenant query; module-owned JdbcClient adapters bind the session tenant in SQL |
| 4 Database | RLS policies on tenant tables using `SET LOCAL app.org_id`, fail-closed when unset; bypass only by connection role (`phsms_jobs`, `phsms_xread`), never by a session variable; composite tenant FKs prevent cross-tenant links ([03 §1](03-data-model.md#1-physical-conventions)) |
| 5 Caches, jobs, exports | Tenant ID in every cache key; jobs iterate tenants explicitly and set `app.org_id` per tenant; exports scoped to the active org |
| 6 Tests | Multi-tenant fixture: every endpoint is called with another tenant's IDs and must return 404 (NFR-SEC-03) |

Purpose-limited paths include own membership lookup and a conflict-only global schedule check (Q33/Q48), plus owner-visible projections (`/me/**`), consented sharing (R2, BR-PET-005), break-glass (BR-SEC-005). Each is a dedicated read-only repository on the `phsms_xread` pool ([03 §2](03-data-model.md#2-database-roles)) with a mandatory predicate (current ownership or delegation scope; active sharing consent and category; active grant) and its own audit action. Webhook tenant resolution (`merchant_account.webhook_key`) uses the same pool, then switches to `app.org_id` of the resolved tenant for processing.

## 5. Authorization model

### 5.1 Permission evaluation

```
allowed = context.type matches endpoint audience
      AND permission ∈ union(roles of active context)          -- BR-SEC-003
      AND target.orgId == context.orgId                          -- BR-SEC-001
      AND (role scope = ORG OR target.branchId ∈ scope.branches) -- BR-SEC-002
      AND qualification valid, if the permission requires one    -- BR-MED-001, DEC-18
      AND object rule holds (e.g. attending vet for draft edit, not own invoice for discount)
fields  = filter by field class (ADMIN_SUMMARY / CLINICAL / ALERTS)  -- BR-SEC-004
```

- Permission codes are `resource.action` (e.g. `encounter.finalize`, `refund.approve`, `report.export`), seeded from the SRS role matrix as **role templates** (FR-AUTH-008). Custom roles (R2) can only select from the catalogue and cannot exceed BR-SEC-004 limits.
- Clinical read scope across branches is an organization setting (`CLINICAL_ACCESS` policy), default **organization-wide read for veterinarians** as approved in Q47 (OD-04 resolved).
- Manager full clinical read is off by default and audited when on (BR-SEC-004 b).
- Caregivers: owner-context checks include delegation scopes and expiry (BR-SEC-008).
- Privilege escalation guards: a Branch Manager cannot grant ORG_OWNER or roles outside their branches; grants need step-up (THR-05, FR-AUTH-009).

### 5.2 Owner-visible data (BR-SEC-007)

Owner endpoints read through dedicated projections that include only: finalized encounter versions' owner summaries, vaccination records, issued prescriptions, released lab results (if the org enables it), surgery owner summaries, grooming and boarding records, invoices and receipts. Drafts and staff-only notes are never selected.

### 5.3 Break-glass (BR-SEC-005, FR-ADM-004)

Request with ticket and justification → approval by the Organization Owner (or two platform approvers in an emergency, with immediate tenant notification) → time-boxed (≤ 4 h, DB check), read-only grant. While active, the agent's PLATFORM context gets a read-only tenant scope; every read is audited with the grant ID and is visible to the tenant.

## 6. Data protection

| Topic | Design | Requirement |
|---|---|---|
| In transit | TLS 1.2+ at the proxy; HSTS; provider calls over HTTPS only | NFR-SEC-04 |
| At rest | Encrypted block volume (VM provider default), encrypted object storage, encrypted backups (WAL-G libsodium) | NFR-SEC-05 |
| Field-level | AES-256-GCM envelope encryption for C1 secrets (`merchant_account.credentials_enc`, `totp_secret`) and identity numbers; KEK from secret store, `key_id` column for rotation | NFR-SEC-05, NFR-SEC-10 |
| Secrets | Environment variables injected from the host secret store / GitHub Environments; never in Git, logs or API responses; masked in UI (`****1234`) | NFR-SEC-10 |
| Logs | JSON logs with IDs only; a Logback masking converter removes phone, email and token patterns; request/response bodies are not logged | NFR-OBS-01 |
| Notifications | Templates contain no clinical placeholders; CI lint rejects them | NFR-PRV-06 |
| Privacy | Consent records versioned ([03 §5.1](03-data-model.md#51-iam)); DSR workflow with deadline tracking (J17); anonymisation map ([03 §7](03-data-model.md#7-personal-data-inventory-anonymisation-targets-br-dat-009)) | NFR-PRV-01..06 |

## 7. Files (NFR-SEC-07, THR-07)

1. Upload through the API (`multipart/form-data`), max 20 MB enforced at proxy and app.
2. Detect type from content (Apache Tika) against an allow-list per purpose (JPEG, PNG, WebP, HEIC, PDF). SVG and HTML are rejected.
3. Strip image metadata (EXIF/GPS) for owner-shared photos.
4. Store under a random object key in a **private** bucket; status `PENDING` until the ClamAV scan returns `CLEAN` (infected → delete object, `INFECTED`, security event).
5. Downloads: authorize, then return a signed GET URL (≤ 10 min) on the storage domain with `Content-Disposition: attachment` for non-images. Files are never served from the API origin.

## 8. Audit trail

| Item | Design | Requirement |
|---|---|---|
| What | Security events, all writes to C2/C4 data, reads of clinical data outside the owner's normal path (cross-branch, sharing, break-glass, manager full read), exports, role changes, policy changes, audit queries | BR-DAT-002, SRS 17 §6 |
| When | Written by `AuditWriter` in the same transaction as the change; reads use a separate short transaction | BR-DAT-002 |
| Content | Actor, context, action, target, pet, outcome, reason, request ID; change summary lists field names (values only for non-clinical fields) | NFR-OBS-01 |
| Tamper evidence | Insert-only grants + trigger; job J10 runs each minute and seals the unsealed rows whose `xact_id` is below `pg_snapshot_xmin(pg_current_snapshot())` (i.e. their transactions can no longer be in flight) as one batch: `batch_hash = SHA-256(canonical rows in seq order)`, `chain_hash = SHA-256(prev_chain_hash ‖ batch_hash)`, stored in `audit_seal` with the sealed `seqs`. Sealing by batch avoids gaps when transactions commit out of `seq` order; daily chain head exported to object storage under a separate account | NFR-AUD-01 |
| Query | `GET /audit-events` (scoped), owner access trail; audit queries are audited | NFR-AUD-03, FR-ADM-003 |

## 9. Rate limiting and abuse (NFR-SEC-06)

| Endpoint group | Key | Limit (PROPOSED) |
|---|---|---|
| `/auth/login`, `/auth/login/2fa`, `/auth/step-up`, `/me/2fa/totp` (enrolment) | IP and identifier | 10 / min / IP per operation; 5 / 15 min / identifier (the lockout; a 2FA challenge allows 5 attempts) |
| OTP send | Destination and IP | 1 / 60 s, 5 / h per destination; 20 / h per IP; SMS daily budget per org with alert (SMS pumping) |
| `/public/**` | IP | 60 / min |
| Search (`/customers?q=`) | User | 30 / min |
| Exports | User | 5 / h; step-up |
| Webhooks | Provider + IP allow-list where published | 300 / min |

## 10. Threat → control mapping

| Threat | Controls in this design |
|---|---|
| THR-01 Broken access control | §5 evaluation, deny-by-default, role × endpoint negative test matrix in CI |
| THR-02 IDOR | UUIDv7 IDs + object checks; 404 for foreign objects; ID-swap tests |
| THR-03 Cross-tenant leakage | §4 six layers; tenant-keyed caches; tenant-scoped search indexes |
| THR-04 Medical record misuse | Field classes, immutable versions, read audit |
| THR-05 Privilege escalation | Grant constraints, step-up, DTO allow-lists |
| THR-06 Payment manipulation | Server-side amounts, callback verification order, unique txn ID, invoice lock ([07](07-transactions-concurrency.md)) |
| THR-07 File uploads | §7 |
| THR-08 QR exposure | Opaque 128-bit tokens, revocable, minimal landing data (R4) |
| THR-09 Races / double booking | Resource locks ([07 §3](07-transactions-concurrency.md#3-concurrency-control)) |
| THR-10 Lost updates | `If-Match` versions |
| THR-11 Double payment / deduction | Idempotency keys + unique source keys |
| THR-12 Account takeover, SMS pumping | Argon2id, 2FA, lockout, OTP limits, SMS budget |
| THR-13 Insider misuse | Break-glass only, audited, tenant-visible |
| THR-14 Notification leakage | Template lint, no clinical placeholders |
| THR-15 Export exposure | Step-up, rate limit, audit, async files with short expiry |

Verification: OWASP ASVS L2 checklist and dependency scanning in CI (NFR-SEC-11); penetration test before go-live (NFR-SEC-03).

## Approved backend decisions

### Q42

**Session lifecycle.** Use five-minute ES256 access tokens, multiple devices, remote revocation and strict refresh rotation. Owner idle/absolute limits are 30/90 days, staff 30 minutes/12 hours, platform admin 15 minutes/8 hours. Clients serialize refresh requests per session. Replay of a used token ends the family, including concurrent refresh.

### Q43

**Active context.** Each session has one OWNER, STAFF or PLATFORM context. List the caller's own memberships via /me/contexts. Switching through /auth/context revalidates membership, role scope and 2FA, issues a new token and invalidates the previous context token of that session.

### Q44

**RBAC and object policy.** Combine role permissions with active employment, tenant, branch, object, qualification and workflow state. Store branch-scoped grants in role_assignment_branch with tenant-safe FKs. The attending qualified vet signs within the assigned scope.

### Q48

**Tenant isolation.** Share PostgreSQL, using module-owned schemas, org_id, branch scope, tenant-safe composite FKs and enforced RLS. Derive tenant context from the authenticated session. Scope exceptions to their purpose: own memberships, owner-visible views, consented sharing, support grant, schedule conflicts and gateway tenant resolution. Restrict both predicates and returned fields.

### Q49

**Immediate revocation.** On every instance, the first request after commit observes revocation. Check session state and the current authorization version in PostgreSQL before using cached permissions. Logout affects one session, logout-all and password reset affect all sessions, offboarding affects the organization context, role removal affects its grant scope, administrative account lock affects all access.
