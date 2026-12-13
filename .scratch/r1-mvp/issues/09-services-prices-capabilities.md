# PHS-09 Services, prices, capabilities

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 07, 08
Open decisions: –

## Scope

Service catalogue, branch offerings, price versions, estimate, staff capabilities, `QualifiedStaffQuery`, qualification expiry (J22).

## Requirements

FR-SVC-001..004, FR-SVC-008, FR-SVC-005 (S), FR-SVC-009 (S), FR-RES-002, FR-STF-006. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-041, TC-BR-042, TC-BR-057, TC-NJ-020, E2E-R1-03

## Approved scope (Q53, Q54)

Version prices and evaluate both total and per-service increases. Verify TC-BR-132. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Effective-dated price versions; the estimate becomes the snapshot
- Expired qualification blocks clinical services
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
