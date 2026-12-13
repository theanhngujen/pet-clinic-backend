# PHS-12 Confirm, reschedule, cancel

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 11
Open decisions: –

## Scope

Confirm/reject, reschedule, cancel with policy snapshot; manual-confirm deadline (J06).

## Requirements

FR-APT-005..007. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-014..016, TC-BR-025, TC-BR-026, TC-BR-044, TC-CON-016, TC-CON-024, TC-ST-002..008, TC-ST-010..012, E2E-SC-30

## Approved scope (Q51)

Verify late owner cancellation refunds 50% under the default, clinic changes are free, and original policy terms survive policy revisions. TC-BR-130. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Reschedule is atomic
- 412/428 on stale or missing `If-Match`
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
