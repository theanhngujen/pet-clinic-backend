# PHS-08 Resources and capacity

Status: needs-info
Delivery: open
Priority: P2
Blocked by: 06
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Resources, status periods, `CapacityService` (hold, reserve, release).

## Requirements

FR-RES-001, FR-RES-003, FR-RES-004, FR-RES-005 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-031, TC-CON-002, TC-ST-071

## Acceptance criteria

- 50 parallel reservations of one slot → exactly 1 success
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
