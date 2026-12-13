# PHS-22 Quotations and deposits

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 15, 18, 21
Open decisions: –

## Scope

Quotations, deposit requirements and outcomes.

## Requirements

FR-PAY-001, FR-PAY-002, FR-PAY-008. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-017, TC-BR-018, TC-BR-108, TC-BR-110, TC-BR-111, TC-BR-119, TC-CON-022, TC-ST-001, TC-ST-080, TC-ST-081, E2E-R1-02

## Approved scope (Q29, Q53, Q54)

Retain accepted quote and approval evidence. Apply the deposit to completed work and allow refund or carry-over of the surplus. TC-BR-133. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Deposit outcome applied synchronously in the cancel or no-show transaction
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
