# FR – Prescription & Dispensing (RX)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-RX |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Medical Rules](../06-business-rules/medical-business-rules.md), [Inventory & Financial Rules](../06-business-rules/inventory-financial-rules.md), [Medical Workflow](../09-business-workflows/medical-workflow.md) |

**Disclaimer:** PHSMS contains no drug database, dosage calculator or interaction checker. All doses are entered by the prescribing veterinarian (BR-MED-005).

---

### FR-RX-001 — Create prescription
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Veterinary Surgeon (primary)
- **Trigger:** The treatment plan includes medication.
- **Preconditions:** Encounter or surgery case exists; prescriber has `VETERINARIAN` role.
- **Inputs:** Items: drug (inventory item or external product as free text), strength, dose, route, frequency, duration, quantity to supply, instructions to the owner, substitution allowed flag.
- **Behavior:** The system shall create a prescription in `DRAFT` linked to the encounter or case, with one line per item.
- **Outputs → Post:** Prescription `DRAFT`.
- **Business Rules:** BR-MED-001, BR-MED-005
- **Dependencies:** FR-MED-002
- **AC:**
  - AC1: Given a technician account, When creating a prescription, Then it is refused.

### FR-RX-002 — Warn about recorded allergies
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Adding a drug line.
- **Preconditions:** The pet has allergies recorded with a link to an item or substance group.
- **Inputs:** Drug line.
- **Behavior:** The system shall show a blocking warning when the drug matches a recorded allergy (by item or by a clinic-defined substance group) and require an override reason to continue.
- **Outputs → Post:** Override reason stored.
- **Business Rules:** BR-MED-006
- **Dependencies:** FR-PET-005
- **AC:**
  - AC1: Given a confirmed allergy to substance group G and a drug mapped to G, When prescribed, Then the warning appears and cannot be dismissed without a reason.

### FR-RX-003 — Issue, cancel and replace prescription
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Prescriber signs.
- **Preconditions:** `DRAFT` with at least one line.
- **Inputs:** Signature confirmation; for cancellation, a reason.
- **Behavior:** The system shall lock the prescription at issue (`ISSUED`). Changes are made by cancelling and issuing a replacement linked to the original. Lines that were already dispensed stay recorded.
- **Outputs → Post:** `ISSUED`, `CANCELLED` or `REPLACED`.
- **Business Rules:** BR-RX-001, BR-RX-005
- **Dependencies:** FR-RX-001
- **AC:**
  - AC1: Given an issued prescription, When the dose is edited, Then the system requires cancel-and-replace.

### FR-RX-004 — Dispense medication (full or partial)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Veterinarian, Veterinary Technician (primary); Cashier (secondary)
- **Trigger:** The owner collects medication.
- **Preconditions:** Prescription `ISSUED` or `PARTIALLY_DISPENSED`; stock available.
- **Inputs:** Per line: quantity, batch (FEFO suggested), dispensing unit.
- **Behavior:** The system shall record a dispense event, convert units to base units, deduct stock exactly once per batch-specific dispense line, add charge lines to the ServiceOrder, and update the status to `PARTIALLY_DISPENSED` or `DISPENSED`. Lines that are not dispensed can be marked "to be filled externally".
- **Outputs → Post:** Dispense record; stock movement; charges.
- **Business Rules:** BR-RX-002, BR-RX-003, BR-INV-001, BR-INV-004, BR-INV-006
- **Dependencies:** FR-INV-005, FR-INV-010
- **AC:**
  - AC1: Given 20 tablets prescribed and 10 in stock, When 10 are dispensed, Then the status is `PARTIALLY_DISPENSED` with 10 remaining.
  - AC2: Given a cumulative dispensed quantity equal to the prescribed quantity, When another dispense is attempted, Then it is refused.

### FR-RX-005 — Record in-clinic administration
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinary Technician, Veterinarian (primary)
- **Trigger:** A dose is given in the clinic (including during recovery).
- **Preconditions:** Prescription or vet order exists.
- **Inputs:** Line, time, dose given, batch, administered by, notes (refused, vomited).
- **Behavior:** The system shall record each administration against the order. Each administration deducts stock exactly once unless the dose was drawn from an already-dispensed supply.
- **Outputs → Post:** Administration log.
- **Business Rules:** BR-INV-002, BR-HTL-005
- **Dependencies:** FR-RX-003
- **AC:**
  - AC1: Given a dose recorded as "refused by patient", Then no stock is deducted.

### FR-RX-006 — Print or share prescription and instructions
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Receptionist (primary); Pet Owner (secondary)
- **Trigger:** Issue or request.
- **Preconditions:** `ISSUED`.
- **Inputs:** –
- **Behavior:** The system shall produce a printable prescription (clinic header, prescriber, pet, lines, instructions) and show it in the owner portal.
- **Outputs → Post:** PDF; owner-visible record.
- **Business Rules:** BR-SEC-007
- **Dependencies:** FR-RX-003
- **AC:**
  - AC1: Given a cancelled prescription, Then the printout is watermarked "CANCELLED".
- **Note:** The legally required content of a veterinary prescription is NEED VALIDATION (OQ-09).

### FR-RX-007 — Return dispensed medication to stock
- **Priority:** COULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Veterinary Technician, Inventory Staff (primary); Branch Manager (secondary, approval)
- **Trigger:** The owner returns unopened medication.
- **Preconditions:** A dispense exists; the clinic policy allows returns.
- **Inputs:** Dispense line, quantity, condition check result.
- **Behavior:** The system shall create a return-to-stock movement linked to the original dispense (only for items in sellable condition, after approval) and a corresponding credit line. Medication in non-sellable condition is written off instead.
- **Outputs → Post:** Return movement; credit.
- **Business Rules:** BR-INV-007, BR-FIN-002
- **Dependencies:** FR-INV-015, FR-PAY-011
- **AC:**
  - AC1: Given a returned quantity greater than dispensed minus already returned, Then the return is refused.

## Approved backend decisions

### Q26

**Multi-batch dispensing.** One dispensing event can draw from multiple batches. Record a MedicationDispenseLine per prescription line and batch, with quantity in base units and a distinct source for each stock issue. Four units from lot A and six from B fulfil ten units once.
