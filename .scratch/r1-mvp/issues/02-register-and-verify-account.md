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
