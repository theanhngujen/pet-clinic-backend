# PHS-15 Invoice and offline payment

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 14
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Invoice from charge lines, discounts, issue, offline payments, receipts. First end-to-end MVP flow.

## Requirements

FR-PAY-003, FR-PAY-005, FR-PAY-009, FR-PAY-014, FR-PAY-004 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-013, TC-API-051, TC-BR-100..104, TC-BR-115, TC-BR-116, TC-BR-127, TC-CON-012, TC-CON-013, TC-DB-024, TC-DB-029, TC-NJ-033, TC-SEC-027, TC-ST-024, TC-ST-090, TC-ST-091, TC-ST-093, E2E-SC-32, TC-API-017

## Acceptance criteria

- Split payments allocated
- Gap-free receipt numbers
- Staff cannot discount their own invoice
- Note: TC-CON-013 needs an R1 variant (vouchers are R4)
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-API-017 from PHS-02. Needs money fields; instants are already UTC with Z.
