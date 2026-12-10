# PHS-07 Staff, rosters, scoped roles, offboarding

Status: needs-info
Delivery: open
Priority: P2 (AUTH P1)
Blocked by: 06
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Invitations, qualifications, branch assignment, shifts, leave, role grants and revocation, offboarding.

## Requirements

FR-STF-001..005, FR-STF-008, FR-AUTH-009, FR-AUTH-011. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-SEC-021, TC-SEC-029, TC-SEC-081

## Acceptance criteria

- Branch-scoped grants
- Revocation ≤ 60 s across instances, immediate on the same instance
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
