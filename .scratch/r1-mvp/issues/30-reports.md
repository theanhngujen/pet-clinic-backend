# PHS-30 Reports and export

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 15, 17, 19, 20, 21, 26
Open decisions: –

## Scope

Reporting views, export worker (J14).

## Requirements

FR-RPT-001, FR-RPT-002, FR-RPT-005, FR-RPT-003 (S), FR-RPT-006..008 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-NFR-003, TC-NFR-025, TC-SEC-085

## Approved scope (Q12, Q38, Q47)

Use published read models for tenant-scoped reports and apply role/clinical visibility to exports. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Read-only reporting role
- CSV export protected against formula injection
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
