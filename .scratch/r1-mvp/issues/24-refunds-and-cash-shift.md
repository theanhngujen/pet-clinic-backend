# PHS-24 Refunds, adjustments, cash shift

Status: ready-for-agent
Delivery: open
Priority: P1
Blocked by: 15
Open decisions: –

## Scope

Refunds, invoice adjustment/void, cash shift close, customer balances; integrity check (J09).

## Requirements

FR-PAY-010, FR-PAY-011, FR-PAY-012 (S), FR-PAY-016 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-105..107, TC-BR-113, TC-BR-114, TC-BR-117, TC-BR-118, TC-CON-014, TC-NJ-017, TC-SEC-028, TC-ST-092, TC-ST-102, TC-ST-110..112, E2E-SC-26

## Approved scope (Q28, Q30, Q56, Q57)

Version approval thresholds, separate requester and approver where needed, and rebuild balances from receivables and credits. Verify TC-BR-135. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Refund routing: branch threshold → Branch Manager → Org Owner
- Gateway refunds wait for PHS-23
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
