# PHS-19 Vaccination core

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 17, 18
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Vaccine products, protocols, plans, screening, administration.

## Requirements

FR-VAC-001..005. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-072..076, TC-CON-020, TC-DB-020, TC-ST-040..043, E2E-SC-01, E2E-SC-02

## Acceptance criteria

- Screening outcomes ELIGIBLE, POSTPONE, DECLINE_BY_OWNER, NOT_INDICATED
- Record, stock, charge and audit in one transaction
- E2E-SC-01 runs without the R2 grooming item
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
