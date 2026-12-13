# PHS-28 Clinical history and timeline

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 18, 19, 20
Open decisions: –

## Scope

`records` module: clinical history, owner timeline, episodes, referral, death.

## Requirements

FR-MED-012, FR-MED-013, FR-MED-006 (S), FR-MED-008 (S), FR-PET-013. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-070, TC-SEC-025, TC-ST-044

## Approved scope (Q23, Q24, Q47)

Return the permitted timeline for multiple encounters and episodes. Organization-wide vet read is configurable, manager full read is audited. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Owner timeline shows only owner-visible fields
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
