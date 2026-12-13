# PHS-11 Availability, hold, book

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 09, 10
Open decisions: –

## Scope

`/public/branches`, `/availability-queries`, `/appointments`; ShedLock and hold expiry (J01).

## Requirements

FR-APT-001 (S), FR-APT-002..004. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-001..013, TC-BR-021..024, TC-BR-040, TC-BR-123, TC-CON-001, TC-CON-003..006, TC-DB-004, TC-DB-025, TC-API-054, TC-API-055, TC-API-057, TC-NJ-011..013, TC-ST-070, E2E-SC-21, TC-CON-040..046, TC-SEC-060 (`/public/branches` part)

## Approved scope (Q32, Q33, Q34, Q35)

Use narrowly scoped cross-tenant busy intervals, at most three active holds per user and replay-safe booking. Exercise TC-CON-053 for pets. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Multi-service slot search
- Concurrent booking → 1 success, the rest 409
- Holds expire via J01
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-CON-040..046 from PHS-02. Register and confirm are not idempotent commands (SDS 07 §4.1); createAppointment is the first operation that requires Idempotency-Key. The PHS-02 idempotency acceptance criterion moves here with them.
- 2026-12-11: From PHS-03: TC-SEC-060, the `/public/branches` rate-limit part.
