# PHS-22 Quotations and deposits

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 15, 18, 21
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Quotations, deposit requirements and outcomes.

## Requirements

FR-PAY-001, FR-PAY-002, FR-PAY-008. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-017, TC-BR-018, TC-BR-108, TC-BR-110, TC-BR-111, TC-BR-119, TC-CON-022, TC-ST-001, TC-ST-080, TC-ST-081, E2E-R1-02

## Acceptance criteria

- Deposit outcome applied synchronously in the cancel or no-show transaction
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
