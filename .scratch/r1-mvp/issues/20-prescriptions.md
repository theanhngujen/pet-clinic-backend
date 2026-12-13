# PHS-20 Prescriptions and dispensing

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 17, 18
Open decisions: OQ-09 (drug rules)

## Scope

Prescriptions, allergy warning, dispense, administration; document expiry (J07).

## Requirements

FR-RX-001, FR-RX-003, FR-RX-004, FR-RX-006, FR-RX-002 (S), FR-RX-005 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-069, TC-BR-083..087, TC-CON-011, TC-ST-060..063, E2E-SC-27

## Approved scope (Q26, Q27)

Group batch lines under a dispense header. Later pickup at the original branch can bill a new invoice under the completed order. TC-CON-054, E2E-R1-04. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Partial dispense → `PARTIALLY_DISPENSED`
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
