# FR – Pet Hotel & Boarding (HTL)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-HTL |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Pet-care Rules](../06-business-rules/pet-care-business-rules.md), [Boarding Workflow](../09-business-workflows/boarding-workflow.md), [11 State Machines](../11-state-machines.md) |

**Model:**
- **BoardingReservation** holds kennel-type capacity per night for a date range ([SM-12](../11-state-machines.md#sm-12-boardingreservation)).
- At check-in it becomes a **BoardingStay** linked to a ServiceOrder, with a specific Kennel assigned ([SM-13](../11-state-machines.md#sm-13-boardingstay)).
- Kennel cleaning state is a separate operational status ([SM-15](../11-state-machines.md#sm-15-kennel-operational-status)).
- Overbooking is **not** allowed (DEC-17).

---

### FR-HTL-001 — Manage kennel types and kennels
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup.
- **Preconditions:** Boarding service group verified.
- **Inputs:** Kennel type (name, species, size limits, features, price list link), kennels (code, type, location, isolation-capable flag).
- **Behavior:** The system shall maintain kennel types and kennels as resources of type `KENNEL`. The capacity of a type is the number of its kennels in `AVAILABLE` operational status.
- **Outputs → Post:** Kennels.
- **Business Rules:** BR-HTL-001
- **Dependencies:** FR-RES-001
- **AC:**
  - AC1: Given a kennel set `OUT_OF_SERVICE` from a date, Then type capacity decreases from that date.

### FR-HTL-002 — Check availability over a date range
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Booking enquiry.
- **Preconditions:** –
- **Inputs:** Branch, pet (species, size), check-in date, check-out date.
- **Behavior:** The system shall return kennel types where reserved count < capacity for **every night** in the range, with a price estimate per type.
- **Outputs → Post:** Available types.
- **Business Rules:** BR-HTL-001, BR-HTL-010, BR-DAT-008
- **Dependencies:** FR-SVC-008
- **AC:**
  - AC1: Given a type full on one night of a 5-night range, Then that type is not offered for the range, and partial alternatives (other types for that night) are suggested.

### FR-HTL-003 — Create boarding reservation
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Selection of a type.
- **Preconditions:** Availability confirmed.
- **Inputs:** Pet, type, dates, add-on services (e.g. bath before check-out), special needs.
- **Behavior:** The system shall hold the capacity for each night atomically, snapshot the boarding policy and price, create the quotation and deposit requirement, and run the eligibility pre-check (FR-HTL-004) as a warning.
- **Outputs → Post:** BoardingReservation `PENDING_DEPOSIT` or `CONFIRMED`.
- **Business Rules:** BR-HTL-001, BR-SCH-004, BR-FIN-007, BR-FIN-010
- **Dependencies:** FR-RES-003, FR-PAY-001, FR-PAY-008
- **AC:**
  - AC1: Given two owners reserving the last kennel of a type for overlapping nights at the same time, Then exactly one succeeds.

### FR-HTL-004 — Check pre-stay eligibility
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Receptionist, Boarding Staff (primary); Veterinarian (secondary)
- **Trigger:** Reservation (warning) and check-in (blocking).
- **Preconditions:** Policy defines the requirements.
- **Inputs:** Vaccination and parasite-control records, health declaration, behaviour notes.
- **Behavior:** The system shall evaluate the clinic-configured requirements against verified records and list the unmet ones. At check-in, unmet requirements block the check-in unless a Branch Manager overrides with a reason or a vet records an exemption.
- **Outputs → Post:** Eligibility result.
- **Business Rules:** BR-HTL-002, BR-VAC-004
- **Dependencies:** FR-VAC-006
- **AC:**
  - AC1: Given a required vaccination missing at check-in, Then check-in is blocked and the screen offers to add a vaccination item or a manager override.

### FR-HTL-005 — Check in for boarding
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Boarding Staff, Receptionist (primary); Pet Owner (secondary)
- **Trigger:** Arrival.
- **Preconditions:** Reservation `CONFIRMED`; eligibility met or overridden.
- **Inputs:** Kennel selection (must be `READY`), weight, belongings list (food, medication, items with quantities and photos), care instructions (feeding, medication schedule as provided by the owner), emergency contact and emergency-care consent with spending limit.
- **Behavior:** The system shall create a BoardingStay linked to a ServiceOrder, assign the kennel (`OCCUPIED`), record the belongings and instructions, and generate the care-plan schedule.
- **Outputs → Post:** BoardingStay `IN_STAY`; reservation `CHECKED_IN`.
- **Business Rules:** BR-HTL-003, BR-HTL-004, BR-HTL-006
- **Dependencies:** FR-HTL-006
- **AC:**
  - AC1: Given a kennel in `NEEDS_CLEANING`, When selected, Then it is rejected.
  - AC2: Given no emergency-care consent, Then check-in requires an explicit "contact owner first, no pre-authorised spending" choice.

### FR-HTL-006 — Care plan and daily care log
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Boarding Staff (primary); Veterinary Technician (secondary)
- **Trigger:** Scheduled care tasks.
- **Preconditions:** Stay `IN_STAY`.
- **Inputs:** For each scheduled feeding, medication or exercise task: done / not done (with a reason), observations (appetite, stool, behaviour), time, staff.
- **Behavior:** The system shall generate due care tasks from the care plan, record completion, and alert the shift lead when a medication task is overdue or repeated poor appetite or abnormal observations are recorded (threshold configurable).
- **Outputs → Post:** DailyCareLog entries.
- **Business Rules:** BR-HTL-005, BR-HTL-006
- **Dependencies:** FR-NOT-007
- **AC:**
  - AC1: Given a medication task 60 minutes overdue (configurable), Then an alert is raised to the shift lead.

### FR-HTL-007 — Send owner updates
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Boarding Staff (primary); Pet Owner (secondary)
- **Trigger:** Scheduled or ad hoc.
- **Preconditions:** Stay `IN_STAY`.
- **Inputs:** Photo, short note.
- **Behavior:** The system shall publish updates to the owner portal and notify the owner according to their preferences.
- **Outputs → Post:** Update posted.
- **Business Rules:** BR-GRM-005
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given a photo update, Then only the owner and authorised caregivers can view it.

### FR-HTL-008 — Escalate a health concern during a stay
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Boarding Staff (primary); Veterinarian, Pet Owner (secondary)
- **Trigger:** Symptoms observed.
- **Preconditions:** Stay `IN_STAY`.
- **Inputs:** Observation, urgency.
- **Behavior:** The system shall notify the owner and the on-duty vet. Within the emergency-care consent it adds a vet exam item to the stay's ServiceOrder. Otherwise it waits for owner approval, except where the vet records an emergency decision. If contagion is suspected it moves the pet to isolation (FR-HTL-009). If the branch has no vet, it records a referral (FR-MED-008).
- **Outputs → Post:** Exam item or referral; incident log.
- **Business Rules:** BR-HTL-006, BR-HTL-011, BR-MED-008
- **Dependencies:** FR-APT-012, FR-MED-008
- **AC:**
  - AC1: Given an emergency-care consent with a limit of 1,000,000 VND, Then vet charges up to that limit proceed without further approval and the owner is informed.

### FR-HTL-009 — Change kennel during a stay
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Boarding Staff (primary)
- **Trigger:** Isolation, maintenance, owner request or upgrade.
- **Preconditions:** Target kennel `READY` and capacity available for the remaining nights.
- **Inputs:** Target kennel, reason, price effect (none / upgrade at the new type rate from the move date).
- **Behavior:** The system shall move the stay, update reservations for the remaining nights, set the old kennel to `NEEDS_CLEANING`, and keep a move history for billing.
- **Outputs → Post:** Kennel reassigned.
- **Business Rules:** BR-HTL-001, BR-HTL-003
- **Dependencies:** FR-HTL-014
- **AC:**
  - AC1: Given an upgrade from night 3, Then nights 1–2 bill at the old rate and nights 3+ at the new rate.

### FR-HTL-010 — Extend a stay
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Extension request.
- **Preconditions:** Stay `IN_STAY` or reservation `CONFIRMED`.
- **Inputs:** New check-out date.
- **Behavior:** The system shall check capacity for the extra nights: first the current kennel, then other kennels of the same type, then other types. It extends atomically if capacity is available. Otherwise it shows alternatives (kennel move, other type, another branch) and never overbooks.
- **Outputs → Post:** Extended dates; updated quotation.
- **Business Rules:** BR-HTL-007, BR-HTL-001
- **Dependencies:** FR-HTL-002, FR-HTL-009
- **AC:**
  - AC1: Given the current kennel is reserved by another pet from the next night but another kennel of the same type is free, Then the extension is offered with a kennel move.

### FR-HTL-011 — Handle early or late check-in and check-out
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Receptionist (primary)
- **Trigger:** Arrival or departure outside cut-off times, or earlier than the reserved date.
- **Preconditions:** Policy defines fees.
- **Inputs:** Actual times.
- **Behavior:** The system shall compute early, late and early-departure charges per the snapshotted policy, release the unused future nights (early departure), and show the charges for confirmation.
- **Outputs → Post:** Charge lines; released capacity.
- **Business Rules:** BR-HTL-008, BR-HTL-010
- **Dependencies:** FR-HTL-012
- **AC:**
  - AC1: Given a departure 2 nights early with the policy "charge 1 extra night", Then the invoice has the nights stayed + 1, and 2 nights of capacity are released.

### FR-HTL-012 — Check out from boarding
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Receptionist, Boarding Staff (primary); Pet Owner (secondary)
- **Trigger:** Pick-up.
- **Preconditions:** Stay `IN_STAY`; no open add-on items `IN_PROGRESS`.
- **Inputs:** Belongings return checklist, handover person, condition notes.
- **Behavior:** The system shall compute the final charges from actual nights, moves, add-ons, medical items and consumed supplies, net of the deposit (FR-PAY-003). It records the belongings returned (discrepancies flagged), verifies the pick-up person, sets the kennel to `NEEDS_CLEANING`, and closes the stay. Payment status does not block handover unless the policy requires settlement.
- **Outputs → Post:** Stay `CHECKED_OUT`; invoice issued.
- **Business Rules:** BR-HTL-004, BR-HTL-008, BR-FIN-001, BR-GRM-007
- **Dependencies:** FR-PAY-003, FR-HTL-014
- **AC:**
  - AC1: Given a missing belonging at check-out, Then a discrepancy record is created and shown to the manager.

### FR-HTL-013 — Handle overdue pick-up (unclaimed pet)
- **Priority:** MUST · **Release:** R2 · **Status:** NEED VALIDATION · **Objective:** BO-07
- **Actors:** System Scheduler (primary); Receptionist, Branch Manager (secondary)
- **Trigger:** The check-out time passed and the grace period expired.
- **Preconditions:** Stay `IN_STAY`.
- **Inputs:** Escalation steps from policy.
- **Behavior:** The system shall set the stay `OVERDUE`, keep charging per policy, run the contact escalation (owner, then caregivers, then the emergency contact) with logged attempts, and alert the manager at each configured threshold. The final abandonment handling is recorded as a manager decision with reference to legal advice.
- **Outputs → Post:** Stay `OVERDUE`; escalation log.
- **Business Rules:** BR-HTL-009
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given 24 h overdue (configurable), Then the manager receives an alert and the contact attempts are listed.
- **Note:** Legal treatment of abandoned animals is NEED VALIDATION (OQ-07).

### FR-HTL-014 — Manage kennel housekeeping status
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Boarding Staff (primary)
- **Trigger:** Check-out, kennel move, or scheduled disinfection.
- **Preconditions:** –
- **Inputs:** Cleaning done, disinfection done (with the clinic-defined protocol name), inspected by.
- **Behavior:** The system shall manage kennel operational status (`READY`, `OCCUPIED`, `NEEDS_CLEANING`, `CLEANING`, `OUT_OF_SERVICE`). Only `READY` kennels can be assigned. After a pet with suspected contagious disease leaves, the kennel requires the "deep disinfection" step.
- **Outputs → Post:** Kennel status.
- **Business Rules:** BR-HTL-003, BR-HTL-011
- **Dependencies:** FR-RES-004
- **AC:**
  - AC1: Given a kennel flagged contagious, When the cleaning is completed without deep disinfection, Then it does not become `READY`.
