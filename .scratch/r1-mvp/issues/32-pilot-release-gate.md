# PHS-32 Pilot release gate

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 01, 02, 03, 04, 05, 06, 07, 08, 09, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 33
Open decisions: OD-01, OD-05, pen test

## Scope

Release gate: performance, backup/restore, DR, observability, security testing, final E2E regression (not a vertical slice).

## Requirements

NFR-PERF, NFR-BKP, NFR-DR, NFR-OBS, NFR-AVL, NFR-SEC-03/04/11. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-DB-002, TC-NFR-001, TC-NFR-002, TC-NFR-004, TC-NFR-005, TC-NFR-008, TC-NFR-020..022, TC-NFR-040..043, TC-NFR-046..048, TC-NJ-009, TC-NJ-010, TC-NJ-035, TC-NJ-036, TC-SEC-073, TC-SEC-077..080, TC-SEC-090, TC-ST-200..202, E2E-R1-01, TC-API-003, TC-NFR-024

## Approved scope (Q31, Q40, Q66, Q70)

Demonstrate pilot load and restore targets. Record commercial evidence separately. Require acceptance and delivery evidence before closing the gate. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Evidence for AC-REL-01..10
- 0 open S1/S2 defects
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-API-003, TC-NFR-024 from PHS-02. Cumulative release gates. PHS-02 delivers the contract response validator that every API test uses.
