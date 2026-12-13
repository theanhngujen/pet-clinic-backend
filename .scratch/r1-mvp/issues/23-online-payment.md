# PHS-23 Online payment and webhooks

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 22
Open decisions: OD-02/OQ-15 (provider)

## Scope

`/payment-intents`, `/webhooks/payments/{provider}/{webhookKey}`; payment polling (J02), intent expiry (J03).

## Requirements

FR-PAY-007, FR-PAY-006 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-109, TC-CON-030..034, TC-CON-050..052, TC-DB-023, TC-NJ-034, TC-SEC-076, TC-SEC-088, TC-ST-100, TC-ST-101, E2E-SC-24, E2E-SC-25, TC-SEC-060 (webhook part), TC-API-032 (webhook part)

## Approved scope (Q35, Q36)

One gateway in R1. Honor the 24-hour alternative/refund window and reconcile a capture against an expired payment. Provider selection remains open. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Duplicate callbacks processed once
- Approved late-payment behavior (Q36)
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-11: From PHS-03: TC-SEC-060 webhook rate-limit part, and the TC-API-032 webhook rejection beyond preflight. CORS already refuses every browser origin on `/api/v1/webhooks/**`.
