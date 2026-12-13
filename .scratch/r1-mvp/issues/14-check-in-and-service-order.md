# PHS-14 Walk-in, check-in, service order

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 12
Open decisions: –

## Scope

Walk-in, check-in, service order, queue, assignment, item progress, staff day schedule; `ChargeLines` port created at check-in.

## Requirements

FR-APT-008..013, FR-APT-016, FR-APT-018. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-027, TC-BR-028, TC-BR-043, TC-BR-112, TC-BR-121, TC-CON-023, TC-ST-009, TC-ST-013, TC-ST-020..023, TC-ST-030, TC-ST-031, TC-ST-033, E2E-SC-33, TC-API-020

## Approved scope (Q22, Q23, Q55)

Retain planned items and add unplanned ones with approval. For an interrupted service record the cause, progress and approved fee independently of stock usage. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Check-in moves reservations to the service order
- Price snapshot at service time (BR-FIN-012)
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-API-020 from PHS-02. Needs the queue resource with ETag.
