# PHS-10 Customers and pets

Status: needs-info
Delivery: open
Priority: P2
Blocked by: 05
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

`/me/pets`, staff walk-in customer/pet, measurements, alerts, death.

## Requirements

FR-PET-001..005, FR-PET-009. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-012, TC-API-053, TC-API-058, TC-BR-050, TC-BR-056, TC-DB-050, TC-DB-060, TC-SEC-003, TC-SEC-083, TC-SEC-084

## Acceptance criteria

- Owner and walk-in paths
- A deceased pet cannot be booked
- `If-Match` 412/428 on stale or missing ETag
- Shared definition of done: slice paths added to `docs/design/api/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
