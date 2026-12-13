# PHS-02 Register and verify account

Status: ready-for-agent
Delivery: done
Priority: P1
Blocked by: 01
Open decisions: –

## Scope

`POST /auth/register`, `POST /auth/verifications/{challengeId}/confirm`. Introduces RFC 9457 problem responses, `Idempotency-Key` handling, messaging adapters (email/SMS stub), audit writer and sealing (J10), technical purge (J13), contract validation of responses.

## Requirements

FR-AUTH-001, FR-AUTH-002. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-010, TC-API-011, TC-API-014, TC-API-018, TC-API-021, TC-API-022, TC-API-050, TC-API-059, TC-BR-128, TC-DB-027, TC-DB-040, TC-DB-041, TC-DB-043, TC-NJ-022, TC-SEC-052

## Acceptance criteria

- Register → one-time code sent through a messaging stub → verify
- RFC 9457 errors with stable codes
- ~~`Idempotency-Key` replay, 422 on reuse with another body, 409 while in progress~~ (moved to PHS-11)
- Audit events written in the same transaction and sealed
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Done. `./mvnw verify` green (35 tests); Spectral 0 errors; gitleaks clean. Delivered: `POST /auth/register` and `/auth/verifications/{challengeId}/confirm` implementing the generated contract interfaces (contract moved to `src/main/resources/openapi/openapi.yaml`; additive: confirm `409`, `info.license.identifier`); RFC 9457 problems with localized vi/en text, request ID (`requestId` and `instance`), 1 MB body limit; Argon2id; OTP with send limits, 15 min lockout cooldown after 5 attempts (PROPOSED value), in-memory SMS channel (OD-07; `PHSMS_MESSAGING_CHANNEL` is now required); `iam`, `audit`, `infra` migrations; `AuditWriter`, J10 sealing (`audit.seal_pending`, `audit.verify_chain`), J13 (`infra.run_technical_purge`) on a `phsms_jobs` pool with ShedLock.
- 2026-12-10: Re-homed tests: TC-SEC-074 → PHS-03; TC-API-015, TC-API-016, TC-API-019, TC-SEC-006 and the 404 part of TC-API-050 → PHS-10; TC-CON-040..046 → PHS-11 together with the `Idempotency-Key` acceptance criterion (register and confirm are not idempotent commands, SDS 07 §4.1); TC-API-020 → PHS-14; TC-API-017 → PHS-15; TC-DB-042 → PHS-29; TC-API-003 and TC-NFR-024 → PHS-32 (the response validator every API test uses ships here).
- 2026-12-10: Spec changes: SDS 03 `user_account.status` adds `PENDING_VERIFICATION`; SDS 05 §7.2 adds `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `PAYLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE`; SDS 02 graph adds `infra`. Re-registering a pending phone reuses that pending account and invalidates its earlier codes.
- 2026-12-10: Left open: breached-password check waits for OD-08 (moved to PHS-04); J10 daily chain-head export waits for object storage; `audit.seal_pending` scans all rows each run (fine at pilot volume, see PHS-29); pending accounts that never verify are not purged yet; SDS 03 §1 common columns `created_by`/`updated_by` are absent from the SDS 03 §5.1 `iam` tables (doc inconsistency, not changed).
- 2026-12-11: Follow-up refactor (architecture review): user, credential and contact writes moved into the User module (`identity.internal.user`, SDS 06 §2.1). `Users.register` owns the duplicate-phone rule and the pending-phone takeover; `Users.verifyContact` owns BR-DAT-012 and turns a unique-index race into `DUPLICATE` (the controller's catch of the database exception is gone). `RegistrationService` keeps the OTP lock and code, the consent record and audit. Behaviour is unchanged: the L4 tests pass untouched. New L2 tests in `UsersIT` cover the takeover (earlier unverified email dropped, password replaced), a contact held by a closed user, and two concurrent verifications of one email.
- 2026-12-12: Baseline review against Q01–Q70. Changes, behaviour unchanged (all L4 tests pass untouched):
  - Q09: the `UserAccount` aggregate owns status, profile, password hash, contacts and lockout transitions; `UserAccounts` (JdbcClient) persists it; `Users` loads, invokes and saves. New L1 tests in `UserAccountTest`, written together with the aggregate (not red first).
  - Q64: `ApiException` became the sealed `DomainException` without an HTTP status; `ProblemAdvice` maps each type to its status.
  - Q07/Q12: `AuditWriter` no longer imports `shared.web`; the request-ID log key lives in `shared.RequestIds`.
  - Q12/Q21: identity purges its own OTP challenges and refresh tokens (`iam.purge_expired`, `IdentityPurgeJob`, lock `J13_identity_purge`); `infra.run_technical_purge` keeps only audit partitions (new migrations, old ones untouched). TC-NJ-022 tests call `iam.purge_expired` and check that the infrastructure purge leaves IAM rows alone.
  - Q08: `RegistrationService` → `identity.internal.registration`, OTP → `identity.internal.otp`, web and security classes → `identity.internal.web`.
