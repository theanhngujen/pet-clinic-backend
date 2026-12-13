# FR – Vaccination & Preventive Care (VAC)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-VAC |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Medical Rules](../06-business-rules/medical-business-rules.md), [Vaccination Workflow](../09-business-workflows/vaccination-workflow.md), [INV FRs](inventory-management.md) |

**Clinical content disclaimer:** PHSMS ships **no** vaccination protocols, intervals, age thresholds or eligibility criteria. They are defined and approved by each organization's veterinarians (BR-VAC-003).

---

### FR-VAC-001 — Manage vaccine products
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian, Inventory Staff (primary)
- **Trigger:** New vaccine stocked.
- **Preconditions:** Inventory item exists (FR-INV-001).
- **Inputs:** Product, manufacturer, target species, diseases/antigens covered (one product can cover several), presentation (single- or multi-dose; doses per vial), storage requirement text, open-vial usable window (clinic-defined).
- **Behavior:** The system shall maintain vaccine products linked to inventory items and to the diseases they cover. Plans and reminders work per disease, so a combination vaccine satisfies several due doses at once.
- **Outputs → Post:** Vaccine product.
- **Business Rules:** BR-VAC-003, BR-VAC-005
- **Dependencies:** FR-INV-001
- **AC:**
  - AC1: Given a combination vaccine covering diseases A, B and C, When administered, Then due doses for A, B and C in the plan are all marked satisfied.

### FR-VAC-002 — Manage vaccination protocol templates
- **Priority:** MUST · **Release:** R1 · **Status:** NEED VALIDATION · **Objective:** BO-04
- **Actors:** Veterinarian (primary, author); Branch Manager (secondary)
- **Trigger:** Clinic defines its protocols.
- **Preconditions:** Author has `VETERINARIAN` role.
- **Inputs:** Name, species, applicable conditions, sequence of dose steps by disease with clinic-defined timing rules and booster intervals, version, approval.
- **Behavior:** The system shall store versioned protocols. They become usable only after approval by a veterinarian. Changes create a new version; plans keep a reference to the version they were generated from.
- **Outputs → Post:** Protocol version `APPROVED`.
- **Business Rules:** BR-VAC-003, BR-DAT-001
- **Dependencies:** FR-VAC-001
- **AC:**
  - AC1: Given a draft protocol, Then it cannot be used to generate plans.

### FR-VAC-003 — Create personal vaccination plan
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian (primary)
- **Trigger:** First vaccination visit, or a protocol change for the pet.
- **Preconditions:** Pet exists; protocol approved.
- **Inputs:** Protocol, start reference date, existing history (verified/unverified), vet adjustments.
- **Behavior:** The system shall generate planned doses per disease with due dates. The vet may adjust, skip or add doses with a reason. A plan change creates a new plan version.
- **Outputs → Post:** VaccinationPlan `ACTIVE`.
- **Business Rules:** BR-VAC-003, BR-VAC-004, BR-VAC-007
- **Dependencies:** FR-VAC-002
- **AC:**
  - AC1: Given a vet changes the protocol for a pet, Then the previous plan is `SUPERSEDED` and its administered doses remain linked to the pet.

### FR-VAC-004 — Screen and decide eligibility
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian (primary); Veterinary Technician (secondary, vitals)
- **Trigger:** Vaccination item started.
- **Preconditions:** ServiceOrder open; encounter or screening record exists (FR-MED-002, lightweight mode).
- **Inputs:** Vitals, findings, decision (`ELIGIBLE`, `POSTPONE`, `DECLINE_BY_OWNER`, `NOT_INDICATED`), reason, proposed new date.
- **Behavior:** The system shall record the screening decision, signed by the vet. `POSTPONE` reschedules the due dose and offers a follow-up booking. `DECLINE_BY_OWNER` records an informed-refusal note.
- **Outputs → Post:** Decision recorded.
- **Business Rules:** BR-VAC-002, BR-MED-001
- **Dependencies:** FR-MED-002
- **AC:**
  - AC1: Given `POSTPONE` with a new date, Then the planned dose's due date updates and the vaccination item ends `NOT_PERFORMED` with no vaccine charge.

### FR-VAC-005 — Record vaccine administration
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian, Veterinary Technician under order (primary)
- **Trigger:** Eligible decision.
- **Preconditions:** Eligibility `ELIGIBLE` in the same visit; batch available.
- **Inputs:** Vaccine product, batch (FEFO suggested), dose, route and site, time, administering staff, ordering vet.
- **Behavior:** The system shall record the administration, validate the batch (not expired, not quarantined or recalled, in stock at the branch), deduct stock exactly once (or draw from an open multi-dose vial, FR-VAC-012), mark the plan's due doses satisfied, and compute the next due dates.
- **Outputs → Post:** VaccinationRecord `VERIFIED` (clinic-administered); stock movement; next due.
- **Business Rules:** BR-VAC-001, BR-VAC-002, BR-INV-002, BR-INV-003, BR-INV-005, BR-VAC-007, BR-VAC-008
- **Dependencies:** FR-INV-005, FR-INV-010
- **AC:**
  - AC1: Given a recalled batch, When selected, Then recording is blocked.
  - AC2: Given a network retry of the same administration request, Then only one record and one stock deduction exist.

### FR-VAC-006 — Record external or historical vaccination
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Pet Owner, Receptionist (primary); Veterinarian (secondary, verifier)
- **Trigger:** History from another clinic or a paper booklet.
- **Preconditions:** Pet exists.
- **Inputs:** Date, product/disease, batch (if known), administering facility, evidence (photo of booklet).
- **Behavior:** The system shall store the record as `UNVERIFIED`. A vet can mark it `VERIFIED` (with evidence reviewed) or `REJECTED` (with reason). Unverified records are shown distinctly and count towards plans or prerequisites only when the policy allows it.
- **Outputs → Post:** VaccinationRecord `UNVERIFIED`/`VERIFIED`/`REJECTED`.
- **Business Rules:** BR-VAC-004, BR-DAT-004
- **Dependencies:** FR-PET-010
- **AC:**
  - AC1: Given an unverified rabies record and a boarding policy requiring verified rabies, When checking boarding eligibility, Then the requirement is unmet.

### FR-VAC-007 — Calculate due/overdue status and schedule reminders
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** System Scheduler (primary); Pet Owner (secondary)
- **Trigger:** Daily job; plan change; administration.
- **Preconditions:** Active plan; pet `ACTIVE`.
- **Inputs:** Planned doses, reminder offsets (configurable per organization).
- **Behavior:** The system shall classify each planned dose as `UPCOMING`, `DUE`, `OVERDUE` (after the configurable grace) or `SATISFIED`, and queue reminders per the owner's preferences. It sends no reminders for deceased pets or former owners after a transfer, or for doses already satisfied elsewhere when that record is verified.
- **Outputs → Post:** Statuses; reminder jobs.
- **Business Rules:** BR-VAC-007, BR-MED-007
- **Dependencies:** FR-NOT-002
- **AC:**
  - AC1: Given a dose due in 7 days with a 7-day offset, Then exactly one reminder is sent, even if the daily job runs twice.

### FR-VAC-008 — Record post-vaccination observation and adverse reactions
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian, Veterinary Technician (primary); Pet Owner (secondary, report)
- **Trigger:** Observation period, or a reaction reported later.
- **Preconditions:** Administration exists.
- **Inputs:** Observation result, reaction description, severity, onset time, actions taken.
- **Behavior:** The system shall link the reaction to the administration and batch and add an alert to the pet. A reaction graded serious by the vet raises a review flag on the batch for the Inventory Staff and Branch Manager.
- **Outputs → Post:** Reaction recorded; pet alert.
- **Business Rules:** BR-VAC-006, BR-MED-006
- **Dependencies:** FR-PET-005
- **AC:**
  - AC1: Given an owner reports a reaction through the portal, Then it is recorded as owner-reported until a vet reviews it.
- **Note:** Mandatory reporting of adverse events to authorities is NEED VALIDATION (OQ-08).

### FR-VAC-009 — Trace and act on a recalled vaccine batch
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff, Branch Manager (primary); Veterinarian, Pet Owner (secondary)
- **Trigger:** Recall notice for a batch.
- **Preconditions:** Batch exists.
- **Inputs:** Batch, recall reason, recommended action (from the manufacturer or authority, entered by staff).
- **Behavior:** The system shall quarantine the batch (FR-INV-012), list every administration of that batch across the organization's branches, create follow-up tasks for vets to decide on revaccination for each pet, and send owner notifications using a vet-approved template.
- **Outputs → Post:** Recall case with per-pet follow-up status.
- **Business Rules:** BR-VAC-006, BR-INV-005
- **Dependencies:** FR-INV-012, FR-INV-013, FR-NOT-001
- **AC:**
  - AC1: Given 40 pets vaccinated with the batch, Then the recall case lists 40 follow-ups and none can be closed without a vet decision.

### FR-VAC-010 — Export electronic vaccination booklet
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Request (e.g. for boarding elsewhere or travel).
- **Preconditions:** Records exist.
- **Inputs:** Pet, scope.
- **Behavior:** The system shall produce a PDF listing vaccinations with product, batch, date, facility, administering vet and verification status. It includes a verification code that the issuing clinic can check.
- **Outputs → Post:** PDF.
- **Business Rules:** BR-DAT-004, BR-VAC-008
- **Dependencies:** NFR-SEC-09
- **AC:**
  - AC1: Given unverified records, Then they are printed in a separate section labelled "not verified".
- **Note:** Whether this document has any legal standing as a vaccination certificate is NEED VALIDATION.

### FR-VAC-011 — Record parasite prevention
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-04
- **Actors:** Veterinarian, Veterinary Technician (primary); Pet Owner (secondary)
- **Trigger:** Deworming, flea or tick treatment given or dispensed.
- **Preconditions:** Pet exists.
- **Inputs:** Product, date, dose given, next due (clinic-defined interval), given at clinic or at home.
- **Behavior:** The system shall record preventive treatments and use the same reminder mechanism as vaccinations. In-clinic treatments deduct stock.
- **Outputs → Post:** Record; next-due reminder.
- **Business Rules:** BR-VAC-007, BR-INV-003
- **Dependencies:** FR-VAC-007
- **AC:**
  - AC1: Given a product dispensed for home use, Then the record is marked "dispensed – owner administered".

### FR-VAC-012 — Manage multi-dose vials
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Veterinary Technician, Veterinarian (primary)
- **Trigger:** First dose from a new multi-dose vial.
- **Preconditions:** Vaccine presentation is multi-dose.
- **Inputs:** Vial batch, opening time.
- **Behavior:** The system shall deduct one vial from stock when it is opened, track the doses drawn, block draws after the clinic-configured usable window, and record the unused doses as wastage when the vial is closed or expires.
- **Outputs → Post:** Open-vial record; wastage transaction.
- **Business Rules:** BR-VAC-005, BR-INV-002
- **Dependencies:** FR-INV-009
- **AC:**
  - AC1: Given a 10-dose vial opened with 6 doses used when the window ends, Then a wastage of 4 doses is recorded automatically and the vial cannot be drawn from.
