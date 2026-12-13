# PHS-27 Vaccination follow-up and recall

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 19, 25, 26
Open decisions: OQ-08 (rabies reporting)

## Scope

External history, due status (J05), adverse reactions, recall, booklet, parasite prevention, multi-dose vials.

## Requirements

FR-VAC-006..009, FR-VAC-010..012 (S). Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-056, TC-BR-077..082, TC-BR-122, TC-BR-124, TC-CON-017, TC-CON-025, TC-NJ-014, TC-NJ-015, E2E-SC-04

## Approved scope (Q19, Q59)

Preserve the active plan on in-platform ownership transfer. Re-evaluate recipients. Trace all affected uses under batch recall. E2E-R1-05. See the [decision index](../../../docs/requirements/backend-decisions.md).

## Acceptance criteria

- Due dates by branch time zone
- Recall notifies affected owners
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
