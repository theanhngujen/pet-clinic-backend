# PHS-03 Sign-in, refresh, logout

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 02
Open decisions: OD-03 (frontend/API domains, cookie and CORS)

## Scope

`POST /auth/login`, `/auth/refresh`, `/auth/logout`; ES256 access token, refresh cookie, CSRF header and Origin check, CORS, lockout.

## Requirements

FR-AUTH-003, FR-AUTH-007 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-030..033, TC-API-040, TC-API-042..044, TC-API-048, TC-API-049, TC-SEC-050, TC-SEC-051, TC-SEC-056, TC-SEC-057, TC-SEC-059..061, TC-SEC-087, TC-SEC-074

## Acceptance criteria

- ES256 access token valid 5 min
- Refresh-cookie rotation requires `X-PHSMS-CSRF: 1` and an allowed `Origin`
- Lockout after 5 failures with 1→60 min back-off
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-SEC-074 from PHS-02. PHS-02 has no long-lived secret tokens; the first are refresh tokens.
