# PHS-13 Notification pipeline

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 12
Open decisions: –

## Scope

Event outbox, dispatcher (J11), outbox resubmission (J12), templates, preferences, delivery retry, `/me/notifications`.

## Requirements

FR-NOT-001, FR-NOT-003..006. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-126, TC-CON-021, TC-NJ-001..005, TC-NJ-008, TC-NJ-030, TC-NJ-031, TC-SEC-075, TC-SEC-061 (org SMS budget)

## Approved scope (Q37, Q39)

Persist publication and state atomically. Verify crash recovery, exponential backoff, operator replay after ten failures and seven-day completed-publication retention. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Consent respected
- Retries end in a final failure state
- No clinical detail in messages
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-11: From PHS-03: TC-SEC-061, the per-organization SMS budget. Lock notices (`ACCOUNT_LOCKED`) are currently capped only at one per lock streak.
