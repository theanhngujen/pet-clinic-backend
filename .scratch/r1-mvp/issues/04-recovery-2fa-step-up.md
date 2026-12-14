# PHS-04 Recovery, 2FA, step-up, OAuth

Status: ready-for-agent
Delivery: open
Priority: P1 (OAuth P3)
Blocked by: 03
Open decisions: OD-08

## Scope

`POST /auth/login/2fa`, `/auth/step-up`, password recovery, Google OIDC sign-in.

## Requirements

FR-AUTH-004 (S), FR-AUTH-005, FR-AUTH-006. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-041, TC-API-046, TC-API-047, TC-SEC-053..055, TC-SEC-058, TC-SEC-072

## Approved scope (Q41, Q42, Q46)

Privileged enrollment gates privileged context access. Personal owner actions remain available. Platform Admin timeout is 15 min idle / 8 h absolute. Verify strict refresh replay and multi-device revocation. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Step-up required for sensitive actions
- Recovery does not reveal whether an account exists
- TOTP secrets encrypted at rest
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: From PHS-02: the breached-password check (SDS 06 §2.1, NFR-SEC-01) waits for OD-08 and applies to registration, reset and change; add it here once the list source is decided.
- 2026-12-11: From PHS-03: owner session list and revoke (`/me/sessions`). `iam.auth_session` already records user agent, IP hash and revocation reason.
- 2026-12-11: Session code is now one module (`identity.internal.session`, see PHS-03 comments). 2FA, Google sign-in and step-up add their "how the user authenticated" input to `Sessions.start` here (it is fixed to OWNER and `amr=[pwd]` today); `/me/sessions` adds list and revoke operations to the same module.
- 2026-12-11: User code is now one module (`identity.internal.user`, see PHS-02/03 comments). Password reset and change, clearing the failure count on reset (SDS 06 §2.1 lockout row) and the breached-password check (OD-08) are added to `Users` here; recovery calls `Users`, not its own SQL on `user_account`, `credential` or `user_contact`.
- 2026-12-14: Delivered on `feature/account-recovery-2fa` (Delivery stays `open`: Google sign-in and OD-08 below). `./mvnw verify` green: 38 unit and 108 integration tests (Docker Desktop, PostgreSQL 17 Testcontainers), architecture and modularity tests included. Spectral (`stoplight/spectral`, `--fail-severity=error`): 0 errors.
  - Contract first (OD-17): `POST /auth/password-resets`, `/auth/password-resets/confirm`, `/me/2fa/totp`, `/me/2fa/totp/confirm`, `/me/2fa/totp/disable`, `GET /me/sessions`, `POST /me/sessions/{sessionId}/revoke`; `/auth/step-up` adds `400`, `403` and method `PASSWORD_AND_RECOVERY_CODE`; `/auth/login/2fa` adds `400`. Additive only. The `/me/2fa/**` and `/me/sessions/**` operations use the new `account` tag (generated `AccountApi`, `AccountController`).
  - FR-AUTH-005: a 6-digit `PASSWORD_RESET` OTP (5 min, 5 attempts, single use) to the verified phone or email. Unknown identifiers get a stored decoy challenge whose code is never sent and never matches, so answer, send limits and later `OTP_INVALID` look the same (TC-SEC-058); neither path hashes a password before the code matches (same timing class; not measured). Success: new Argon2id hash, lockout cleared, every session ended (`PASSWORD_RESET`), open 2FA sign-in steps cancelled, SMS `PASSWORD_CHANGED`, audit `PASSWORD_RESET_REQUESTED` / `PASSWORD_RESET`. A code checks only for its own purpose.
  - FR-AUTH-006: TOTP (RFC 6238, SHA-1, 6 digits, 30 s, ±1 step, each step accepted once) with 10 single-use recovery codes stored as keyed hashes. Secret in `iam.totp_secret.secret_enc` as an AES-256-GCM envelope (`FieldEncryption`, KEKs from `PHSMS_FIELD_ENCRYPTION_KEYS`, row id as associated data, `key_id` for rotation) — TC-SEC-072. Sign-in with a confirmed factor answers `202 {challengeId, methods}` without tokens or cookie; `/auth/login/2fa` gives tokens with `amr [pwd, otp]` (TC-API-041); 5 attempts per challenge, 5 minutes. Recovery code works once (TC-SEC-055).
  - Step-up (BR-SEC-010): password (counted by the sign-in lockout) and TOTP or recovery code; `auth_session.step_up_at`, valid 5 minutes, read on every request with the session check (`VerifiedSession.steppedUp`); not renewed by refresh. Without a factor: `403 TWO_FACTOR_ENROLMENT_REQUIRED`. `/me/2fa/totp/disable` is the first sensitive action and answers `403 STEP_UP_REQUIRED` without it. `/auth/login/2fa` and `/auth/step-up` are limited like sign-in (10 / min / IP, separate window per operation).
  - FR-AUTH-007 (from PHS-03): `/me/sessions` lists active sessions newest first with `current`; revoke ends any own session (`USER_REVOKED`, audited), another user's is `404`. Multi-device revocation verified for reset and revoke (access and refresh tokens rejected on the next request).
  - Migration `V2026_12_14_0900__iam_recovery_two_factor.sql`: `iam.totp_secret`, `iam.login_challenge` (platform-level, no RLS; added to the TC-DB-003 global list), new revoke reasons, J13 purges login challenges. Verified on a fresh database (all ITs) and on upgrade: applied by psql to a PostgreSQL 17 database at the previous schema holding PHS-03 session rows; old rows stay valid, the new reasons are accepted, `iam.purge_expired` still runs only for `phsms_jobs`.
  - Shared kernel: `ForbiddenException` (403) and `NotFoundException` (404) join the sealed `DomainException`; problem texts for `STEP_UP_REQUIRED`, `TWO_FACTOR_ENROLMENT_REQUIRED`, `INVALID_STATE_TRANSITION` (vi, en).
  - Docs: SDS 03 §5.1 (`totp_secret`, `login_challenge`, revoke reasons), SDS 06 §2.1 code shape and §9 limits, SDS 08 J13, SDS 09 environment variables. Traceability regenerated: no change (SRS and STD untouched).
  - Deployment: `PHSMS_FIELD_ENCRYPTION_KEYS` is a new required secret (`.env.example`, `docker-compose.yml`); staging and production need it before this ships.
- 2026-12-14: Tests written together with the code, not red first: the L1 tests (`TotpTest` with the RFC 6238 vectors, `SecondFactorTest`, `FieldEncryptionTest`, new `AuthSessionTest` cases) and the L4 tests (`PasswordRecoveryIT`, `TwoFactorIT`, `MySessionsIT`). Three failed on the first run and were test faults (TC-DB-003 global-table list, a JSON assertion), not behaviour.
- 2026-12-14: Re-homed tests: TC-SEC-053 owner and platform contexts → PHS-05 (`/auth/context` gate), organization-flagged role → PHS-07; TC-API-046 and the role-grant part of TC-SEC-054 → PHS-07; the export part of TC-SEC-054 → PHS-30; the break-glass-approval part → PHS-29. None of those operations exist yet; this ticket delivers the step-up and enrolment checks they call.
- 2026-12-14: Left open:
  - FR-AUTH-004 Google OIDC (P3, TC-API-047) is not built. It needs WireMock as a new test dependency (Q69: approval), a `nonce` in the `/auth/oauth/google` request (the frontend creates it), and a decision on a Google-created user without a verified phone (FR-AUTH-004: phone verification before booking) and on the endpoint that links Google to an authenticated account (AC1).
  - Breached-password check still waits for OD-08 (registration, reset).
  - SMS or email OTP as a second factor and `PASSWORD_AND_OTP` step-up wait for the organization 2FA policy; cashiers without TOTP will need it for refunds above threshold (PHS-24).
  - Password change for a signed-in user has no endpoint in the SDS 04 catalogue.
  - The `otpauth` label is only `PHSMS`; an account name in it would need a decision on showing personal data in authenticator apps.
- 2026-12-14: Code review fixes (red first: five new tests failed before the change, one passed and stays as a regression test):
  - Second-factor guessing: a wrong TOTP or recovery code at `/auth/login/2fa` or `/auth/step-up` now counts towards the sign-in lockout, and a right password no longer clears the count while a second factor is due, so new sign-ins cannot reset it (`Users.completeSecondStep`, `Refusal.SECOND_FACTOR_INVALID`). Tests: `TwoFactorIT.wrongCodesLockTheAccountEvenAcrossNewSignIns`, `wrongCodesWithTheRightPasswordAtStepUpLockToo`; two existing tests updated for the earlier lock.
  - The second step re-checks the account: a user locked or closed since the password step gets `401 ACCOUNT_LOCKED` / `INVALID_CREDENTIALS` and no session (`theSecondStepIsRefusedWhenTheAccountWasLockedMeanwhile`, `...ClosedMeanwhile`).
  - Email identifiers: `user_contact.value` is `citext`, but the lookup compared it with a `text` parameter, which matches by case; the parameter is now cast to `citext`, so sign-in and password reset find an email typed in another case (`UsersIT.aVerifiedEmailSignsInAndRecoversInAnyCase`; `anEmailVerifiedInAnotherCaseIsHeldElsewhere` already passed).
  - SDS 06 §2.1 lockout row and code shape updated. `./mvnw verify`: 114 ITs, all unit tests pass.
  - Still open from the review: TOTP enrolment needs no re-authentication and a password reset leaves TOTP in place (decision pending), the `PASSWORD_AND_OTP` / `SMS_OTP` status codes, decoy timing, and the contract diff against the PR target.
- 2026-12-14: Review finding "a stolen access token can plant TOTP", fixed as the developer decided (red first: four assertions failed before the change):
  - `POST /me/2fa/totp` now takes `{password}` (contract: `TotpEnrolmentRequest`, 400/401/429; additive against `main`, where the operation does not exist yet). A wrong password counts towards the sign-in lockout; the endpoint shares the per-IP limit of sign-in (`SignInService.startTotpEnrolment`, `Users.reauthenticate(..., secondStepFollows)`). Test: `TwoFactorIT.enrolmentNeedsThePasswordSoATokenAloneCannotPlantASecondFactor`, rate-limit assertion added to `stepUpAndSecondFactorAreRateLimitedPerAddress`.
  - A password reset removes TOTP and its recovery codes (`TwoFactor.removeForPasswordReset`, audit `TWO_FACTOR_DISABLED`); the `PASSWORD_CHANGED` SMS carries `twoFactorRemoved`. Test: `TwoFactorIT.aPasswordResetRemovesTotpAndTellsTheUser`; `PasswordRecoveryIT` checks `twoFactorRemoved=false`.
  - SDS 04 §catalogue, SDS 06 §2.1 (second factor, account recovery, code shape) and §9 limits updated. `./mvnw verify`: 116 ITs pass; Spectral 0 errors.
