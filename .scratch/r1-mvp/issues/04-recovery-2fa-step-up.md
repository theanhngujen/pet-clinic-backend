# PHS-04 Recovery, 2FA, step-up, OAuth

Status: ready-for-agent
Delivery: open
Priority: P1 (OAuth P3)
Blocked by: 03
Open decisions: OD-08

## Scope

`POST /auth/login/2fa`, `/auth/step-up`, password recovery, Google OIDC sign-in.

## Requirements

FR-AUTH-004 (S), FR-AUTH-005, FR-AUTH-006. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-041, TC-API-046, TC-API-047, TC-SEC-053..055, TC-SEC-058, TC-SEC-072

## Approved scope (Q41, Q42, Q46)

Privileged enrollment gates privileged context access. Personal owner actions remain available. Platform Admin timeout is 15 min idle / 8 h absolute. Verify strict refresh replay and multi-device revocation. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Step-up required for sensitive actions
- Recovery does not reveal whether an account exists
- TOTP secrets encrypted at rest
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: From PHS-02: the breached-password check (SDS 06 §2.1, NFR-SEC-01) waits for OD-08 and applies to registration, reset and change; add it here once the list source is decided.
- 2026-12-11: From PHS-03: owner session list and revoke (`/me/sessions`). `iam.auth_session` already records user agent, IP hash and revocation reason.
- 2026-12-11: Session code is now one module (`identity.internal.session`, see PHS-03 comments). 2FA, Google sign-in and step-up add their "how the user authenticated" input to `Sessions.start` here (it is fixed to OWNER and `amr=[pwd]` today); `/me/sessions` adds list and revoke operations to the same module.
- 2026-12-11: User code is now one module (`identity.internal.user`, see PHS-02/03 comments). Password reset and change, clearing the failure count on reset (SDS 06 §2.1 lockout row) and the breached-password check (OD-08) are added to `Users` here; recovery calls `Users`, not its own SQL on `user_account`, `credential` or `user_contact`.
