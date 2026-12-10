# PHS-02 Register and verify account

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 01
Open decisions: –

## Scope

`POST /auth/register`, `POST /auth/verifications/{challengeId}/confirm`. Introduces RFC 9457 problem responses, `Idempotency-Key` handling, messaging adapters (email/SMS stub), audit writer and sealing (J10), technical purge (J13), contract validation of responses.

## Requirements

FR-AUTH-001, FR-AUTH-002. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-003, TC-API-010, TC-API-011, TC-API-014..022, TC-API-050, TC-API-059, TC-BR-128, TC-CON-040..046, TC-DB-027, TC-DB-040..043, TC-NJ-022, TC-NFR-024, TC-SEC-006, TC-SEC-052, TC-SEC-074

## Acceptance criteria

- Register → one-time code sent through a messaging stub → verify
- RFC 9457 errors with stable codes
- `Idempotency-Key` replay, 422 on reuse with another body, 409 while in progress
- Audit events written in the same transaction and sealed
- Shared definition of done: slice paths added to `docs/design/api/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
