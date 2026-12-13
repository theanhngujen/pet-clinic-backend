# PHS-31 Ownership, caregivers, merge

Status: ready-for-agent
Delivery: open
Priority: P3
Blocked by: 10
Open decisions: –

## Scope

Microchip, caregivers (J16), ownership transfer, owner history, merge.

## Requirements

FR-PET-006..008, FR-PET-010, FR-PET-012. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-051..055, TC-BR-129, TC-DB-026, TC-NJ-019, TC-SEC-040, TC-SEC-041, E2E-SC-28, E2E-SC-37

## Approved scope (Q16, Q18, Q19)

Resolve deposited bookings before transfer. Preserve the active pet, separate owner/caregiver rights and keep former debt with the original Customer. E2E-R1-05. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Caregiver access ends on ownership transfer
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
