# PHS-06 Branches, hours, policies

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 05
Open decisions: –

## Scope

Branches, opening hours, closures, booking/cancellation/deposit policies (versioned).

## Requirements

FR-ORG-003..006, FR-ORG-009, FR-ORG-007 (S), FR-ORG-010 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

ATs only

## Approved scope (Q34, Q51, Q60)

Version branch overrides and organizational defaults. Apply the booked policy snapshot when a cancellation or reschedule is processed. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Policies versioned for booking-time snapshots
- Closures respected by availability
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
