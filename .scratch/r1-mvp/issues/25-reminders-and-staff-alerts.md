# PHS-25 Reminders and staff alerts

Status: needs-info
Delivery: open
Priority: P2
Blocked by: 13
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Reminder dispatch (J04), staff alerts, job lag monitoring.

## Requirements

FR-NOT-002, FR-NOT-007. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-NJ-006, TC-NJ-023, TC-NJ-032

## Acceptance criteria

- All jobs idempotent and single-run via ShedLock
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
