# PHS-16 Items, warehouses, receiving

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 06
Open decisions: –

## Scope

Item catalogue, units, warehouses, suppliers, goods receipt.

## Requirements

FR-INV-001, FR-INV-002, FR-INV-004, FR-INV-003 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-052, TC-BR-094, TC-DB-052

## Approved scope (Q25, Q59)

Share inventory items and batches across product categories with typed extensions. Warehouse balance determines local depletion. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Ledger and balance consistent
- Decimal-precision quantities
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
