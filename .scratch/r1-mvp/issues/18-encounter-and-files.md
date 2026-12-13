# PHS-18 Medical encounter and files

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 10, 14, 15
Open decisions: OQ-06 (diagnosis coding)

## Scope

`/encounters/*`, triage, SOAP, diagnoses, procedures, follow-up, addenda; `/files` with malware scan; overdue drafts (J23).

## Requirements

FR-MED-001..005, FR-MED-007, FR-MED-009..011. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-060..068, TC-BR-071, TC-BR-120, TC-CON-015, TC-DB-028, TC-SEC-022..024, TC-SEC-070, TC-SEC-071, TC-SEC-086, TC-ST-032, TC-ST-050..052

## Approved scope (Q23, Q24, Q47)

Separate encounters for independent consultations. Model same-pet, same-tenant episode links. Enforce organization-configurable clinical reading. TC-DB-062. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Finalized record locks; changes only by addendum
- Procedures create charge lines atomically
- Files scanned before use
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
