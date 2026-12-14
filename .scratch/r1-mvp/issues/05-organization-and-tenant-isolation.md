# PHS-05 Organization onboarding and tenant isolation

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 03
Open decisions: –

## Scope

Organization registration and verification, role templates, `/auth/context`, `/me/contexts`; RLS with `SET LOCAL` on three connection pools (sprint-0 spike 2).

## Requirements

FR-ORG-001, FR-ORG-002, FR-AUTH-008, FR-AUTH-010, FR-AUTH-012. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-SEC-001, TC-SEC-002, TC-SEC-004, TC-SEC-005, TC-SEC-007, TC-SEC-008, TC-SEC-020, TC-SEC-082, TC-DB-010..015, TC-DB-030, TC-API-045, TC-NFR-026, E2E-SC-31, TC-SEC-057 (staff part), TC-SEC-053 (owner and platform contexts)

## Approved scope (Q14, Q43, Q44, Q48, Q49)

Limit context discovery to the caller's memberships. Invalidate the old context token on switch; use JdbcClient with transaction-local org scope. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Owner Employee and ORG_OWNER grant created in one transaction
- Cross-tenant access returns 404 or 0 rows
- Context switch reissues the token
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-11: From PHS-03: TC-SEC-057 staff part (staff idle 30 min, absolute 12 h). The `phsms.security.session.staff-*` defaults already exist in `SessionLifetimes`; the first staff context is issued here.
- 2026-12-14: From PHS-04: TC-SEC-053 for `oo1` (Organization Owner) and `pa1` (platform context). `POST /auth/context` refuses a privileged context with `403 TWO_FACTOR_ENROLMENT_REQUIRED` until `TwoFactor.isEnrolled` holds and the session's `amr` contains `otp` (sign-in through `/auth/login/2fa`); OWNER context stays available (FR-AUTH-006 AC1, Q46).
