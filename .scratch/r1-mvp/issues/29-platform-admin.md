# PHS-29 Platform admin, audit, break-glass, DSR

Status: needs-info
Delivery: open
Priority: P2
Blocked by: 05, 15, 18
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner); DSR deadline (legal)

## Scope

Tenant lifecycle, reference data, settings, audit query, break-glass (J15), DSR (J17).

## Requirements

FR-ADM-001..004, FR-ADM-008, FR-ADM-005 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-045, TC-BR-046, TC-BR-125, TC-DB-031, TC-DB-061, TC-NFR-007, TC-NJ-018, TC-SEC-030, TC-SEC-031, TC-SEC-091, TC-SEC-093, E2E-SC-35

## Acceptance criteria

- Break-glass access time-boxed and audited
- Shared definition of done: slice paths added to `docs/design/api/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
