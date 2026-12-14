# PHS-29 Platform admin, audit, break-glass, DSR

Status: needs-info
Delivery: open
Priority: P2
Blocked by: 05, 15, 18
Open decisions: DSR deadline (legal)

## Scope

Tenant lifecycle, reference data, settings, audit query, break-glass (J15), DSR (J17).

## Requirements

FR-ADM-001..004, FR-ADM-008, FR-ADM-005 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-045, TC-BR-046, TC-BR-125, TC-DB-031, TC-DB-061, TC-NFR-007, TC-NJ-018, TC-SEC-030, TC-SEC-031, TC-SEC-091, TC-SEC-093, E2E-SC-35, TC-DB-042, TC-SEC-054 (break-glass approval)

## Approved scope (Q21, Q50, Q60)

Enforce scoped support grants and controlled closure, including owner access after closure. Verify TC-BR-137. Regulatory retention and DSR deadlines still require review. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Break-glass access time-boxed and audited
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-DB-042 from PHS-02. Needs the audit query API.

- 2026-12-10: From PHS-02: `phsms_app` can only insert into `audit.audit_event`; the scoped read path is this ticket's. `audit.seal_pending()` finds unsealed rows with an anti-join over all rows; add a bounded scan (e.g. a sealed watermark) before audit volume grows (TR-10).
- 2026-12-14: From PHS-04: the break-glass-approval part of TC-SEC-054 (approval requires a recent step-up; `VerifiedSession.steppedUp(now)`).
