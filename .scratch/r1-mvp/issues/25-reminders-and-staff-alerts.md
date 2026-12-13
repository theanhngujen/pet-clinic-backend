# PHS-25 Reminders and staff alerts

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 13
Open decisions: –

## Scope

Reminder dispatch (J04), staff alerts, job lag monitoring.

## Requirements

FR-NOT-002, FR-NOT-007. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-NJ-006, TC-NJ-023, TC-NJ-032

## Approved scope (Q19, Q39, Q57)

Re-evaluate reminder recipients after ownership transfer and schedule approved credit-term reminders from due dates. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- All jobs idempotent and single-run via ShedLock
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
