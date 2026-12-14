# PHS-07 Staff, rosters, scoped roles, offboarding

Status: ready-for-agent
Delivery: open
Priority: P2 (AUTH P1)
Blocked by: 06
Open decisions: –

## Scope

Invitations, qualifications, branch assignment, shifts, leave, role grants and revocation, offboarding.

## Requirements

FR-STF-001..005, FR-STF-008, FR-AUTH-009, FR-AUTH-011. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-SEC-021, TC-SEC-029, TC-SEC-081, TC-SEC-050 (staff part), TC-API-046, TC-SEC-053 (organization-flagged role), TC-SEC-054 (role grant)

## Approved scope (Q17, Q33, Q44, Q45, Q49)

Add employment periods and normalized branch grants. Prevent overlapping confirmed veterinarian shifts across employers. Verify TC-BR-139, TC-DB-063, TC-CON-053 and next-request revocation across instances. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Branch-scoped grants
- Revocation takes effect on the next request on every instance
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-11: From PHS-03: TC-SEC-050 staff password lengths. Also from PHS-03: `authz_epoch` and the 30 s session cache (SDS 06 §2.2); R1 reads the session from the database on every request until roles can change.
- 2026-12-14: From PHS-04: TC-API-046 and the role-grant part of TC-SEC-054 (role grants answer `403 STEP_UP_REQUIRED` unless `VerifiedSession.steppedUp(now)`; `ForbiddenException("STEP_UP_REQUIRED", "BR-SEC-010")`), and the organization-flagged-role part of TC-SEC-053 (needs the privileged-role setting).
