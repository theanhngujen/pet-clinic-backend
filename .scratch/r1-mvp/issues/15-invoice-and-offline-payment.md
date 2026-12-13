# PHS-15 Invoice and offline payment

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 14
Open decisions: –

## Scope

Invoice from charge lines, discounts, issue, offline payments, receipts. First end-to-end MVP flow.

## Requirements

FR-PAY-003, FR-PAY-005, FR-PAY-009, FR-PAY-014, FR-PAY-004 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-013, TC-API-051, TC-BR-100..104, TC-BR-115, TC-BR-116, TC-BR-127, TC-CON-012, TC-CON-013, TC-DB-024, TC-DB-029, TC-NJ-033, TC-SEC-027, TC-ST-024, TC-ST-090, TC-ST-091, TC-ST-093, E2E-SC-32, TC-API-017

## Approved scope (Q18, Q27, Q28, Q29, Q30)

Track payer separately from liable Customer. Support subsequent invoices and allocations restricted to matching tenant, branch and Customer. Verify TC-CON-055. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Split payments allocated
- Gap-free receipt numbers
- Staff cannot discount their own invoice
- Note: TC-CON-013 needs an R1 variant (vouchers are R4)
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-API-017 from PHS-02. Needs money fields; instants are already UTC with Z.
