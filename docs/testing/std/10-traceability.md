# STD 10 – Test Traceability and Coverage

Generated on 2026-12-11 by `node tools/gen-test-trace.js` from the SRS ([RTM](../../requirements/16-traceability-matrix.md), FR, BR, NFR, SM and scenario files) and the STD files. Do not edit by hand; regenerate after any change.

## 1. Coverage summary

| Measure | Value |
|---|---|
| Explicit test cases (TC/E2E) | 416 (P1 295, P2 108, P3 13) |
| By file | 01: 123, 02: 51, 03: 33, 04: 42, 05: 55, 06: 38, 07: 28, 08: 23, 09: 23 |
| AC-derived acceptance tests (AT) | 251 for 222 FRs; R1: 175 ATs for 149 FRs (scheduled); R2+: 76 (listed, not scheduled) |
| R1 FRs with ≥ 1 test | 149 / 149 (every FR has ≥ 1 AC); with an explicit TC as well: 80 |
| R1 business rules with ≥ 1 explicit TC | 95 / 95 |
| R2/R3 business rules | 37: AT only (STP G-01) |
| R1 state machines with TCs | 12 / 12 |
| NFRs with an explicit TC | 50 / 64; other owner or method: 14; uncovered: 0 |
| AC-REL-02 scenarios with an E2E test | 18 / 18 |
| Security suites TS-01..05 | 5 / 5 |
| SRS threats (THR) with a test | 15 / 15 |
| Duplicate test IDs / unknown requirement IDs in STD | 0 / 0 |

## 2. Business rules

| BR | Title | Release | Tests |
|---|---|---|---|
| BR-SEC-001 | Tenant isolation | R1 | TC-DB-010, TC-DB-062, TC-SEC-001, TC-SEC-002, TC-SEC-003, TC-SEC-004, TC-SEC-007, TC-SEC-008, TC-SEC-082 |
| BR-SEC-002 | Branch scope | R1 | TC-DB-063, TC-SEC-021 |
| BR-SEC-003 | Least privilege and context separation | R1 | TC-SEC-005, TC-SEC-020, E2E-SC-31 |
| BR-SEC-004 | Clinical record access | R1 | TC-SEC-022, TC-SEC-023, TC-SEC-024 |
| BR-SEC-005 | Break-glass access | R1 | TC-DB-031, TC-SEC-030, TC-SEC-031, TC-SEC-093, TC-NJ-018, E2E-SC-35 |
| BR-SEC-006 | Immediate revocation | R1 | TC-SEC-029 |
| BR-SEC-007 | Owner-visible data | R1 | TC-SEC-025 |
| BR-SEC-008 | Caregiver limits | R1 | TC-BR-053 |
| BR-SEC-009 | Conflict of interest | R1 | TC-SEC-027, E2E-SC-32 |
| BR-SEC-010 | Strong authentication for privileged roles | R1 | TC-API-046, TC-SEC-053, TC-SEC-054 |
| BR-SEC-011 | Segregation of duties | R1 | TC-BR-096, TC-BR-107, TC-BR-135, TC-SEC-028 |
| BR-SEC-012 | Opaque identifiers and no security by obscurity | R1 | TC-API-022, TC-API-050, TC-SEC-006 |
| BR-DAT-001 | Immutability of confirmed clinical records | R1 | TC-BR-063, TC-DB-020 |
| BR-DAT-002 | Audit trail | R1 | TC-BR-120, TC-SEC-090 |
| BR-DAT-003 | Price snapshot | R1 | TC-BR-043, TC-BR-121 |
| BR-DAT-004 | Provenance and verification status | R1 | TC-BR-122 |
| BR-DAT-005 | Deactivate, do not delete, referenced master data | R1 | TC-BR-123 |
| BR-DAT-006 | No lost updates | R1 | TC-DB-060, TC-API-012, TC-API-058, TC-CON-015 |
| BR-DAT-007 | Idempotent commands | R1 | TC-API-013, TC-CON-040, TC-CON-041, TC-CON-042, TC-CON-043, TC-CON-045 |
| BR-DAT-008 | Time handling | R1 | TC-BR-124, TC-DB-051, TC-API-017, TC-API-056, TC-NJ-015 |
| BR-DAT-009 | Retention and anonymisation | R1 | TC-BR-125, TC-DB-061 |
| BR-DAT-010 | Lawful processing and consent | R1 | TC-BR-126, TC-NJ-002 |
| BR-DAT-011 | Financial records are append-only | R1 | TC-BR-127, TC-DB-020 |
| BR-DAT-012 | One identity per person | R1 | TC-BR-128, TC-BR-129, TC-BR-136, TC-DB-027, E2E-SC-37 |
| BR-ORG-001 | Verification before public exposure | R1 | TC-BR-040 |
| BR-ORG-002 | Clinical services require verified capability | R1 | TC-BR-041, TC-BR-042, TC-NJ-020 |
| BR-ORG-003 | Per-branch policies with booking-time snapshot | R1 | TC-BR-043 |
| BR-ORG-004 | Branch closure wind-down | R1 | TC-BR-044, TC-BR-137, E2E-SC-30 |
| BR-ORG-005 | Suspended tenant behaviour | R1 | TC-BR-045, TC-BR-046 |
| BR-INV-001 | Non-negative stock | R1 | TC-BR-090, TC-BR-091, TC-DB-022, TC-CON-010, E2E-SC-03 |
| BR-INV-002 | Exactly-once stock movement per source line | R1 | TC-BR-099, TC-DB-021, TC-CON-011, TC-CON-054 |
| BR-INV-003 | Deduct on actual use | R1 | TC-BR-092 |
| BR-INV-004 | FEFO with justified override | R1 | TC-BR-093 |
| BR-INV-005 | Non-issuable batches | R1 | TC-BR-072, TC-BR-138 |
| BR-INV-006 | Unit conversion | R1 | TC-BR-085, TC-BR-094, TC-API-052 |
| BR-INV-007 | No automatic return of used items | R1 | TC-BR-095, TC-BR-099 |
| BR-INV-008 | Adjustment approval | R1 | TC-BR-096 |
| BR-INV-009 | In-transit stock | R1 | TC-BR-097, TC-BR-134 |
| BR-INV-010 | Append-only ledger | R1 | TC-DB-020 |
| BR-FIN-001 | Financial independence from clinical status | R1 | TC-BR-100, TC-ST-024 |
| BR-FIN-002 | Issued invoices are immutable | R1 | TC-BR-101, TC-BR-102 |
| BR-FIN-003 | Payment idempotency | R1 | TC-DB-023, TC-SEC-088, TC-CON-050, TC-CON-051, TC-CON-052, E2E-SC-25 |
| BR-FIN-004 | Allocation limits | R1 | TC-BR-103, TC-BR-104, TC-DB-029, TC-CON-012, TC-CON-055 |
| BR-FIN-005 | Refund limits and method | R1 | TC-BR-105, TC-CON-014, E2E-SC-26 |
| BR-FIN-006 | Refund approval | R1 | TC-BR-106, TC-BR-107, E2E-SC-26 |
| BR-FIN-007 | Deposit outcomes | R1 | TC-BR-017, TC-BR-018, TC-BR-108, TC-BR-119, TC-BR-133, TC-ST-001, TC-CON-022, E2E-R1-02 |
| BR-FIN-008 | Late payment after hold expiry | R1 | TC-CON-030, TC-CON-031, TC-CON-032, E2E-SC-24 |
| BR-FIN-009 | Merchant of record | R1 | TC-BR-109 |
| BR-FIN-010 | Quotation versioning and validity | R1 | TC-BR-110 |
| BR-FIN-011 | Charges beyond the accepted estimate | R1 | TC-BR-111 |
| BR-FIN-012 | Price used at service time | R1 | TC-BR-112, TC-BR-132, E2E-SC-33 |
| BR-FIN-013 | Package entitlements | R2 | AT only (G-01) |
| BR-FIN-014 | Cash shift integrity | R1 | TC-BR-113, TC-BR-114, TC-BR-118 |
| BR-FIN-015 | Tax and e-invoice obligations | R1 | TC-NJ-033 |
| BR-FIN-016 | Discount authority | R1 | TC-BR-115, TC-BR-116, TC-CON-013 |
| BR-MED-001 | Clinical acts require a qualified veterinarian | R1 | TC-BR-060, TC-BR-061, TC-BR-062 |
| BR-MED-002 | Finalized records are amended by addendum only | R1 | TC-BR-063 |
| BR-MED-003 | Drafts must be finalized | R1 | TC-BR-064, TC-BR-065, TC-ST-032 |
| BR-MED-004 | Diagnosis status semantics | R1 | TC-BR-066, TC-BR-067, TC-DB-028 |
| BR-MED-005 | No automated clinical decisions | R1 | TC-BR-068 |
| BR-MED-006 | Allergy and alert acknowledgement | R1 | TC-BR-069 |
| BR-MED-007 | Deceased pets | R1 | TC-BR-070, TC-ST-044 |
| BR-MED-008 | Owner approval for added charges | R1 | TC-BR-071, TC-BR-111 |
| BR-VAC-001 | Only valid batches may be administered | R1 | TC-BR-072, TC-BR-073 |
| BR-VAC-002 | Same-visit eligibility decision | R1 | TC-BR-074, TC-BR-075, E2E-SC-02 |
| BR-VAC-003 | Protocols are clinic-defined and approved | R1 | TC-BR-076 |
| BR-VAC-004 | Unverified records | R1 | TC-BR-077 |
| BR-VAC-005 | Multi-dose vial window | R1 | TC-BR-078, TC-CON-017 |
| BR-VAC-006 | Recall handling | R1 | TC-BR-079, TC-CON-025, E2E-SC-04 |
| BR-VAC-007 | Due-date status | R1 | TC-BR-080, TC-BR-081, TC-API-056, TC-NJ-014 |
| BR-VAC-008 | Rabies vaccination traceability | R1 | TC-BR-082 |
| BR-RX-001 | Issued prescriptions are immutable | R1 | TC-BR-083 |
| BR-RX-002 | Dispensed quantity limit | R1 | TC-BR-084, TC-BR-085, E2E-SC-27 |
| BR-RX-003 | Single stock deduction per dispense line | R1 | TC-CON-011 |
| BR-RX-004 | Prescription-only items | R1 | TC-BR-086 |
| BR-RX-005 | Prescription validity | R1 | TC-BR-087 |
| BR-LAB-001 | Release requires verification | R2/R3 | AT only (G-01) |
| BR-LAB-002 | Sample rejection handling | R2/R3 | AT only (G-01) |
| BR-LAB-003 | Correction after release | R2/R3 | AT only (G-01) |
| BR-LAB-004 | Flagging uses a range snapshot | R2/R3 | AT only (G-01) |
| BR-LAB-005 | Reference ranges are clinic-defined | R2/R3 | AT only (G-01) |
| BR-LAB-006 | Critical value acknowledgement | R2/R3 | AT only (G-01) |
| BR-LAB-007 | Sample sharing compatibility | R2/R3 | AT only (G-01) |
| BR-SUR-001 | Conditions to confirm the schedule | R2/R3 | AT only (G-01) |
| BR-SUR-002 | Readiness gate at start | R2/R3 | AT only (G-01) |
| BR-SUR-003 | Consent bound to plan version | R2/R3 | AT only (G-01) |
| BR-SUR-004 | Consent withdrawal | R2/R3 | AT only (G-01) |
| BR-SUR-005 | End of surgery ≠ discharge | R2/R3 | AT only (G-01) |
| BR-SUR-006 | Intra-operative changes | R2/R3 | AT only (G-01) |
| BR-SUR-007 | Cost variance disclosure | R2/R3 | AT only (G-01) |
| BR-SUR-008 | Team composition | R2/R3 | AT only (G-01) |
| BR-SUR-009 | Death or serious adverse event | R2/R3 | AT only (G-01) |
| BR-SUR-010 | Monitoring frequency is clinic-defined | R2/R3 | AT only (G-01) |
| BR-PET-001 | Single primary owner | R1 | TC-BR-050 |
| BR-PET-002 | Ownership transfer | R1 | TC-BR-051, TC-BR-052, TC-SEC-041, E2E-SC-28, E2E-R1-05 |
| BR-PET-003 | Caregiver delegation | R1 | TC-BR-053, TC-SEC-040, TC-NJ-019 |
| BR-PET-004 | Microchip uniqueness | R1 | TC-BR-054, TC-BR-055, TC-DB-026 |
| BR-PET-005 | Cross-organization sharing by owner consent | R2 | AT only (G-01) |
| BR-PET-006 | Organization customer files are separate | R1 | TC-BR-056, TC-SEC-003 |
| BR-PET-007 | Valid weight for weight-based pricing | R1 | TC-BR-057 |
| BR-GRM-001 | Assessment before grooming | R2/R3 | AT only (G-01) |
| BR-GRM-002 | Owner approval for add-ons and surcharges | R2/R3 | AT only (G-01) |
| BR-GRM-003 | Declined add-on | R2/R3 | AT only (G-01) |
| BR-GRM-004 | Health concerns and sedation | R2/R3 | AT only (G-01) |
| BR-GRM-005 | Photo privacy | R2/R3 | AT only (G-01) |
| BR-GRM-006 | Partial service charge | R2/R3 | AT only (G-01) |
| BR-GRM-007 | Authorised handover | R2/R3 | AT only (G-01) |
| BR-HTL-001 | No boarding overbooking | R2/R3 | AT only (G-01) |
| BR-HTL-002 | Pre-stay requirements | R2/R3 | AT only (G-01) |
| BR-HTL-003 | Kennel readiness | R2/R3 | AT only (G-01) |
| BR-HTL-004 | Belongings accountability | R2/R3 | AT only (G-01) |
| BR-HTL-005 | Medication during stay | R2/R3 | AT only (G-01) |
| BR-HTL-006 | Emergency care during stay | R2/R3 | AT only (G-01) |
| BR-HTL-007 | Extension subject to availability | R2/R3 | AT only (G-01) |
| BR-HTL-008 | Early and late departure charges | R2/R3 | AT only (G-01) |
| BR-HTL-009 | Overdue pick-up escalation | R2/R3 | AT only (G-01) |
| BR-HTL-010 | Charge unit and cut-off times | R2/R3 | AT only (G-01) |
| BR-HTL-011 | Isolation for suspected contagion | R2/R3 | AT only (G-01) |
| BR-SCH-001 | Capacity is never exceeded | R1 | TC-BR-001, TC-BR-002, TC-BR-003, TC-BR-004, TC-DB-025, TC-CON-001, TC-CON-003 |
| BR-SCH-002 | Staff double-assignment | R1 | TC-BR-005, TC-BR-006, TC-BR-007, TC-CON-004, TC-CON-053 |
| BR-SCH-003 | Bookable window | R1 | TC-BR-008, TC-BR-009, TC-BR-010, TC-BR-011, TC-API-054, TC-API-057 |
| BR-SCH-004 | Temporary hold expiry | R1 | TC-BR-012, TC-BR-013, TC-ST-011, TC-ST-070, TC-CON-006, TC-NJ-013 |
| BR-SCH-005 | Confirmation mode | R1 | TC-BR-014, TC-BR-015, TC-BR-016 |
| BR-SCH-006 | Cancellation consequences | R1 | TC-BR-017, TC-BR-018, TC-BR-130 |
| BR-SCH-007 | No-show | R1 | TC-BR-019, TC-BR-020, TC-BR-131, E2E-R1-02 |
| BR-SCH-008 | Prerequisites and sequencing | R1 | TC-BR-021, TC-BR-022 |
| BR-SCH-009 | A pet cannot be in two places | R1 | TC-BR-023, TC-BR-024, TC-CON-005, TC-CON-053 |
| BR-SCH-010 | Reschedule limits | R1 | TC-BR-025, TC-BR-026, TC-CON-016 |
| BR-SCH-011 | Walk-ins respect capacity | R1 | TC-BR-027, TC-BR-028 |
| BR-SCH-012 | Overruns are surfaced, not auto-resolved | R1 | TC-BR-029, E2E-SC-34 |
| BR-SCH-013 | No assignment to unavailable staff | R1 | TC-BR-030, E2E-SC-22 |
| BR-SCH-014 | Out-of-service resources | R1 | TC-BR-004, TC-BR-031 |

## 3. State machines

| SM | Name | Tests |
|---|---|---|
| SM-01 | Appointment | TC-ST-001, TC-ST-002, TC-ST-003, TC-ST-004, TC-ST-005, TC-ST-006, TC-ST-007, TC-ST-008, TC-ST-009, TC-ST-010, TC-ST-011, TC-ST-012, TC-ST-200 |
| SM-02 | AppointmentItem | TC-ST-013, TC-ST-200 |
| SM-03 | ServiceOrder | TC-ST-020, TC-ST-021, TC-ST-022, TC-ST-023, TC-ST-024, TC-ST-200 |
| SM-04 | ServiceOrderItem | TC-BR-075, TC-ST-030, TC-ST-031, TC-ST-032, TC-ST-033, TC-ST-200 |
| SM-05 | VaccinationPlan and PlannedDose | TC-ST-040, TC-ST-041, TC-ST-042, TC-ST-043, TC-ST-044, TC-ST-200 |
| SM-06 | Medical Encounter (Medical Record) | TC-ST-050, TC-ST-051, TC-ST-052, TC-ST-200 |
| SM-07 | Prescription | TC-ST-060, TC-ST-061, TC-ST-062, TC-ST-063, TC-ST-200 |
| SM-08 | LabOrder | AT only (R2/R3) |
| SM-09 | Laboratory Sample | AT only (R2/R3) |
| SM-10 | Laboratory Result | AT only (R2/R3) |
| SM-11 | GroomingRecord | AT only (R2/R3) |
| SM-12 | BoardingReservation | AT only (R2/R3) |
| SM-13 | BoardingStay | AT only (R2/R3) |
| SM-14 | ResourceReservation | TC-ST-070, TC-ST-071, TC-ST-200 |
| SM-15 | Kennel Operational Status | AT only (R2/R3) |
| SM-16 | SurgeryCase | AT only (R2/R3) |
| SM-17 | Quotation | TC-ST-080, TC-ST-081, TC-ST-200 |
| SM-18 | Invoice | TC-BR-102, TC-ST-090, TC-ST-091, TC-ST-092, TC-ST-093, TC-ST-200, TC-DB-024 |
| SM-19 | Payment | TC-ST-100, TC-ST-101, TC-ST-102, TC-ST-200, TC-CON-033 |
| SM-20 | Refund | TC-ST-110, TC-ST-111, TC-ST-112, TC-ST-200 |
| SM-21 | ConsentForm | AT only (R2/R3) |

## 4. Non-functional requirements

| NFR | Priority | Status | Tests / method |
|---|---|---|---|
| NFR-SEC-01 | MUST | PROPOSED | TC-SEC-050 |
| NFR-SEC-02 | MUST | PROPOSED | TC-SEC-053 |
| NFR-SEC-03 | MUST | PROPOSED | TC-SEC-001, TC-SEC-083 |
| NFR-SEC-04 | MUST | PROPOSED | TC-SEC-077 |
| NFR-SEC-05 | MUST | PROPOSED | TC-SEC-072 |
| NFR-SEC-06 | MUST | PROPOSED | TC-SEC-052, TC-SEC-061, TC-SEC-060 |
| NFR-SEC-07 | MUST | PROPOSED | TC-SEC-070, TC-SEC-071, TC-SEC-084, TC-SEC-086 |
| NFR-SEC-08 | MUST | PROPOSED | TC-SEC-076, TC-SEC-088 |
| NFR-SEC-09 | SHOULD | PROPOSED | TC-SEC-074 |
| NFR-SEC-10 | MUST | PROPOSED | TC-SEC-072, TC-SEC-073 |
| NFR-SEC-11 | MUST | PROPOSED | TC-SEC-078, TC-SEC-079, TC-SEC-080, TC-SEC-083 |
| NFR-SEC-12 | MUST | CONFIRMED | TC-SEC-056, TC-SEC-057 |
| NFR-PRV-01 | MUST | NEED VALIDATION | Review: personal-data inventory (SDS 03 §7) at release |
| NFR-PRV-02 | MUST | NEED VALIDATION | AT of FR-NOT-004 / FR-ADM-008 + TC-BR-126 |
| NFR-PRV-03 | MUST | NEED VALIDATION | Process test, deadline NEED VALIDATION (B-05) |
| NFR-PRV-04 | MUST | PROPOSED | Review: no cross-tenant analytics; TC-SEC-003 |
| NFR-PRV-05 | MUST | NEED VALIDATION | TC-NFR-048 |
| NFR-PRV-06 | MUST | PROPOSED | TC-SEC-004, TC-SEC-075, TC-SEC-084 |
| NFR-PERF-01 | MUST | CONFIRMED | TC-NFR-001 |
| NFR-PERF-02 | MUST | CONFIRMED | TC-NFR-002 |
| NFR-PERF-03 | SHOULD | PROPOSED | TC-NFR-003 |
| NFR-PERF-04 | SHOULD | PROPOSED | TC-API-020, TC-NFR-004 |
| NFR-PERF-05 | SHOULD | PROPOSED | TC-NJ-009 |
| NFR-SCAL-01 | SHOULD | PROPOSED | TC-NFR-005 |
| NFR-SCAL-02 | MUST | PROPOSED | TC-NFR-026 |
| NFR-SCAL-03 | MUST | PROPOSED | Review (files in object storage) |
| NFR-AVL-01 | MUST | CONFIRMED | TC-NFR-046 |
| NFR-AVL-02 | SHOULD | PROPOSED | TC-NFR-047 |
| NFR-AVL-03 | MUST | PROPOSED | TC-NJ-032 |
| NFR-REL-01 | MUST | PROPOSED | TC-CON-044, TC-NJ-035 |
| NFR-REL-02 | MUST | PROPOSED | TC-CON-021, TC-NJ-030, TC-NJ-031 |
| NFR-REL-03 | MUST | PROPOSED | TC-NJ-010, TC-NJ-011, TC-NJ-012 |
| NFR-USA-01 | SHOULD | NEED VALIDATION | Frontend (usability test) |
| NFR-USA-02 | MUST | PROPOSED | TC-API-018; Frontend (UI strings); backend: TC-API-018 |
| NFR-USA-03 | MUST | PROPOSED | Frontend |
| NFR-USA-04 | SHOULD | PROPOSED | Frontend; backend: TC-API-010 |
| NFR-ACC-01 | SHOULD | PROPOSED | Frontend |
| NFR-MNT-01 | SHOULD | PROPOSED | TC-NFR-023 |
| NFR-MNT-02 | MUST | PROPOSED | Review |
| NFR-MNT-03 | MUST | PROPOSED | TC-NFR-024 |
| NFR-MNT-04 | SHOULD | PROPOSED | TC-API-001, TC-API-002 |
| NFR-INT-01 | SHOULD | PROPOSED | TC-NJ-033 |
| NFR-INT-02 | MUST | PROPOSED | TC-API-053, TC-SEC-085, TC-NFR-025 |
| NFR-INT-03 | COULD | PROPOSED | COULD, not tested |
| NFR-DI-01 | MUST | PROPOSED | TC-CON-010, TC-CON-020 |
| NFR-DI-02 | MUST | PROPOSED | TC-BR-117, TC-DB-029, TC-API-051 |
| NFR-DI-03 | SHOULD | PROPOSED | TC-NJ-017 |
| NFR-CON-01 | MUST | PROPOSED | TC-CON-001, TC-CON-002, E2E-SC-21 |
| NFR-CON-02 | MUST | PROPOSED | TC-API-012, TC-CON-015 |
| NFR-CON-03 | MUST | PROPOSED | TC-CON-012, TC-CON-013 |
| NFR-AUD-01 | MUST | PROPOSED | TC-BR-120, TC-DB-020, TC-DB-040, TC-DB-041 |
| NFR-AUD-02 | MUST | NEED VALIDATION | Policy, NEED VALIDATION (OQ-10) |
| NFR-AUD-03 | SHOULD | PROPOSED | TC-DB-042, TC-SEC-091, TC-NFR-007 |
| NFR-OBS-01 | MUST | PROPOSED | TC-API-014, TC-SEC-073, TC-NFR-020 |
| NFR-OBS-02 | MUST | PROPOSED | TC-NJ-023, TC-NFR-021 |
| NFR-OBS-03 | SHOULD | PROPOSED | TC-NFR-022 |
| NFR-BKP-01 | MUST | CONFIRMED | TC-NFR-040, TC-NFR-043 |
| NFR-BKP-02 | MUST | CONFIRMED | TC-NFR-041 |
| NFR-DR-01 | SHOULD | CONFIRMED | TC-NFR-042 |
| NFR-DR-02 | SHOULD | PROPOSED | R2 |
| NFR-LOC-01 | MUST | PROPOSED | TC-API-018; TC-API-018; UI in frontend |
| NFR-LOC-02 | MUST | PROPOSED | TC-API-017; TC-API-017; display in frontend |
| NFR-LOC-03 | MUST | NEED VALIDATION | Reference data source NEED VALIDATION (OQ-11) |
| NFR-LOC-04 | MUST | PROPOSED | TC-DB-050, TC-API-053 |

## 5. Scenarios

| SC | Title | R1 gate (AC-REL-02) | Tests |
|---|---|---|---|
| SC-01 | Exam, vaccination and grooming booked together | Yes | E2E-SC-01 |
| SC-02 | Pet not eligible for vaccination after screening | Yes | E2E-SC-02 |
| SC-03 | Vaccine out of stock when the pet arrives | Yes | E2E-SC-03 |
| SC-04 | Vaccine batch recalled after use | Yes | E2E-SC-04 |
| SC-05 | Vet orders several lab tests | No | Later release |
| SC-06 | One sample serves several tests | No | Later release |
| SC-07 | Invalid sample | No | Later release |
| SC-08 | Released lab result needs correction | No | Later release |
| SC-09 | Lab result leads to a surgery indication | No | Later release |
| SC-10 | Owner declines the surgery quotation | No | Later release |
| SC-11 | Owner withdraws consent before surgery | No | Later release |
| SC-12 | Surgery postponed after the deposit | No | Later release |
| SC-13 | Extra drugs and supplies beyond the quotation | No | Later release |
| SC-14 | Pet needs continued care after surgery | No | Later release |
| SC-15 | Complication or death | No | Later release |
| SC-16 | Boarded pet shows signs of illness | No | Later release |
| SC-17 | Extension when the kennel is booked by someone else | No | Later release |
| SC-18 | Owner does not pick up the pet | No | Later release |
| SC-19 | Incident during grooming | No | Later release |
| SC-20 | Owner refuses a spa surcharge | No | Later release |
| SC-21 | Two people book the same slot | Yes | TC-CON-001, E2E-SC-21 |
| SC-22 | Staff member suddenly absent | Yes | E2E-SC-22 |
| SC-23 | Reserved equipment breaks down | No | Later release |
| SC-24 | Online payment succeeds after the hold expired | Yes | TC-CON-030, E2E-SC-24 |
| SC-25 | Payment callback received several times | Yes | TC-CON-050, E2E-SC-25 |
| SC-26 | Partial refund after some services were performed | Yes | E2E-SC-26 |
| SC-27 | Prescription dispensed partially | Yes | E2E-SC-27, E2E-R1-04 |
| SC-28 | Pet ownership transfer | Yes | TC-SEC-041, E2E-SC-28 |
| SC-29 | Revoking record sharing | No | Later release |
| SC-30 | Branch closes with future appointments and unused packages | Yes | E2E-SC-30 |
| SC-31 | (additional) Vet working in two independent organizations | Yes | TC-SEC-005, E2E-SC-31 |
| SC-32 | (additional) Staff member applies a discount to their own pet's invoice | Yes | TC-SEC-027, E2E-SC-32 |
| SC-33 | (additional) Price list changes between booking and visit | Yes | E2E-SC-33 |
| SC-34 | (additional) Late arrival causes a chain of delays | Yes | E2E-SC-34 |
| SC-35 | (additional) Platform support troubleshoots clinic data | Yes | E2E-SC-35 |
| SC-36 | (additional) Emergency walk-in needing urgent surgery; owner unreachable for a change | No | Later release |
| SC-37 | (additional) Walk-in pet later claimed by an owner who already created the same pet | Yes | E2E-SC-37 |

## 6. Security suites

| Suite | Tests |
|---|---|
| TS-01 | TC-SEC-001, TC-SEC-002, TC-SEC-003, TC-SEC-004, TC-SEC-005, TC-SEC-006, TC-SEC-007, TC-SEC-008 |
| TS-02 | TC-SEC-020, TC-SEC-021, TC-SEC-022, TC-SEC-023, TC-SEC-024, TC-SEC-025, TC-SEC-027, TC-SEC-028, TC-SEC-029, TC-SEC-030, TC-SEC-031 |
| TS-03 | TC-SEC-040, TC-SEC-041 |
| TS-04 | TC-CON-001, TC-CON-002, TC-CON-003, TC-CON-004, TC-CON-005, TC-CON-006, TC-CON-010, TC-CON-011, TC-CON-012, TC-CON-013, TC-CON-014, TC-CON-015, TC-CON-016, TC-CON-017, TC-CON-020, TC-CON-021, TC-CON-022, TC-CON-023, TC-CON-024, TC-CON-025, TC-CON-030, TC-CON-031, TC-CON-032, TC-CON-033, TC-CON-034, TC-CON-040, TC-CON-041, TC-CON-042, TC-CON-043, TC-CON-044, TC-CON-045, TC-CON-046, TC-CON-050, TC-CON-051, TC-CON-052, TC-CON-053, TC-CON-054, TC-CON-055 |
| TS-05 | TC-SEC-090, TC-SEC-091, TC-SEC-093 |

## 6a. Threats (SRS 17)

| THR | Threat | Tests |
|---|---|---|
| THR-01 | Broken access control | TC-SEC-020 |
| THR-02 | IDOR | TC-SEC-001 |
| THR-03 | Cross-tenant data leakage | TC-SEC-001, TC-SEC-003 |
| THR-04 | Unauthorized medical record access or modification | TC-SEC-022 |
| THR-05 | Privilege escalation | TC-SEC-081, TC-SEC-082 |
| THR-06 | Payment manipulation | TC-SEC-076 |
| THR-07 | File upload vulnerabilities | TC-SEC-070 |
| THR-08 | QR code data exposure | TC-SEC-074 |
| THR-09 | Race conditions and double booking | TC-CON-001 |
| THR-10 | Lost updates | TC-CON-015 |
| THR-11 | Double payment or double deduction | TC-CON-040, TC-CON-050 |
| THR-12 | Account takeover and SMS pumping | TC-SEC-051, TC-SEC-061 |
| THR-13 | Insider misuse by platform staff | TC-SEC-030 |
| THR-14 | Data leakage through notifications | TC-SEC-075 |
| THR-15 | Exposure through exports | TC-SEC-054, TC-SEC-085 |

## 7. Functional requirements

`AT` = acceptance tests `AT-<FR>.AC1..ACn` from the SRS ACs. Test priority per [STD §3](../STD.md#3-acceptance-tests-derived-from-the-rtm).

| FR | Title | SRS priority | Release | AT | Test priority | Explicit tests |
|---|---|---|---|---|---|---|
| FR-ADM-001 | Manage tenant lifecycle | MUST | R1 | AT-FR-ADM-001.AC1 | P2 | – |
| FR-ADM-002 | Manage platform reference data | MUST | R1 | AT-FR-ADM-002.AC1 | P2 | – |
| FR-ADM-003 | Record and query the audit log | MUST | R1 | AT-FR-ADM-003.AC1 | P2 | TC-SEC-091 |
| FR-ADM-004 | Break-glass support access | MUST | R1 | AT-FR-ADM-004.AC1..AC2 | P2 | TC-SEC-030 |
| FR-ADM-005 | Platform and tenant configuration | SHOULD | R1 | AT-FR-ADM-005.AC1 | P3 | – |
| FR-ADM-006 | Detect anomalous activity | SHOULD | R2 | AT-FR-ADM-006.AC1 | – | – |
| FR-ADM-007 | Tenant data export and offboarding | SHOULD | R2 | AT-FR-ADM-007.AC1 | – | – |
| FR-ADM-008 | Handle data subject requests | MUST | R1 | AT-FR-ADM-008.AC1 | P2 | – |
| FR-APT-001 | Search branches and services | SHOULD | R1 | AT-FR-APT-001.AC1 | P3 | TC-BR-040 |
| FR-APT-002 | Query availability for a set of services | MUST | R1 | AT-FR-APT-002.AC1..AC2 | P1 | E2E-SC-01 |
| FR-APT-003 | Create multi-service appointment | MUST | R1 | AT-FR-APT-003.AC1..AC2 | P1 | TC-ST-001, TC-API-055, E2E-SC-01 |
| FR-APT-004 | Hold slots temporarily | MUST | R1 | AT-FR-APT-004.AC1 | P1 | TC-ST-002 |
| FR-APT-005 | Confirm or reject appointment | MUST | R1 | AT-FR-APT-005.AC1 | P1 | TC-ST-004, TC-ST-005 |
| FR-APT-006 | Reschedule appointment | MUST | R1 | AT-FR-APT-006.AC1 | P1 | TC-ST-007, TC-ST-008, TC-CON-024 |
| FR-APT-007 | Cancel appointment | MUST | R1 | AT-FR-APT-007.AC1 | P1 | TC-BR-130, TC-ST-012 |
| FR-APT-008 | Register walk-in visit | MUST | R1 | AT-FR-APT-008.AC1 | P1 | TC-ST-020 |
| FR-APT-009 | Check in and open service order | MUST | R1 | AT-FR-APT-009.AC1 | P1 | TC-ST-009, TC-CON-023, E2E-SC-01 |
| FR-APT-010 | Manage visit queue | MUST | R1 | AT-FR-APT-010.AC1 | P1 | – |
| FR-APT-011 | Assign staff and resources to items | MUST | R1 | AT-FR-APT-011.AC1 | P1 | – |
| FR-APT-012 | Add, change or remove items during a visit | MUST | R1 | AT-FR-APT-012.AC1 | P1 | TC-BR-071, TC-ST-013 |
| FR-APT-013 | Track item progress | MUST | R1 | AT-FR-APT-013.AC1..AC2 | P1 | TC-ST-030 |
| FR-APT-014 | Mark no-show | MUST | R1 | AT-FR-APT-014.AC1 | P1 | TC-BR-131, E2E-R1-02 |
| FR-APT-015 | Handle overrun and delay | SHOULD | R1 | AT-FR-APT-015.AC1 | P3 | TC-BR-029 |
| FR-APT-016 | Complete and close service order | MUST | R1 | AT-FR-APT-016.AC1 | P1 | TC-ST-022 |
| FR-APT-017 | Group booking for several pets | COULD | R2 | AT-FR-APT-017.AC1 | – | – |
| FR-APT-018 | Staff day schedule | MUST | R1 | AT-FR-APT-018.AC1 | P1 | – |
| FR-AUTH-001 | Register user account | MUST | R1 | AT-FR-AUTH-001.AC1..AC3 | P1 | – |
| FR-AUTH-002 | Verify contact channel | MUST | R1 | AT-FR-AUTH-002.AC1..AC2 | P1 | TC-BR-128, TC-SEC-052 |
| FR-AUTH-003 | Sign in with credentials | MUST | R1 | AT-FR-AUTH-003.AC1..AC3 | P1 | TC-API-040, TC-SEC-051 |
| FR-AUTH-004 | Sign in with OAuth provider | SHOULD | R1 | AT-FR-AUTH-004.AC1 | P3 | TC-API-047 |
| FR-AUTH-005 | Recover password | MUST | R1 | AT-FR-AUTH-005.AC1..AC2 | P1 | TC-SEC-058 |
| FR-AUTH-006 | Two-factor authentication | MUST | R1 | AT-FR-AUTH-006.AC1 | P1 | TC-API-041, TC-SEC-055 |
| FR-AUTH-007 | Manage sessions | SHOULD | R1 | AT-FR-AUTH-007.AC1 | P3 | – |
| FR-AUTH-008 | Provide role templates and permission catalogue | MUST | R1 | AT-FR-AUTH-008.AC1 | P1 | – |
| FR-AUTH-009 | Assign scoped roles to a membership | MUST | R1 | AT-FR-AUTH-009.AC1..AC2 | P1 | TC-DB-063, TC-SEC-081 |
| FR-AUTH-010 | Enforce tenant-, branch- and object-level authorization | MUST | R1 | AT-FR-AUTH-010.AC1..AC3 | P1 | TC-SEC-020 |
| FR-AUTH-011 | Revoke access immediately | MUST | R1 | AT-FR-AUTH-011.AC1..AC2 | P1 | TC-SEC-029 |
| FR-AUTH-012 | Switch active organization/branch context | MUST | R1 | AT-FR-AUTH-012.AC1 | P1 | TC-API-045 |
| FR-AUTH-013 | Custom organization roles | COULD | R2 | AT-FR-AUTH-013.AC1 | – | – |
| FR-CX-001 | Rate and review a completed visit | SHOULD | R2 | AT-FR-CX-001.AC1 | – | – |
| FR-CX-002 | Respond to and moderate reviews | SHOULD | R2 | AT-FR-CX-002.AC1 | – | – |
| FR-CX-003 | Handle complaints | SHOULD | R2 | AT-FR-CX-003.AC1 | – | – |
| FR-CX-004 | Favourite branches | COULD | R2 | AT-FR-CX-004.AC1 | – | – |
| FR-CX-005 | Loyalty points | COULD | R4 | AT-FR-CX-005.AC1 | – | – |
| FR-CX-006 | Membership tiers | WONT | R4 | AT-FR-CX-006.AC1 | – | – |
| FR-GRM-001 | Pre-grooming assessment | MUST | R2 | AT-FR-GRM-001.AC1 | – | – |
| FR-GRM-002 | Confirm final price after assessment | MUST | R2 | AT-FR-GRM-002.AC1 | – | – |
| FR-GRM-003 | Grooming checklist | SHOULD | R2 | AT-FR-GRM-003.AC1 | – | – |
| FR-GRM-004 | Propose add-on or surcharge | MUST | R2 | AT-FR-GRM-004.AC1..AC2 | – | – |
| FR-GRM-005 | Record completion with photos | MUST | R2 | AT-FR-GRM-005.AC1 | – | – |
| FR-GRM-006 | Record incident and escalate to a vet | MUST | R2 | AT-FR-GRM-006.AC1 | – | – |
| FR-GRM-007 | Stop service for non-cooperation | MUST | R2 | AT-FR-GRM-007.AC1 | – | – |
| FR-GRM-008 | Hand over the pet to the owner | MUST | R2 | AT-FR-GRM-008.AC1 | – | – |
| FR-GRM-009 | Grooming history and preferences | SHOULD | R2 | AT-FR-GRM-009.AC1 | – | – |
| FR-HTL-001 | Manage kennel types and kennels | MUST | R2 | AT-FR-HTL-001.AC1 | – | – |
| FR-HTL-002 | Check availability over a date range | MUST | R2 | AT-FR-HTL-002.AC1 | – | – |
| FR-HTL-003 | Create boarding reservation | MUST | R2 | AT-FR-HTL-003.AC1 | – | – |
| FR-HTL-004 | Check pre-stay eligibility | MUST | R2 | AT-FR-HTL-004.AC1 | – | – |
| FR-HTL-005 | Check in for boarding | MUST | R2 | AT-FR-HTL-005.AC1..AC2 | – | – |
| FR-HTL-006 | Care plan and daily care log | MUST | R2 | AT-FR-HTL-006.AC1 | – | – |
| FR-HTL-007 | Send owner updates | SHOULD | R2 | AT-FR-HTL-007.AC1 | – | – |
| FR-HTL-008 | Escalate a health concern during a stay | MUST | R2 | AT-FR-HTL-008.AC1 | – | – |
| FR-HTL-009 | Change kennel during a stay | MUST | R2 | AT-FR-HTL-009.AC1 | – | – |
| FR-HTL-010 | Extend a stay | MUST | R2 | AT-FR-HTL-010.AC1 | – | – |
| FR-HTL-011 | Handle early or late check-in and check-out | SHOULD | R2 | AT-FR-HTL-011.AC1 | – | – |
| FR-HTL-012 | Check out from boarding | MUST | R2 | AT-FR-HTL-012.AC1 | – | – |
| FR-HTL-013 | Handle overdue pick-up (unclaimed pet) | MUST | R2 | AT-FR-HTL-013.AC1 | – | – |
| FR-HTL-014 | Manage kennel housekeeping status | MUST | R2 | AT-FR-HTL-014.AC1 | – | – |
| FR-INV-001 | Manage item catalogue | MUST | R1 | AT-FR-INV-001.AC1 | P1 | – |
| FR-INV-002 | Manage warehouses | MUST | R1 | AT-FR-INV-002.AC1 | P1 | – |
| FR-INV-003 | Manage suppliers | SHOULD | R1 | AT-FR-INV-003.AC1 | P3 | – |
| FR-INV-004 | Receive goods | MUST | R1 | AT-FR-INV-004.AC1 | P1 | TC-BR-094 |
| FR-INV-005 | Consume stock from a source document | MUST | R1 | AT-FR-INV-005.AC1..AC2 | P1 | – |
| FR-INV-006 | Reserve stock for planned services | SHOULD | R1 | AT-FR-INV-006.AC1 | P3 | – |
| FR-INV-007 | Transfer stock between warehouses | SHOULD | R1 | AT-FR-INV-007.AC1 | P3 | TC-BR-097, TC-BR-134 |
| FR-INV-008 | Stock count and adjustment | MUST | R1 | AT-FR-INV-008.AC1 | P1 | TC-BR-096 |
| FR-INV-009 | Record wastage and write-off | MUST | R1 | AT-FR-INV-009.AC1 | P1 | – |
| FR-INV-010 | Suggest batch by FEFO | MUST | R1 | AT-FR-INV-010.AC1 | P1 | TC-BR-093, TC-BR-138 |
| FR-INV-011 | Low-stock and expiry alerts | MUST | R1 | AT-FR-INV-011.AC1 | P1 | TC-NJ-016 |
| FR-INV-012 | Quarantine or recall a batch | MUST | R1 | AT-FR-INV-012.AC1 | P1 | – |
| FR-INV-013 | Trace batch usage | MUST | R1 | AT-FR-INV-013.AC1 | P1 | – |
| FR-INV-014 | Return to supplier | COULD | R2 | AT-FR-INV-014.AC1 | – | – |
| FR-INV-015 | Return unused items to stock (reversal) | MUST | R1 | AT-FR-INV-015.AC1 | P1 | TC-BR-099 |
| FR-LAB-001 | Manage test catalogue, parameters and reference ranges | MUST | R2 | AT-FR-LAB-001.AC1 | – | – |
| FR-LAB-002 | Create laboratory order | MUST | R2 | AT-FR-LAB-002.AC1 | – | – |
| FR-LAB-003 | Collect and label samples | MUST | R2 | AT-FR-LAB-003.AC1 | – | – |
| FR-LAB-004 | Receive, accept or reject a sample | MUST | R2 | AT-FR-LAB-004.AC1 | – | – |
| FR-LAB-005 | Enter results | MUST | R2 | AT-FR-LAB-005.AC1 | – | – |
| FR-LAB-006 | Repeat a test | SHOULD | R2 | AT-FR-LAB-006.AC1 | – | – |
| FR-LAB-007 | Verify and release results | MUST | R2 | AT-FR-LAB-007.AC1 | – | – |
| FR-LAB-008 | Correct a released result | MUST | R2 | AT-FR-LAB-008.AC1 | – | – |
| FR-LAB-009 | Record external laboratory results | MUST | R2 | AT-FR-LAB-009.AC1 | – | – |
| FR-LAB-010 | Compare results over time | COULD | R4 | AT-FR-LAB-010.AC1 | – | – |
| FR-LAB-011 | Produce lab report | SHOULD | R2 | AT-FR-LAB-011.AC1 | – | – |
| FR-LAB-012 | Cancel lab order or items | MUST | R2 | AT-FR-LAB-012.AC1 | – | – |
| FR-MED-001 | Intake and triage | MUST | R1 | AT-FR-MED-001.AC1 | P1 | – |
| FR-MED-002 | Open medical encounter | MUST | R1 | AT-FR-MED-002.AC1 | P1 | TC-ST-050 |
| FR-MED-003 | Record SOAP clinical notes | MUST | R1 | AT-FR-MED-003.AC1 | P1 | – |
| FR-MED-004 | Record diagnoses | MUST | R1 | AT-FR-MED-004.AC1 | P1 | – |
| FR-MED-005 | Record procedures and outpatient treatments | MUST | R1 | AT-FR-MED-005.AC1 | P1 | – |
| FR-MED-006 | Manage treatment episodes | SHOULD | R1 | AT-FR-MED-006.AC1 | P3 | TC-DB-062 |
| FR-MED-007 | Schedule follow-up | MUST | R1 | AT-FR-MED-007.AC1 | P1 | – |
| FR-MED-008 | Refer or transfer the patient | SHOULD | R1 | AT-FR-MED-008.AC1 | P3 | – |
| FR-MED-009 | Manage medical documents and images | MUST | R1 | AT-FR-MED-009.AC1 | P1 | – |
| FR-MED-010 | Finalize encounter | MUST | R1 | AT-FR-MED-010.AC1 | P1 | TC-BR-060, TC-ST-051 |
| FR-MED-011 | Amend a finalized record (addendum) | MUST | R1 | AT-FR-MED-011.AC1 | P1 | – |
| FR-MED-012 | View clinical history | MUST | R1 | AT-FR-MED-012.AC1 | P1 | – |
| FR-MED-013 | Record death or euthanasia clinically | MUST | R1 | AT-FR-MED-013.AC1 | P1 | – |
| FR-NOT-001 | Send event notifications | MUST | R1 | AT-FR-NOT-001.AC1..AC2 | P2 | TC-NJ-001 |
| FR-NOT-002 | Schedule reminders | MUST | R1 | AT-FR-NOT-002.AC1 | P2 | TC-NJ-014 |
| FR-NOT-003 | Manage templates | SHOULD | R1 | AT-FR-NOT-003.AC1 | P3 | TC-NJ-008 |
| FR-NOT-004 | Manage notification preferences and consent | MUST | R1 | AT-FR-NOT-004.AC1 | P2 | TC-BR-126, TC-NJ-002 |
| FR-NOT-005 | Track delivery and retry | SHOULD | R1 | AT-FR-NOT-005.AC1 | P3 | TC-NJ-003, TC-NJ-004 |
| FR-NOT-006 | In-app notification centre | MUST | R1 | AT-FR-NOT-006.AC1 | P2 | TC-NJ-005 |
| FR-NOT-007 | Staff operational alerts | MUST | R1 | AT-FR-NOT-007.AC1 | P2 | TC-NJ-006 |
| FR-ORG-001 | Register organization | MUST | R1 | AT-FR-ORG-001.AC1 | P2 | E2E-R1-03 |
| FR-ORG-002 | Verify organization | MUST | R1 | AT-FR-ORG-002.AC1 | P2 | E2E-R1-03 |
| FR-ORG-003 | Manage branches | MUST | R1 | AT-FR-ORG-003.AC1 | P2 | – |
| FR-ORG-004 | Manage operating hours and closures | MUST | R1 | AT-FR-ORG-004.AC1 | P2 | TC-BR-011 |
| FR-ORG-005 | Configure booking policy | MUST | R1 | AT-FR-ORG-005.AC1 | P2 | – |
| FR-ORG-006 | Configure cancellation and no-show policy | MUST | R1 | AT-FR-ORG-006.AC1 | P2 | – |
| FR-ORG-007 | Configure deposit policy | SHOULD | R1 | AT-FR-ORG-007.AC1 | P3 | – |
| FR-ORG-008 | Configure boarding policy | MUST | R2 | AT-FR-ORG-008.AC1 | – | – |
| FR-ORG-009 | Manage organization and branch operational status | MUST | R1 | AT-FR-ORG-009.AC1..AC2 | P2 | TC-BR-044, TC-BR-137 |
| FR-ORG-010 | Publish branch public profile | SHOULD | R1 | AT-FR-ORG-010.AC1 | P3 | – |
| FR-PAY-001 | Create quotation | MUST | R1 | AT-FR-PAY-001.AC1 | P1 | TC-ST-080 |
| FR-PAY-002 | Accept or decline quotation | MUST | R1 | AT-FR-PAY-002.AC1 | P1 | TC-BR-110 |
| FR-PAY-003 | Generate invoice | MUST | R1 | AT-FR-PAY-003.AC1..AC2 | P1 | TC-ST-090, E2E-SC-01, E2E-R1-04 |
| FR-PAY-004 | Apply discounts and entitlements | SHOULD | R1 | AT-FR-PAY-004.AC1 | P3 | TC-BR-115 |
| FR-PAY-005 | Record offline payment | MUST | R1 | AT-FR-PAY-005.AC1 | P1 | – |
| FR-PAY-006 | Pay online through a gateway | SHOULD | R1 | AT-FR-PAY-006.AC1 | P3 | TC-ST-100 |
| FR-PAY-007 | Process gateway callbacks idempotently | MUST | R1 | AT-FR-PAY-007.AC1..AC2 | P1 | – |
| FR-PAY-008 | Record and apply deposit | MUST | R1 | AT-FR-PAY-008.AC1 | P1 | TC-BR-119, TC-BR-133 |
| FR-PAY-009 | Accept multiple payments and methods per invoice | MUST | R1 | AT-FR-PAY-009.AC1 | P1 | TC-CON-055 |
| FR-PAY-010 | Process refund | MUST | R1 | AT-FR-PAY-010.AC1..AC2 | P1 | TC-ST-102, TC-ST-110 |
| FR-PAY-011 | Adjust or void an invoice | MUST | R1 | AT-FR-PAY-011.AC1 | P1 | TC-ST-092 |
| FR-PAY-012 | Close cash shift | SHOULD | R1 | AT-FR-PAY-012.AC1 | P3 | TC-BR-113, TC-BR-118 |
| FR-PAY-013 | Reconcile gateway transactions | SHOULD | R2 | AT-FR-PAY-013.AC1 | – | – |
| FR-PAY-014 | Issue payment receipt | MUST | R1 | AT-FR-PAY-014.AC1 | P1 | – |
| FR-PAY-015 | Integrate with an e-invoice provider | SHOULD | R2 | AT-FR-PAY-015.AC1 | – | – |
| FR-PAY-016 | Track customer balances | SHOULD | R1 | AT-FR-PAY-016.AC1 | P3 | TC-BR-135 |
| FR-PET-001 | Create pet profile (owner) | MUST | R1 | AT-FR-PET-001.AC1 | P2 | – |
| FR-PET-002 | Register walk-in customer and pet (staff) | MUST | R1 | AT-FR-PET-002.AC1..AC2 | P2 | TC-BR-136 |
| FR-PET-003 | Maintain organization customer file | MUST | R1 | AT-FR-PET-003.AC1 | P2 | – |
| FR-PET-004 | Record pet measurements | MUST | R1 | AT-FR-PET-004.AC1 | P2 | – |
| FR-PET-005 | Record allergies and alerts | MUST | R1 | AT-FR-PET-005.AC1 | P2 | – |
| FR-PET-006 | Record identifiers (microchip) | SHOULD | R1 | AT-FR-PET-006.AC1 | P3 | TC-BR-054 |
| FR-PET-007 | Manage authorized caregivers | SHOULD | R1 | AT-FR-PET-007.AC1..AC2 | P3 | TC-SEC-040 |
| FR-PET-008 | Transfer pet ownership | SHOULD | R1 | AT-FR-PET-008.AC1..AC2 | P3 | TC-BR-051, E2E-R1-05 |
| FR-PET-009 | Record pet death | MUST | R1 | AT-FR-PET-009.AC1 | P2 | TC-BR-070 |
| FR-PET-010 | Record owner-provided health history | SHOULD | R1 | AT-FR-PET-010.AC1 | P3 | – |
| FR-PET-011 | Grant and revoke cross-organization sharing | SHOULD | R2 | AT-FR-PET-011.AC1..AC2 | – | – |
| FR-PET-012 | Merge duplicate customers or pets within an organization | SHOULD | R1 | AT-FR-PET-012.AC1 | P3 | TC-BR-129, E2E-SC-37 |
| FR-PET-013 | View pet health timeline (owner portal) | MUST | R1 | AT-FR-PET-013.AC1 | P2 | – |
| FR-PET-014 | QR pet passport | COULD | R4 | AT-FR-PET-014.AC1 | – | – |
| FR-RES-001 | Manage resources | MUST | R1 | AT-FR-RES-001.AC1 | P2 | – |
| FR-RES-002 | Define resource requirements per service | MUST | R1 | AT-FR-RES-002.AC1 | P2 | – |
| FR-RES-003 | Reserve resource capacity for an interval | MUST | R1 | AT-FR-RES-003.AC1..AC2 | P2 | TC-BR-001 |
| FR-RES-004 | Manage resource operational status | MUST | R1 | AT-FR-RES-004.AC1 | P2 | TC-BR-031 |
| FR-RES-005 | View resource calendar and occupancy | SHOULD | R1 | AT-FR-RES-005.AC1 | P3 | – |
| FR-RPT-001 | Revenue and collections report | MUST | R1 | AT-FR-RPT-001.AC1 | P2 | – |
| FR-RPT-002 | Appointment statistics | MUST | R1 | AT-FR-RPT-002.AC1 | P2 | – |
| FR-RPT-003 | Clinical and service activity statistics | SHOULD | R1 | AT-FR-RPT-003.AC1 | P3 | – |
| FR-RPT-004 | Boarding occupancy report | SHOULD | R2 | AT-FR-RPT-004.AC1 | – | – |
| FR-RPT-005 | Inventory movement, valuation and wastage report | MUST | R1 | AT-FR-RPT-005.AC1 | P2 | – |
| FR-RPT-006 | Staff workload report | SHOULD | R1 | AT-FR-RPT-006.AC1 | P3 | – |
| FR-RPT-007 | Export reports | SHOULD | R1 | AT-FR-RPT-007.AC1 | P3 | – |
| FR-RPT-008 | Organization-level dashboard | SHOULD | R1 | AT-FR-RPT-008.AC1 | P3 | – |
| FR-RX-001 | Create prescription | MUST | R1 | AT-FR-RX-001.AC1 | P1 | – |
| FR-RX-002 | Warn about recorded allergies | SHOULD | R1 | AT-FR-RX-002.AC1 | P3 | TC-BR-069 |
| FR-RX-003 | Issue, cancel and replace prescription | MUST | R1 | AT-FR-RX-003.AC1 | P1 | TC-ST-060 |
| FR-RX-004 | Dispense medication (full or partial) | MUST | R1 | AT-FR-RX-004.AC1..AC2 | P1 | TC-ST-061, TC-CON-054, E2E-R1-04 |
| FR-RX-005 | Record in-clinic administration | SHOULD | R1 | AT-FR-RX-005.AC1 | P3 | – |
| FR-RX-006 | Print or share prescription and instructions | MUST | R1 | AT-FR-RX-006.AC1 | P1 | – |
| FR-RX-007 | Return dispensed medication to stock | COULD | R2 | AT-FR-RX-007.AC1 | – | – |
| FR-STF-001 | Invite employee and create membership | MUST | R1 | AT-FR-STF-001.AC1 | P2 | TC-BR-139, E2E-R1-03 |
| FR-STF-002 | Manage qualifications and licences | MUST | R1 | AT-FR-STF-002.AC1 | P2 | – |
| FR-STF-003 | Assign employee to branches | MUST | R1 | AT-FR-STF-003.AC1 | P2 | – |
| FR-STF-004 | Manage rosters and shifts | MUST | R1 | AT-FR-STF-004.AC1 | P2 | TC-BR-007 |
| FR-STF-005 | Record leave and unavailability | MUST | R1 | AT-FR-STF-005.AC1 | P2 | TC-BR-030 |
| FR-STF-006 | Define service capabilities | MUST | R1 | AT-FR-STF-006.AC1 | P2 | – |
| FR-STF-007 | Reassign work from an unavailable employee | MUST | R1 | AT-FR-STF-007.AC1 | P2 | – |
| FR-STF-008 | Offboard employee | MUST | R1 | AT-FR-STF-008.AC1 | P2 | TC-BR-065, TC-BR-139 |
| FR-SUR-001 | Create surgery request | MUST | R3 | AT-FR-SUR-001.AC1 | – | – |
| FR-SUR-002 | Pre-operative assessment | MUST | R3 | AT-FR-SUR-002.AC1 | – | – |
| FR-SUR-003 | Create surgical and anaesthesia plan | MUST | R3 | AT-FR-SUR-003.AC1 | – | – |
| FR-SUR-004 | Approve surgery | MUST | R3 | AT-FR-SUR-004.AC1 | – | – |
| FR-SUR-005 | Record owner consent | MUST | R3 | AT-FR-SUR-005.AC1 | – | – |
| FR-SUR-006 | Withdraw or amend consent | MUST | R3 | AT-FR-SUR-006.AC1 | – | – |
| FR-SUR-007 | Schedule surgery | MUST | R3 | AT-FR-SUR-007.AC1 | – | – |
| FR-SUR-008 | Readiness (pre-surgery safety) checklist | MUST | R3 | AT-FR-SUR-008.AC1 | – | – |
| FR-SUR-009 | Anaesthesia record | MUST | R3 | AT-FR-SUR-009.AC1 | – | – |
| FR-SUR-010 | Operation record | MUST | R3 | AT-FR-SUR-010.AC1 | – | – |
| FR-SUR-011 | Record consumables and drugs actually used | MUST | R3 | AT-FR-SUR-011.AC1 | – | – |
| FR-SUR-012 | Handle intra-operative plan changes | MUST | R3 | AT-FR-SUR-012.AC1 | – | – |
| FR-SUR-013 | Postpone or cancel surgery | MUST | R3 | AT-FR-SUR-013.AC1 | – | – |
| FR-SUR-014 | Monitor recovery | MUST | R3 | AT-FR-SUR-014.AC1 | – | – |
| FR-SUR-015 | Approve discharge and hand over | MUST | R3 | AT-FR-SUR-015.AC1 | – | – |
| FR-SUR-016 | Transition to continued care | MUST | R3 | AT-FR-SUR-016.AC1 | – | – |
| FR-SUR-017 | Record serious adverse event or death | MUST | R3 | AT-FR-SUR-017.AC1 | – | – |
| FR-SUR-018 | Surgery report and owner summary | SHOULD | R3 | AT-FR-SUR-018.AC1 | – | – |
| FR-SVC-001 | Manage service catalogue | MUST | R1 | AT-FR-SVC-001.AC1 | P2 | – |
| FR-SVC-002 | Configure branch service offering | MUST | R1 | AT-FR-SVC-002.AC1 | P2 | TC-BR-041, E2E-R1-03 |
| FR-SVC-003 | Define price lists and pricing models | MUST | R1 | AT-FR-SVC-003.AC1 | P2 | – |
| FR-SVC-004 | Version prices with effective dates | MUST | R1 | AT-FR-SVC-004.AC1 | P2 | TC-BR-132 |
| FR-SVC-005 | Define surcharges | SHOULD | R1 | AT-FR-SVC-005.AC1 | P3 | – |
| FR-SVC-006 | Define service packages | SHOULD | R2 | AT-FR-SVC-006.AC1 | – | – |
| FR-SVC-007 | Manage promotions and vouchers | COULD | R4 | AT-FR-SVC-007.AC1 | – | – |
| FR-SVC-008 | Calculate price estimate | MUST | R1 | AT-FR-SVC-008.AC1 | P2 | TC-BR-057 |
| FR-SVC-009 | Define service prerequisites and sequencing | SHOULD | R1 | AT-FR-SVC-009.AC1 | P3 | – |
| FR-VAC-001 | Manage vaccine products | MUST | R1 | AT-FR-VAC-001.AC1 | P1 | – |
| FR-VAC-002 | Manage vaccination protocol templates | MUST | R1 | AT-FR-VAC-002.AC1 | P1 | – |
| FR-VAC-003 | Create personal vaccination plan | MUST | R1 | AT-FR-VAC-003.AC1 | P1 | TC-ST-040 |
| FR-VAC-004 | Screen and decide eligibility | MUST | R1 | AT-FR-VAC-004.AC1 | P1 | E2E-SC-01 |
| FR-VAC-005 | Record vaccine administration | MUST | R1 | AT-FR-VAC-005.AC1..AC2 | P1 | E2E-SC-01 |
| FR-VAC-006 | Record external or historical vaccination | MUST | R1 | AT-FR-VAC-006.AC1 | P1 | – |
| FR-VAC-007 | Calculate due/overdue status and schedule reminders | MUST | R1 | AT-FR-VAC-007.AC1 | P1 | E2E-R1-05 |
| FR-VAC-008 | Record post-vaccination observation and adverse reactions | MUST | R1 | AT-FR-VAC-008.AC1 | P1 | – |
| FR-VAC-009 | Trace and act on a recalled vaccine batch | MUST | R1 | AT-FR-VAC-009.AC1 | P1 | TC-BR-079 |
| FR-VAC-010 | Export electronic vaccination booklet | SHOULD | R1 | AT-FR-VAC-010.AC1 | P3 | – |
| FR-VAC-011 | Record parasite prevention | SHOULD | R1 | AT-FR-VAC-011.AC1 | P3 | – |
| FR-VAC-012 | Manage multi-dose vials | SHOULD | R1 | AT-FR-VAC-012.AC1 | P3 | TC-BR-078 |

## 8. Gaps found by the generator

None. R2/R3 rules, machines and scenarios are deferred by design (STP G-01).
