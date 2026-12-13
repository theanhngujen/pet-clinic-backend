# PHS-10 Customers and pets

Status: ready-for-agent
Delivery: open
Priority: P2
Blocked by: 05
Open decisions: –

## Scope

`/me/pets`, staff walk-in customer/pet, measurements, alerts, death.

## Requirements

FR-PET-001..005, FR-PET-009. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-012, TC-API-053, TC-API-058, TC-BR-050, TC-BR-056, TC-DB-050, TC-DB-060, TC-SEC-003, TC-SEC-083, TC-SEC-084, TC-API-015, TC-API-016, TC-API-019, TC-SEC-006

## Approved scope (Q14, Q15, Q16, Q18)

Support unclaimed pets and ambiguous phone matches. Keep the liable Customer distinct from any caregiver who books. Verify TC-BR-136. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Owner and walk-in paths
- A deceased pet cannot be booked
- `If-Match` 412/428 on stale or missing ETag
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Received TC-API-015, TC-API-016, TC-API-019, TC-SEC-006 from PHS-02. Need list, create and GET /pets/{id} endpoints. The 404 part of TC-API-050 is also checked here; its 400 part runs in PHS-02.
