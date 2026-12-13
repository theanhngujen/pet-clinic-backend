# PHS-17 Stock issue, FEFO, reservations

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 14, 16
Open decisions: –

## Scope

`StockIssuer`, FEFO suggestion, reservations, reversal.

## Requirements

FR-INV-005, FR-INV-010, FR-INV-015, FR-INV-006 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-090..093, TC-BR-095, TC-BR-099, TC-CON-010, TC-DB-021, TC-DB-022, E2E-SC-03

## Approved scope (Q11, Q26, Q32, Q35)

Issue FEFO across eligible lots with one idempotent stock movement per dispense line. Roll back the full posting on a failed charge or insufficient stock. TC-CON-054. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Issue inside the caller transaction
- `STOCK_INSUFFICIENT` when stock runs out; never negative under concurrency
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
