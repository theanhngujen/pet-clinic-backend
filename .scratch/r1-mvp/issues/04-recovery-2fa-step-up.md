# PHS-04 Recovery, 2FA, step-up, OAuth

Status: ready-for-agent
Delivery: open
Priority: P1 (OAuth P3)
Blocked by: 03
Open decisions: –

## Scope

`POST /auth/login/2fa`, `/auth/step-up`, password recovery, Google OIDC sign-in.

## Requirements

FR-AUTH-004 (S), FR-AUTH-005, FR-AUTH-006. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-041, TC-API-046, TC-API-047, TC-SEC-053..055, TC-SEC-058, TC-SEC-072

## Acceptance criteria

- Step-up required for sensitive actions
- Recovery does not reveal whether an account exists
- TOTP secrets encrypted at rest
- Shared definition of done: slice paths added to `docs/design/api/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
