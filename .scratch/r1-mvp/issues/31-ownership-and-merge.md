# PHS-31 Ownership, caregivers, merge

Status: needs-info
Delivery: open
Priority: P3
Blocked by: 10
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner); G-07 (RTM links)

## Scope

Microchip, caregivers (J16), ownership transfer, owner history, merge.

## Requirements

FR-PET-006..008, FR-PET-010, FR-PET-012. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-051..055, TC-BR-129, TC-DB-026, TC-NJ-019, TC-SEC-040, TC-SEC-041, E2E-SC-28, E2E-SC-37

## Acceptance criteria

- Caregiver access ends on ownership transfer
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
