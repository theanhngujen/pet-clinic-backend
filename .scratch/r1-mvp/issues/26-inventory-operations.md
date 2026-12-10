# PHS-26 Inventory operations and batch recall

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 17
Open decisions: SRS-G3 (R1 FRs not baselined by the Product Owner)

## Scope

Counts, wastage, alerts (J08), quarantine/recall, trace, transfers.

## Requirements

FR-INV-008, FR-INV-009, FR-INV-011..013, FR-INV-007 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-BR-096, TC-BR-097, TC-NJ-016

## Acceptance criteria

- Recalled batch blocked from issue
- Batch usage traceable
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
