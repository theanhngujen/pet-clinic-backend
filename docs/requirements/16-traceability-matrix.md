# 16 – Requirements Traceability Matrix

| Field | Value |
|---|---|
| Document ID | PHSMS-16 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [04 Business Requirements](04-business-requirements.md), [05 FRs](05-functional-requirements/README.md), [06 BRs](06-business-rules/README.md), [10 Use Cases](10-use-cases/use-case-catalog.md), [14 Scenarios](14-business-scenarios.md), [15 Acceptance Criteria](15-acceptance-criteria.md), [22 Review Report](22-requirements-review-report.md) |

## 1. How this matrix was produced

- The matrix was **generated** on 2026-12-08 by a script that parsed the FR files, the use case catalog and the scenario file. It was not typed by hand.
- Each FR has one row. The columns come from:
  - **Business Objective:** the FR's Objective field.
  - **Actor:** the first actor in the FR's Actors field.
  - **BR ID:** the FR's Business Rules field.
  - **Use Case ID:** the use cases in [the catalog](10-use-cases/use-case-catalog.md) that list this FR. Ranges such as `FR-ORG-003..FR-ORG-008` are expanded.
  - **Scenario ID:** the scenarios in [14](14-business-scenarios.md) that list this FR under Related FR.
  - **Acceptance Criteria ID:** the AC IDs of the FR (`<FR-ID>.ACn`, see [15](15-acceptance-criteria.md)).
- The business objective → business requirement link (BO → BREQ) is in [04](04-business-requirements.md).
- Regenerate the matrix after every change to the FR, UC or scenario files.

The release column was refreshed from all 222 FR definitions for the 2026-12-11 baseline. The two rule links tracked by STP G-07 were refreshed from the same sources.

## 2. Coverage summary

| Measure | Value |
|---|---|
| FRs | 222 |
| FRs with an Objective, an Actor, a Priority and a Release | 222 |
| FRs with at least one AC | 222 (total ACs: 251) |
| FRs linked to at least one BR | 216 |
| FRs linked to a use case | 132 |
| FRs linked to a use case or a scenario | 151 |
| BRs enforced by at least one FR | 132 of 132 |
| Use cases linked to at least one FR | 45 of 45 (all referenced FRs exist) |
| Use cases exercised by a scenario | 27 of 45 |

## 3. Orphan and gap checks

| Check | Result | Assessment |
|---|---|---|
| FR without an actor | 0 | Pass |
| BR not enforced by any FR | 0 | Pass (BR-DAT-008 and BR-VAC-008 were linked to their FRs during the quality gate) |
| Use case without an FR | 0 | Pass |
| FR without an AC | 0 | Pass |
| Duplicate requirement IDs | 0 | Pass |
| FR without a BR | 6: FR-CX-004, FR-CX-006, FR-INV-011, FR-NOT-003, FR-GRM-003, FR-RES-005 | Accepted: these are configuration or display features with no business rule of their own (RRI-21) |
| FR without a use case or scenario | 71 | Accepted for supporting, configuration and reporting FRs. Their FR-level ACs are the acceptance basis (RRI-20) |
| Use case without a scenario | 18: UC-AUTH-01, UC-AUTH-03, UC-ORG-01, UC-APT-02, UC-APT-04, UC-APT-05, UC-MED-01, UC-RX-01, UC-HTL-01, UC-HTL-02, UC-HTL-06, UC-LAB-04, UC-SUR-02, UC-SUR-06, UC-SUR-08, UC-INV-01, UC-RPT-01, UC-NOT-01 | Accepted: these use cases are covered by the ACs of their FRs. Cross-module scenarios were written only where modules interact (RRI-20) |

## 4. Matrix

| Business Objective | Actor | Module | FR ID | BR ID | Use Case ID | Scenario ID | Acceptance Criteria ID | Priority | Release |
|---|---|---|---|---|---|---|---|---|---|
| BO-08 | Guest | AUTH | FR-AUTH-001 | BR-DAT-010, BR-DAT-012 | UC-AUTH-01 | – | FR-AUTH-001.AC1..AC3 | MUST | R1 |
| BO-08 | Registered User | AUTH | FR-AUTH-002 | BR-DAT-012 | UC-AUTH-01 | – | FR-AUTH-002.AC1..AC2 | MUST | R1 |
| BO-08 | Registered User | AUTH | FR-AUTH-003 | BR-SEC-010, BR-DAT-002 | UC-AUTH-02 | – | FR-AUTH-003.AC1..AC3 | MUST | R1 |
| BO-01 | Guest / Registered User | AUTH | FR-AUTH-004 | BR-DAT-012 | UC-AUTH-01 | – | FR-AUTH-004.AC1 | SHOULD | R1 |
| BO-08 | Registered User | AUTH | FR-AUTH-005 | BR-SEC-006 | – | – | FR-AUTH-005.AC1..AC2 | MUST | R1 |
| BO-08 | Registered User | AUTH | FR-AUTH-006 | BR-SEC-010 | UC-AUTH-02 | – | FR-AUTH-006.AC1 | MUST | R1 |
| BO-08 | Registered User | AUTH | FR-AUTH-007 | BR-SEC-006 | – | – | FR-AUTH-007.AC1 | SHOULD | R1 |
| BO-08 | Platform Administrator | AUTH | FR-AUTH-008 | BR-SEC-003, BR-SEC-004 | – | – | FR-AUTH-008.AC1 | MUST | R1 |
| BO-08 | Organization Owner | AUTH | FR-AUTH-009 | BR-SEC-002, BR-SEC-003, BR-SEC-011 | UC-AUTH-03 | – | FR-AUTH-009.AC1..AC2 | MUST | R1 |
| BO-08 | All authenticated actors | AUTH | FR-AUTH-010 | BR-SEC-001, BR-SEC-002, BR-SEC-003, BR-SEC-004, BR-SEC-007, BR-SEC-012 | – | SC-31 | FR-AUTH-010.AC1..AC3 | MUST | R1 |
| BO-08 | Organization Owner / Branch Manager | AUTH | FR-AUTH-011 | BR-SEC-006 | UC-AUTH-03 | – | FR-AUTH-011.AC1..AC2 | MUST | R1 |
| BO-08 | Staff member with several memberships | AUTH | FR-AUTH-012 | BR-SEC-001, BR-SEC-003 | UC-AUTH-02 | SC-31 | FR-AUTH-012.AC1 | MUST | R1 |
| BO-08 | Organization Owner | AUTH | FR-AUTH-013 | BR-SEC-004 | – | – | FR-AUTH-013.AC1 | COULD | R2 |
| BO-08 | Organization Owner | ORG | FR-ORG-001 | BR-ORG-001, BR-ORG-002 | UC-ORG-01 | – | FR-ORG-001.AC1 | MUST | R1 |
| BO-08 | Platform Administrator | ORG | FR-ORG-002 | BR-ORG-001, BR-ORG-002 | UC-ORG-01 | – | FR-ORG-002.AC1 | MUST | R1 |
| BO-08 | Organization Owner | ORG | FR-ORG-003 | BR-ORG-003, BR-DAT-008 | UC-ORG-02 | – | FR-ORG-003.AC1 | MUST | R1 |
| BO-01 | Branch Manager | ORG | FR-ORG-004 | BR-SCH-003, BR-SCH-013 | UC-ORG-02 | – | FR-ORG-004.AC1 | MUST | R1 |
| BO-01 | Branch Manager | ORG | FR-ORG-005 | BR-ORG-003, BR-SCH-003, BR-SCH-004, BR-SCH-005, BR-SCH-010 | UC-ORG-02 | – | FR-ORG-005.AC1 | MUST | R1 |
| BO-01 | Branch Manager | ORG | FR-ORG-006 | BR-SCH-006, BR-SCH-007, BR-FIN-007 | UC-ORG-02 | – | FR-ORG-006.AC1 | MUST | R1 |
| BO-06 | Branch Manager | ORG | FR-ORG-007 | BR-FIN-007, BR-ORG-003 | UC-ORG-02 | – | FR-ORG-007.AC1 | SHOULD | R1 |
| BO-07 | Branch Manager | ORG | FR-ORG-008 | BR-HTL-002, BR-HTL-008, BR-HTL-009, BR-HTL-010 | UC-ORG-02 | – | FR-ORG-008.AC1 | MUST | R2 |
| BO-08 | Organization Owner | ORG | FR-ORG-009 | BR-ORG-004, BR-ORG-005, BR-FIN-013 | – | SC-30 | FR-ORG-009.AC1..AC2 | MUST | R1 |
| BO-01 | Branch Manager | ORG | FR-ORG-010 | BR-ORG-001 | – | – | FR-ORG-010.AC1 | SHOULD | R1 |
| BO-03 | Pet Owner | PET | FR-PET-001 | BR-PET-001, BR-DAT-004 | UC-PET-03 | – | FR-PET-001.AC1 | MUST | R1 |
| BO-02 | Receptionist | PET | FR-PET-002 | BR-PET-006, BR-DAT-012 | UC-PET-03, UC-APT-05 | SC-37 | FR-PET-002.AC1..AC2 | MUST | R1 |
| BO-02 | Receptionist | PET | FR-PET-003 | BR-PET-006, BR-SEC-001 | – | – | FR-PET-003.AC1 | MUST | R1 |
| BO-03 | Veterinary Technician | PET | FR-PET-004 | BR-PET-007, BR-DAT-004 | UC-PET-03 | – | FR-PET-004.AC1 | MUST | R1 |
| BO-03 | Veterinarian | PET | FR-PET-005 | BR-MED-006, BR-DAT-004 | UC-PET-03 | – | FR-PET-005.AC1 | MUST | R1 |
| BO-03 | Veterinarian | PET | FR-PET-006 | BR-PET-004 | UC-PET-03 | – | FR-PET-006.AC1 | SHOULD | R1 |
| BO-03 | Pet Owner | PET | FR-PET-007 | BR-PET-003, BR-SEC-008 | UC-PET-03 | – | FR-PET-007.AC1..AC2 | SHOULD | R1 |
| BO-03 | Pet Owner | PET | FR-PET-008 | BR-PET-002, BR-PET-003 | UC-PET-01 | SC-28 | FR-PET-008.AC1..AC2 | SHOULD | R1 |
| BO-03 | Veterinarian | PET | FR-PET-009 | BR-MED-007 | – | SC-15 | FR-PET-009.AC1 | MUST | R1 |
| BO-03 | Pet Owner | PET | FR-PET-010 | BR-DAT-004, BR-VAC-004 | – | – | FR-PET-010.AC1 | SHOULD | R1 |
| BO-03 | Pet Owner | PET | FR-PET-011 | BR-PET-005, BR-SEC-007, BR-DAT-002 | UC-PET-02 | SC-14, SC-29 | FR-PET-011.AC1..AC2 | SHOULD | R2 |
| BO-02 | Branch Manager | PET | FR-PET-012 | BR-DAT-002, BR-DAT-012, BR-PET-001 | – | SC-37 | FR-PET-012.AC1 | SHOULD | R1 |
| BO-03 | Pet Owner | PET | FR-PET-013 | BR-SEC-007, BR-DAT-004 | – | – | FR-PET-013.AC1 | MUST | R1 |
| BO-03 | Pet Owner | PET | FR-PET-014 | BR-SEC-012 | – | – | FR-PET-014.AC1 | COULD | R4 |
| BO-08 | Organization Owner | STF | FR-STF-001 | BR-SEC-002, BR-DAT-012 | UC-AUTH-03 | – | FR-STF-001.AC1 | MUST | R1 |
| BO-08 | Organization Owner | STF | FR-STF-002 | BR-MED-001, BR-ORG-002 | – | – | FR-STF-002.AC1 | MUST | R1 |
| BO-02 | Organization Owner | STF | FR-STF-003 | BR-SEC-002 | – | – | FR-STF-003.AC1 | MUST | R1 |
| BO-01 | Branch Manager | STF | FR-STF-004 | BR-SCH-002, BR-SCH-003 | UC-STF-01 | – | FR-STF-004.AC1 | MUST | R1 |
| BO-01 | Branch Manager | STF | FR-STF-005 | BR-SCH-013 | UC-STF-01 | SC-22 | FR-STF-005.AC1 | MUST | R1 |
| BO-02 | Branch Manager | STF | FR-STF-006 | BR-MED-001 | – | – | FR-STF-006.AC1 | MUST | R1 |
| BO-01 | Branch Manager | STF | FR-STF-007 | BR-SCH-013, BR-SCH-006 | UC-STF-01 | SC-22 | FR-STF-007.AC1 | MUST | R1 |
| BO-08 | Organization Owner | STF | FR-STF-008 | BR-SEC-006, BR-MED-003 | UC-AUTH-03 | – | FR-STF-008.AC1 | MUST | R1 |
| BO-01 | Branch Manager | RES | FR-RES-001 | BR-SCH-001 | – | – | FR-RES-001.AC1 | MUST | R1 |
| BO-01 | Branch Manager | RES | FR-RES-002 | BR-SCH-001, BR-SCH-002 | – | – | FR-RES-002.AC1 | MUST | R1 |
| BO-01 | System | RES | FR-RES-003 | BR-SCH-001, BR-SCH-004, BR-SCH-011 | – | SC-21 | FR-RES-003.AC1..AC2 | MUST | R1 |
| BO-01 | Branch Manager | RES | FR-RES-004 | BR-SCH-014 | – | SC-23 | FR-RES-004.AC1 | MUST | R1 |
| BO-09 | Branch Manager | RES | FR-RES-005 | – | – | – | FR-RES-005.AC1 | SHOULD | R1 |
| BO-02 | Organization Owner | SVC | FR-SVC-001 | BR-DAT-005, BR-ORG-002 | – | – | FR-SVC-001.AC1 | MUST | R1 |
| BO-01 | Branch Manager | SVC | FR-SVC-002 | BR-SCH-005, BR-ORG-002 | – | – | FR-SVC-002.AC1 | MUST | R1 |
| BO-06 | Branch Manager | SVC | FR-SVC-003 | BR-ORG-003, BR-FIN-002 | – | – | FR-SVC-003.AC1 | MUST | R1 |
| BO-06 | Branch Manager | SVC | FR-SVC-004 | BR-DAT-003, BR-FIN-002, BR-FIN-012 | – | SC-33 | FR-SVC-004.AC1 | MUST | R1 |
| BO-06 | Branch Manager | SVC | FR-SVC-005 | BR-GRM-002, BR-FIN-011 | – | – | FR-SVC-005.AC1 | SHOULD | R1 |
| BO-06 | Organization Owner | SVC | FR-SVC-006 | BR-FIN-013 | – | – | FR-SVC-006.AC1 | SHOULD | R2 |
| BO-06 | Organization Owner | SVC | FR-SVC-007 | BR-FIN-016 | – | – | FR-SVC-007.AC1 | COULD | R4 |
| BO-06 | Pet Owner | SVC | FR-SVC-008 | BR-FIN-012, BR-PET-007 | – | SC-33 | FR-SVC-008.AC1 | MUST | R1 |
| BO-02 | Branch Manager | SVC | FR-SVC-009 | BR-SCH-008, BR-VAC-002 | – | SC-01 | FR-SVC-009.AC1 | SHOULD | R1 |
| BO-01 | Guest | APT | FR-APT-001 | BR-ORG-001 | – | – | FR-APT-001.AC1 | SHOULD | R1 |
| BO-01 | Pet Owner | APT | FR-APT-002 | BR-SCH-001, BR-SCH-002, BR-SCH-003, BR-SCH-008, BR-SCH-009 | UC-APT-01 | SC-01 | FR-APT-002.AC1..AC2 | MUST | R1 |
| BO-01 | Pet Owner | APT | FR-APT-003 | BR-SCH-004, BR-SCH-005, BR-ORG-003, BR-FIN-007 | UC-APT-01 | SC-01, SC-21 | FR-APT-003.AC1..AC2 | MUST | R1 |
| BO-01 | System Scheduler | APT | FR-APT-004 | BR-SCH-004, BR-FIN-008 | UC-APT-01 | SC-24 | FR-APT-004.AC1 | MUST | R1 |
| BO-01 | Receptionist | APT | FR-APT-005 | BR-SCH-005, BR-FIN-007 | UC-APT-02 | – | FR-APT-005.AC1 | MUST | R1 |
| BO-01 | Pet Owner | APT | FR-APT-006 | BR-SCH-010, BR-SCH-006 | UC-APT-04 | SC-03 | FR-APT-006.AC1 | MUST | R1 |
| BO-01 | Pet Owner | APT | FR-APT-007 | BR-SCH-006, BR-FIN-007 | UC-APT-04 | SC-30 | FR-APT-007.AC1 | MUST | R1 |
| BO-02 | Receptionist | APT | FR-APT-008 | BR-SCH-011 | UC-APT-05 | SC-36 | FR-APT-008.AC1 | MUST | R1 |
| BO-02 | Receptionist | APT | FR-APT-009 | BR-SCH-007, BR-SCH-012 | UC-APT-03 | SC-01, SC-33, SC-34 | FR-APT-009.AC1 | MUST | R1 |
| BO-02 | Receptionist | APT | FR-APT-010 | BR-SCH-011 | UC-APT-03 | – | FR-APT-010.AC1 | MUST | R1 |
| BO-02 | Receptionist | APT | FR-APT-011 | BR-SCH-001, BR-SCH-002, BR-SCH-013 | – | – | FR-APT-011.AC1 | MUST | R1 |
| BO-02 | Veterinarian | APT | FR-APT-012 | BR-MED-008, BR-GRM-002, BR-FIN-011 | – | SC-05 | FR-APT-012.AC1 | MUST | R1 |
| BO-02 | Performing staff | APT | FR-APT-013 | BR-SCH-008, BR-SCH-012 | – | SC-02, SC-26 | FR-APT-013.AC1..AC2 | MUST | R1 |
| BO-01 | Receptionist | APT | FR-APT-014 | BR-SCH-007, BR-FIN-007 | – | – | FR-APT-014.AC1 | MUST | R1 |
| BO-01 | Receptionist | APT | FR-APT-015 | BR-SCH-012 | – | SC-34 | FR-APT-015.AC1 | SHOULD | R1 |
| BO-06 | Receptionist | APT | FR-APT-016 | BR-FIN-001 | – | – | FR-APT-016.AC1 | MUST | R1 |
| BO-01 | Pet Owner | APT | FR-APT-017 | BR-SCH-001 | – | – | FR-APT-017.AC1 | COULD | R2 |
| BO-02 | All branch staff | APT | FR-APT-018 | BR-SEC-002 | – | – | FR-APT-018.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-001 | BR-VAC-003, BR-VAC-005 | – | – | FR-VAC-001.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-002 | BR-VAC-003, BR-DAT-001 | – | – | FR-VAC-002.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-003 | BR-VAC-003, BR-VAC-004, BR-VAC-007 | – | – | FR-VAC-003.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-004 | BR-VAC-002, BR-MED-001 | UC-VAC-01 | SC-02 | FR-VAC-004.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-005 | BR-VAC-001, BR-VAC-002, BR-INV-002, BR-INV-003, BR-INV-005, BR-VAC-007, BR-VAC-008 | UC-VAC-01 | SC-03 | FR-VAC-005.AC1..AC2 | MUST | R1 |
| BO-04 | Pet Owner | VAC | FR-VAC-006 | BR-VAC-004, BR-DAT-004 | – | – | FR-VAC-006.AC1 | MUST | R1 |
| BO-04 | System Scheduler | VAC | FR-VAC-007 | BR-VAC-007, BR-MED-007 | – | SC-02 | FR-VAC-007.AC1 | MUST | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-008 | BR-VAC-006, BR-MED-006 | UC-VAC-01 | – | FR-VAC-008.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | VAC | FR-VAC-009 | BR-VAC-006, BR-INV-005 | UC-VAC-02 | SC-04 | FR-VAC-009.AC1 | MUST | R1 |
| BO-04 | Pet Owner | VAC | FR-VAC-010 | BR-DAT-004, BR-VAC-008 | – | – | FR-VAC-010.AC1 | SHOULD | R1 |
| BO-04 | Veterinarian | VAC | FR-VAC-011 | BR-VAC-007, BR-INV-003 | – | – | FR-VAC-011.AC1 | SHOULD | R1 |
| BO-05 | Veterinary Technician | VAC | FR-VAC-012 | BR-VAC-005, BR-INV-002 | – | – | FR-VAC-012.AC1 | SHOULD | R1 |
| BO-03 | Veterinary Technician | MED | FR-MED-001 | BR-DAT-004, BR-MED-006 | UC-MED-01 | – | FR-MED-001.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-002 | BR-MED-001 | UC-MED-01 | – | FR-MED-002.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-003 | BR-DAT-006 | UC-MED-01 | – | FR-MED-003.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-004 | BR-MED-004, BR-MED-005 | UC-MED-01 | – | FR-MED-004.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-005 | BR-INV-002, BR-INV-003, BR-MED-008 | UC-MED-01 | – | FR-MED-005.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-006 | BR-MED-004 | UC-MED-01 | – | FR-MED-006.AC1 | SHOULD | R1 |
| BO-03 | Veterinarian | MED | FR-MED-007 | BR-SCH-003 | UC-MED-01 | – | FR-MED-007.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-008 | BR-PET-005 | UC-MED-01 | SC-14 | FR-MED-008.AC1 | SHOULD | R1 |
| BO-03 | Veterinarian | MED | FR-MED-009 | BR-DAT-004, BR-SEC-007 | UC-MED-01 | – | FR-MED-009.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-010 | BR-MED-001, BR-MED-002, BR-MED-003 | UC-MED-01 | – | FR-MED-010.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-011 | BR-MED-002, BR-DAT-001 | UC-MED-01 | – | FR-MED-011.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-012 | BR-SEC-001, BR-PET-005, BR-DAT-002 | UC-PET-02, UC-MED-01 | SC-29 | FR-MED-012.AC1 | MUST | R1 |
| BO-03 | Veterinarian | MED | FR-MED-013 | BR-MED-007, BR-SUR-009 | – | SC-15 | FR-MED-013.AC1 | MUST | R1 |
| BO-03 | Veterinarian | RX | FR-RX-001 | BR-MED-001, BR-MED-005 | UC-RX-01 | – | FR-RX-001.AC1 | MUST | R1 |
| BO-03 | Veterinarian | RX | FR-RX-002 | BR-MED-006 | UC-RX-01 | – | FR-RX-002.AC1 | SHOULD | R1 |
| BO-03 | Veterinarian | RX | FR-RX-003 | BR-RX-001, BR-RX-005 | UC-RX-01 | – | FR-RX-003.AC1 | MUST | R1 |
| BO-05 | Veterinarian | RX | FR-RX-004 | BR-RX-002, BR-RX-003, BR-INV-001, BR-INV-004, BR-INV-006 | UC-RX-02 | SC-27 | FR-RX-004.AC1..AC2 | MUST | R1 |
| BO-03 | Veterinary Technician | RX | FR-RX-005 | BR-INV-002, BR-HTL-005 | – | – | FR-RX-005.AC1 | SHOULD | R1 |
| BO-03 | Veterinarian | RX | FR-RX-006 | BR-SEC-007 | – | – | FR-RX-006.AC1 | MUST | R1 |
| BO-05 | Veterinary Technician | RX | FR-RX-007 | BR-INV-007, BR-FIN-002 | – | – | FR-RX-007.AC1 | COULD | R2 |
| BO-02 | Groomer | GRM | FR-GRM-001 | BR-GRM-001, BR-PET-007 | UC-GRM-01 | SC-19 | FR-GRM-001.AC1 | MUST | R2 |
| BO-06 | Groomer | GRM | FR-GRM-002 | BR-FIN-012, BR-GRM-002 | UC-GRM-01 | – | FR-GRM-002.AC1 | MUST | R2 |
| BO-02 | Groomer | GRM | FR-GRM-003 | – | UC-GRM-01 | – | FR-GRM-003.AC1 | SHOULD | R2 |
| BO-06 | Groomer | GRM | FR-GRM-004 | BR-GRM-002, BR-GRM-003 | UC-GRM-01 | SC-20 | FR-GRM-004.AC1..AC2 | MUST | R2 |
| BO-02 | Groomer | GRM | FR-GRM-005 | BR-GRM-005, BR-INV-003 | UC-GRM-01 | – | FR-GRM-005.AC1 | MUST | R2 |
| BO-07 | Groomer | GRM | FR-GRM-006 | BR-GRM-004, BR-MED-008 | UC-GRM-01 | SC-19 | FR-GRM-006.AC1 | MUST | R2 |
| BO-02 | Groomer | GRM | FR-GRM-007 | BR-GRM-004, BR-GRM-006 | UC-GRM-01 | – | FR-GRM-007.AC1 | MUST | R2 |
| BO-07 | Receptionist | GRM | FR-GRM-008 | BR-GRM-007, BR-PET-003 | UC-GRM-01 | – | FR-GRM-008.AC1 | MUST | R2 |
| BO-02 | Groomer | GRM | FR-GRM-009 | BR-GRM-005 | – | – | FR-GRM-009.AC1 | SHOULD | R2 |
| BO-02 | Branch Manager | HTL | FR-HTL-001 | BR-HTL-001 | – | – | FR-HTL-001.AC1 | MUST | R2 |
| BO-01 | Pet Owner | HTL | FR-HTL-002 | BR-HTL-001, BR-HTL-010, BR-DAT-008 | UC-HTL-01 | – | FR-HTL-002.AC1 | MUST | R2 |
| BO-01 | Pet Owner | HTL | FR-HTL-003 | BR-HTL-001, BR-SCH-004, BR-FIN-007, BR-FIN-010 | UC-HTL-01 | – | FR-HTL-003.AC1 | MUST | R2 |
| BO-07 | Receptionist | HTL | FR-HTL-004 | BR-HTL-002, BR-VAC-004 | UC-HTL-02 | – | FR-HTL-004.AC1 | MUST | R2 |
| BO-07 | Boarding Staff | HTL | FR-HTL-005 | BR-HTL-003, BR-HTL-004, BR-HTL-006 | UC-HTL-02 | – | FR-HTL-005.AC1..AC2 | MUST | R2 |
| BO-07 | Boarding Staff | HTL | FR-HTL-006 | BR-HTL-005, BR-HTL-006 | UC-HTL-03 | SC-16 | FR-HTL-006.AC1 | MUST | R2 |
| BO-01 | Boarding Staff | HTL | FR-HTL-007 | BR-GRM-005 | UC-HTL-03 | – | FR-HTL-007.AC1 | SHOULD | R2 |
| BO-07 | Boarding Staff | HTL | FR-HTL-008 | BR-HTL-006, BR-HTL-011, BR-MED-008 | UC-HTL-03 | SC-16 | FR-HTL-008.AC1 | MUST | R2 |
| BO-02 | Boarding Staff | HTL | FR-HTL-009 | BR-HTL-001, BR-HTL-003 | UC-HTL-04 | SC-16, SC-17 | FR-HTL-009.AC1 | MUST | R2 |
| BO-01 | Pet Owner | HTL | FR-HTL-010 | BR-HTL-007, BR-HTL-001 | UC-HTL-04 | SC-17 | FR-HTL-010.AC1 | MUST | R2 |
| BO-06 | Receptionist | HTL | FR-HTL-011 | BR-HTL-008, BR-HTL-010 | UC-HTL-05 | – | FR-HTL-011.AC1 | SHOULD | R2 |
| BO-06 | Receptionist | HTL | FR-HTL-012 | BR-HTL-004, BR-HTL-008, BR-FIN-001, BR-GRM-007 | UC-HTL-05 | – | FR-HTL-012.AC1 | MUST | R2 |
| BO-07 | System Scheduler | HTL | FR-HTL-013 | BR-HTL-009 | UC-HTL-06 | SC-18 | FR-HTL-013.AC1 | MUST | R2 |
| BO-07 | Boarding Staff | HTL | FR-HTL-014 | BR-HTL-003, BR-HTL-011 | UC-HTL-05 | – | FR-HTL-014.AC1 | MUST | R2 |
| BO-03 | Veterinarian | LAB | FR-LAB-001 | BR-LAB-004, BR-LAB-005, BR-LAB-007 | – | – | FR-LAB-001.AC1 | MUST | R2 |
| BO-03 | Veterinarian | LAB | FR-LAB-002 | BR-LAB-007, BR-MED-008 | UC-LAB-01 | SC-05 | FR-LAB-002.AC1 | MUST | R2 |
| BO-03 | Veterinary Technician | LAB | FR-LAB-003 | BR-LAB-007, BR-SEC-012 | UC-LAB-02 | SC-06 | FR-LAB-003.AC1 | MUST | R2 |
| BO-03 | Laboratory Technician | LAB | FR-LAB-004 | BR-LAB-002 | UC-LAB-02 | SC-06, SC-07 | FR-LAB-004.AC1 | MUST | R2 |
| BO-03 | Laboratory Technician | LAB | FR-LAB-005 | BR-LAB-004, BR-LAB-006 | UC-LAB-03 | – | FR-LAB-005.AC1 | MUST | R2 |
| BO-03 | Laboratory Technician | LAB | FR-LAB-006 | BR-LAB-003 | – | – | FR-LAB-006.AC1 | SHOULD | R2 |
| BO-03 | Veterinarian | LAB | FR-LAB-007 | BR-LAB-001 | UC-LAB-03 | – | FR-LAB-007.AC1 | MUST | R2 |
| BO-03 | Verifier | LAB | FR-LAB-008 | BR-LAB-003, BR-DAT-001 | UC-LAB-04 | SC-08 | FR-LAB-008.AC1 | MUST | R2 |
| BO-03 | Laboratory Technician | LAB | FR-LAB-009 | BR-LAB-001, BR-LAB-004 | – | – | FR-LAB-009.AC1 | MUST | R2 |
| BO-03 | Veterinarian | LAB | FR-LAB-010 | BR-LAB-004 | – | – | FR-LAB-010.AC1 | COULD | R4 |
| BO-03 | Veterinarian | LAB | FR-LAB-011 | BR-LAB-003 | – | – | FR-LAB-011.AC1 | SHOULD | R2 |
| BO-03 | Veterinarian | LAB | FR-LAB-012 | BR-INV-007, BR-FIN-001 | – | – | FR-LAB-012.AC1 | MUST | R2 |
| BO-07 | Veterinarian | SUR | FR-SUR-001 | BR-MED-001 | UC-SUR-01 | SC-09, SC-36 | FR-SUR-001.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-002 | BR-SUR-002 | UC-SUR-01 | SC-09 | FR-SUR-002.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-003 | BR-SUR-003, BR-SUR-008 | UC-SUR-02 | – | FR-SUR-003.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-004 | BR-MED-001, BR-SUR-001 | UC-SUR-02 | – | FR-SUR-004.AC1 | MUST | R3 |
| BO-07 | Pet Owner | SUR | FR-SUR-005 | BR-SUR-001, BR-SUR-003, BR-SUR-006, BR-FIN-010 | UC-SUR-03 | SC-36 | FR-SUR-005.AC1 | MUST | R3 |
| BO-07 | Pet Owner | SUR | FR-SUR-006 | BR-SUR-004, BR-FIN-007 | UC-SUR-03 | SC-11 | FR-SUR-006.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-007 | BR-SUR-001, BR-SUR-008, BR-SCH-001, BR-SCH-002 | UC-SUR-04 | SC-10, SC-23 | FR-SUR-007.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-008 | BR-SUR-002 | UC-SUR-05 | SC-08 | FR-SUR-008.AC1 | MUST | R3 |
| BO-07 | Veterinarian with anaesthesia duty | SUR | FR-SUR-009 | BR-SUR-010, BR-INV-002, BR-DAT-001 | UC-SUR-05 | – | FR-SUR-009.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-010 | BR-SUR-005, BR-DAT-001 | UC-SUR-05 | – | FR-SUR-010.AC1 | MUST | R3 |
| BO-05 | Veterinary Technician | SUR | FR-SUR-011 | BR-INV-002, BR-INV-003, BR-SUR-007, BR-FIN-011 | UC-SUR-05 | SC-13 | FR-SUR-011.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-012 | BR-SUR-006 | UC-SUR-05 | SC-36 | FR-SUR-012.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-013 | BR-FIN-007, BR-INV-007 | UC-SUR-08 | SC-11, SC-12 | FR-SUR-013.AC1 | MUST | R3 |
| BO-07 | Veterinary Technician | SUR | FR-SUR-014 | BR-SUR-005, BR-SUR-010 | UC-SUR-06 | – | FR-SUR-014.AC1 | MUST | R3 |
| BO-07 | Veterinarian/Surgeon | SUR | FR-SUR-015 | BR-SUR-005, BR-GRM-007 | UC-SUR-07 | – | FR-SUR-015.AC1 | MUST | R3 |
| BO-07 | Veterinarian/Surgeon | SUR | FR-SUR-016 | BR-SUR-005, BR-FIN-011 | UC-SUR-07 | SC-14 | FR-SUR-016.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-017 | BR-SUR-009, BR-FIN-001 | – | SC-15 | FR-SUR-017.AC1 | MUST | R3 |
| BO-07 | Veterinary Surgeon | SUR | FR-SUR-018 | BR-SEC-007 | – | – | FR-SUR-018.AC1 | SHOULD | R3 |
| BO-05 | Inventory Staff | INV | FR-INV-001 | BR-INV-006, BR-RX-004 | – | – | FR-INV-001.AC1 | MUST | R1 |
| BO-05 | Branch Manager | INV | FR-INV-002 | BR-SEC-002 | – | – | FR-INV-002.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-003 | BR-DAT-005 | – | – | FR-INV-003.AC1 | SHOULD | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-004 | BR-INV-002, BR-INV-006, BR-INV-010 | UC-INV-01 | – | FR-INV-004.AC1 | MUST | R1 |
| BO-05 | System on behalf of clinical and operational staff | INV | FR-INV-005 | BR-INV-001, BR-INV-002, BR-INV-003, BR-INV-005 | UC-INV-01 | – | FR-INV-005.AC1..AC2 | MUST | R1 |
| BO-05 | System | INV | FR-INV-006 | BR-INV-001 | UC-INV-01 | SC-02, SC-03 | FR-INV-006.AC1 | SHOULD | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-007 | BR-INV-009 | UC-INV-01 | – | FR-INV-007.AC1 | SHOULD | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-008 | BR-INV-008, BR-SEC-011 | UC-INV-01 | – | FR-INV-008.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-009 | BR-INV-002, BR-VAC-005 | UC-INV-01 | – | FR-INV-009.AC1 | MUST | R1 |
| BO-05 | System | INV | FR-INV-010 | BR-INV-004 | UC-INV-01 | – | FR-INV-010.AC1 | MUST | R1 |
| BO-05 | System Scheduler | INV | FR-INV-011 | – | – | SC-03 | FR-INV-011.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-012 | BR-INV-005, BR-VAC-006 | UC-VAC-02 | SC-04 | FR-INV-012.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-013 | BR-SEC-004 | UC-VAC-02 | SC-04 | FR-INV-013.AC1 | MUST | R1 |
| BO-05 | Inventory Staff | INV | FR-INV-014 | BR-INV-002 | – | – | FR-INV-014.AC1 | COULD | R2 |
| BO-05 | Veterinary Technician | INV | FR-INV-015 | BR-INV-007, BR-INV-002 | UC-INV-01 | – | FR-INV-015.AC1 | MUST | R1 |
| BO-06 | Receptionist | PAY | FR-PAY-001 | BR-FIN-010, BR-DAT-003 | – | – | FR-PAY-001.AC1 | MUST | R1 |
| BO-06 | Pet Owner | PAY | FR-PAY-002 | BR-FIN-010 | UC-SUR-03 | SC-10 | FR-PAY-002.AC1 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-003 | BR-FIN-001, BR-FIN-002, BR-DAT-003 | UC-PAY-01 | SC-01, SC-13, SC-20 | FR-PAY-003.AC1..AC2 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-004 | BR-FIN-016, BR-FIN-013, BR-SEC-009 | UC-PAY-01 | SC-32 | FR-PAY-004.AC1 | SHOULD | R1 |
| BO-06 | Cashier | PAY | FR-PAY-005 | BR-FIN-004, BR-FIN-014 | UC-PAY-02 | – | FR-PAY-005.AC1 | MUST | R1 |
| BO-06 | Pet Owner | PAY | FR-PAY-006 | BR-FIN-003, BR-FIN-009 | UC-PAY-02 | – | FR-PAY-006.AC1 | SHOULD | R1 |
| BO-06 | Payment Gateway | PAY | FR-PAY-007 | BR-FIN-003, BR-FIN-008, BR-DAT-007 | UC-PAY-02 | SC-24, SC-25 | FR-PAY-007.AC1..AC2 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-008 | BR-FIN-007, BR-FIN-004 | UC-PAY-02 | SC-12 | FR-PAY-008.AC1 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-009 | BR-FIN-004 | UC-PAY-02 | – | FR-PAY-009.AC1 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-010 | BR-FIN-005, BR-FIN-006, BR-FIN-001, BR-SEC-011 | UC-PAY-03 | SC-24, SC-26, SC-30 | FR-PAY-010.AC1..AC2 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-011 | BR-FIN-002, BR-DAT-011 | UC-PAY-03 | SC-26 | FR-PAY-011.AC1 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-012 | BR-FIN-014 | – | – | FR-PAY-012.AC1 | SHOULD | R1 |
| BO-06 | Branch Manager | PAY | FR-PAY-013 | BR-FIN-003 | – | – | FR-PAY-013.AC1 | SHOULD | R2 |
| BO-06 | Cashier | PAY | FR-PAY-014 | BR-FIN-015 | – | – | FR-PAY-014.AC1 | MUST | R1 |
| BO-06 | Cashier | PAY | FR-PAY-015 | BR-FIN-015 | – | – | FR-PAY-015.AC1 | SHOULD | R2 |
| BO-06 | Cashier | PAY | FR-PAY-016 | BR-FIN-004 | – | – | FR-PAY-016.AC1 | SHOULD | R1 |
| BO-01 | System | NOT | FR-NOT-001 | BR-DAT-007, BR-DAT-010 | – | SC-04 | FR-NOT-001.AC1..AC2 | MUST | R1 |
| BO-04 | System Scheduler | NOT | FR-NOT-002 | BR-MED-007, BR-VAC-007 | – | – | FR-NOT-002.AC1 | MUST | R1 |
| BO-01 | Organization Owner | NOT | FR-NOT-003 | – | – | – | FR-NOT-003.AC1 | SHOULD | R1 |
| BO-01 | Pet Owner | NOT | FR-NOT-004 | BR-DAT-010 | UC-NOT-01 | – | FR-NOT-004.AC1 | MUST | R1 |
| BO-01 | System | NOT | FR-NOT-005 | BR-DAT-007 | – | SC-04 | FR-NOT-005.AC1 | SHOULD | R1 |
| BO-01 | All users | NOT | FR-NOT-006 | BR-SEC-001 | – | – | FR-NOT-006.AC1 | MUST | R1 |
| BO-02 | System | NOT | FR-NOT-007 | BR-LAB-006 | – | – | FR-NOT-007.AC1 | MUST | R1 |
| BO-01 | Pet Owner | CX | FR-CX-001 | BR-DAT-002 | – | – | FR-CX-001.AC1 | SHOULD | R2 |
| BO-01 | Branch Manager | CX | FR-CX-002 | BR-SEC-007 | – | – | FR-CX-002.AC1 | SHOULD | R2 |
| BO-01 | Pet Owner | CX | FR-CX-003 | BR-SEC-001 | – | – | FR-CX-003.AC1 | SHOULD | R2 |
| BO-01 | Pet Owner | CX | FR-CX-004 | – | – | – | FR-CX-004.AC1 | COULD | R2 |
| BO-01 | Pet Owner | CX | FR-CX-005 | BR-FIN-004 | – | – | FR-CX-005.AC1 | COULD | R4 |
| BO-01 | Organization Owner | CX | FR-CX-006 | – | – | – | FR-CX-006.AC1 | WONT | R4 |
| BO-09 | Branch Manager | RPT | FR-RPT-001 | BR-FIN-001, BR-DAT-011 | UC-RPT-01 | – | FR-RPT-001.AC1 | MUST | R1 |
| BO-01 | Branch Manager | RPT | FR-RPT-002 | BR-SCH-007 | UC-RPT-01 | – | FR-RPT-002.AC1 | MUST | R1 |
| BO-09 | Branch Manager | RPT | FR-RPT-003 | BR-SEC-004 | UC-RPT-01 | – | FR-RPT-003.AC1 | SHOULD | R1 |
| BO-09 | Branch Manager | RPT | FR-RPT-004 | BR-HTL-001 | UC-RPT-01 | – | FR-RPT-004.AC1 | SHOULD | R2 |
| BO-05 | Inventory Staff | RPT | FR-RPT-005 | BR-INV-010 | UC-RPT-01 | – | FR-RPT-005.AC1 | MUST | R1 |
| BO-09 | Branch Manager | RPT | FR-RPT-006 | BR-SEC-002 | UC-RPT-01 | – | FR-RPT-006.AC1 | SHOULD | R1 |
| BO-09 | Report users | RPT | FR-RPT-007 | BR-DAT-002 | UC-RPT-01 | – | FR-RPT-007.AC1 | SHOULD | R1 |
| BO-09 | Organization Owner | RPT | FR-RPT-008 | BR-SEC-002 | UC-RPT-01 | – | FR-RPT-008.AC1 | SHOULD | R1 |
| BO-08 | Platform Administrator | ADM | FR-ADM-001 | BR-ORG-005, BR-SEC-004 | UC-ORG-01 | – | FR-ADM-001.AC1 | MUST | R1 |
| BO-08 | Platform Administrator | ADM | FR-ADM-002 | BR-DAT-005 | – | – | FR-ADM-002.AC1 | MUST | R1 |
| BO-08 | System | ADM | FR-ADM-003 | BR-DAT-002 | – | SC-35 | FR-ADM-003.AC1 | MUST | R1 |
| BO-08 | Platform Support Agent | ADM | FR-ADM-004 | BR-SEC-005 | UC-ADM-01 | SC-35 | FR-ADM-004.AC1..AC2 | MUST | R1 |
| BO-08 | Platform Administrator | ADM | FR-ADM-005 | BR-DAT-002 | – | – | FR-ADM-005.AC1 | SHOULD | R1 |
| BO-08 | System | ADM | FR-ADM-006 | BR-SEC-012 | – | – | FR-ADM-006.AC1 | SHOULD | R2 |
| BO-08 | Organization Owner | ADM | FR-ADM-007 | BR-DAT-009 | – | – | FR-ADM-007.AC1 | SHOULD | R2 |
| BO-08 | Pet Owner | ADM | FR-ADM-008 | BR-DAT-009, BR-DAT-010 | – | – | FR-ADM-008.AC1 | MUST | R1 |
