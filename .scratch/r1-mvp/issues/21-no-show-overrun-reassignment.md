# PHS-21 No-show, overrun, reassignment

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 07, 13, 14
Open decisions: –

## Scope

No-show candidates (J18), overrun detection (J19), reassignment after leave.

## Requirements

FR-APT-014, FR-APT-015 (S), FR-STF-007. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-019, TC-BR-020, TC-BR-029, TC-BR-030, E2E-SC-22, E2E-SC-34, TC-API-049

## Approved scope (Q51, Q52)

Require staff confirmation after the grace period. Evaluate the rolling 90-day organization history and record reasoned exemptions. TC-BR-131. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Affected items flagged; schedules never moved automatically
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-11: From PHS-03: TC-API-049. It needs `/me/notifications` (PHS-13), `/me/pets` (PHS-10) and `/staff-schedule` (PHS-14), which all exist by this ticket.
