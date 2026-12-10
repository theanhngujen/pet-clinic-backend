# FR – Advanced Surgery (SUR)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-SUR |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Medical Rules](../06-business-rules/medical-business-rules.md), [Surgery Workflow](../09-business-workflows/surgery-workflow.md), [01 §4.1 Scope boundary](../01-project-vision-and-scope.md#41-boundary-surgery-recovery-inpatient-care-and-emergency) |

**Model:**
- **SurgeryCase** ([SM-16](../11-state-machines.md#sm-16-surgerycase)) is the clinical lifecycle.
- **SurgicalPlan** is versioned.
- **ConsentForm** is bound to a plan version ([SM-21](../11-state-machines.md#sm-21-consentform)).
- **Quotation** is handled in PAY and is versioned.
- **Scheduling** uses a ResourceReservation (operating room, equipment) and StaffAssignments (team).
- **Records:** AnesthesiaRecord, OperationRecord, RecoveryLog, DischargeRecord.

The SurgeryCase lifecycle is clinical. Payment state is independent (BR-FIN-001).

**Disclaimer:** risk-classification scales, readiness checklist items, monitoring frequencies and discharge criteria are **clinic-defined** (BR-SUR-002, BR-SUR-005, BR-SUR-010). PHSMS provides no medical defaults.

---

### FR-SUR-001 — Create surgery request
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinarian (primary); Veterinary Surgeon (secondary)
- **Trigger:** An encounter or lab result indicates surgery.
- **Preconditions:** Encounter exists. For emergencies, an urgent encounter.
- **Inputs:** Indication, proposed procedure(s) from the surgery catalogue, urgency (`ELECTIVE`, `URGENT`, `EMERGENCY`), preferred surgeon, supporting results.
- **Behavior:** The system shall create a SurgeryCase in `REQUESTED` linked to the pet, encounter and diagnoses, and notify the surgical team lead.
- **Outputs → Post:** Case `REQUESTED`.
- **Business Rules:** BR-MED-001
- **Dependencies:** FR-MED-002
- **AC:**
  - AC1: Given a request from a vet who is not a surgeon, Then it is accepted and routed to a surgeon for assessment (the request does not require the `SURGERY` qualification).

### FR-SUR-002 — Pre-operative assessment
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary); Veterinarian with anaesthesia duty, Veterinary Technician (secondary)
- **Trigger:** Case `REQUESTED`.
- **Preconditions:** –
- **Inputs:** Clinical exam findings, risk classification (using the clinic-defined scale), pre-op lab orders (FR-LAB-002), case-conference notes and participants (optional), fasting and preparation instructions.
- **Behavior:** The system shall record the assessment, link the pre-op lab orders, and track the required results as readiness prerequisites.
- **Outputs → Post:** Case `UNDER_ASSESSMENT`.
- **Business Rules:** BR-SUR-002
- **Dependencies:** FR-LAB-002
- **AC:**
  - AC1: Given 2 pre-op tests ordered, Then the case shows 2 readiness prerequisites "awaiting released result".

### FR-SUR-003 — Create surgical and anaesthesia plan
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary); Veterinarian with anaesthesia duty (secondary)
- **Trigger:** Assessment completed.
- **Preconditions:** Case `UNDER_ASSESSMENT`.
- **Inputs:** Procedure(s), approach, estimated duration, team roles required (surgeon, anaesthesia responsible, assistant, circulating), resources (operating room, equipment), planned drugs and consumables, anaesthesia plan (narrative entered by the clinician), contingency scenarios with the authorisation needed, expected recovery location and duration.
- **Behavior:** The system shall store the plan as a version. Any material change after consent creates a new version and invalidates the consent (BR-SUR-003).
- **Outputs → Post:** SurgicalPlan v1.
- **Business Rules:** BR-SUR-003, BR-SUR-008
- **Dependencies:** FR-SUR-002
- **AC:**
  - AC1: Given a consented plan v1, When the procedure list is changed, Then plan v2 is created and the consent status becomes `INVALIDATED`.

### FR-SUR-004 — Approve surgery
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary, responsible surgeon)
- **Trigger:** Plan ready.
- **Preconditions:** Plan exists; approver holds a valid `SURGERY` qualification.
- **Inputs:** Decision (`APPROVED` / `NOT_RECOMMENDED` with a reason / `REFER`).
- **Behavior:** The system shall record the clinical approval of the plan version and move the case to `APPROVED`, which allows quotation and consent. `NOT_RECOMMENDED` closes the case with the reason. `REFER` triggers FR-MED-008.
- **Outputs → Post:** Case `APPROVED`/`CLOSED`.
- **Business Rules:** BR-MED-001, BR-SUR-001
- **Dependencies:** FR-STF-002
- **AC:**
  - AC1: Given an approver with an expired `SURGERY` qualification, Then the approval is refused.

### FR-SUR-005 — Record owner consent
- **Priority:** MUST · **Release:** R3 · **Status:** NEED VALIDATION · **Objective:** BO-07
- **Actors:** Pet Owner (primary); Veterinary Surgeon, Receptionist (secondary)
- **Trigger:** Approved plan and quotation presented.
- **Preconditions:** Case `APPROVED`; quotation version `SENT`.
- **Inputs:** Consent form template version (clinic-defined text), plan version, quotation version, contingency authorisation choices (e.g. "proceed with additional procedures up to X VND without contacting me" / "contact me first"), resuscitation preference, signer identity (owner or caregiver with consent scope), method (in-app e-signature, or a scanned signed paper form uploaded by staff), witness.
- **Behavior:** The system shall store an immutable consent bound to the plan version, quotation version and template version, and set the case to `CONSENTED`.
- **Outputs → Post:** Consent `VALID`; case `CONSENTED`.
- **Business Rules:** BR-SUR-001, BR-SUR-003, BR-SUR-006, BR-FIN-010
- **Dependencies:** FR-PAY-002
- **AC:**
  - AC1: Given a signer who is a caregiver without consent scope, Then the consent is refused.
- **Note:** The legal validity of electronic signatures for veterinary consent is NEED VALIDATION (OQ-04).

### FR-SUR-006 — Withdraw or amend consent
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Pet Owner (primary); Veterinary Surgeon (secondary)
- **Trigger:** The owner changes their mind or the plan changes.
- **Preconditions:** Consent `VALID`.
- **Inputs:** Withdrawal reason or new choices.
- **Behavior:** Before the surgery starts, the system shall set the consent to `WITHDRAWN`, put the case `ON_HOLD`, release or keep the reservation per staff decision, and start the deposit handling per policy (FR-SUR-013). After the start, a withdrawal is recorded as a communication event, and the surgeon documents the clinical handling.
- **Outputs → Post:** Consent `WITHDRAWN`.
- **Business Rules:** BR-SUR-004, BR-FIN-007
- **Dependencies:** FR-SUR-013
- **AC:**
  - AC1: Given consent withdrawn before the start, When the team tries to start the case, Then it is blocked.

### FR-SUR-007 — Schedule surgery
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon, Receptionist (primary)
- **Trigger:** Case `APPROVED` (tentative) or `CONSENTED` (confirmed).
- **Preconditions:** Team members capable and qualified; resources available.
- **Inputs:** Date and time, operating room, equipment, team assignments (responsible surgeon, anaesthesia responsible, assistants), recovery resource.
- **Behavior:** The system shall reserve the operating room, equipment, recovery cage and staff atomically. It marks the schedule `TENTATIVE` until the conditions in BR-SUR-001 are met, and then `CONFIRMED`.
- **Outputs → Post:** Case `SCHEDULED`.
- **Business Rules:** BR-SUR-001, BR-SUR-008, BR-SCH-001, BR-SCH-002
- **Dependencies:** FR-RES-003, FR-APT-011
- **AC:**
  - AC1: Given no valid consent, Then the schedule stays `TENTATIVE` and cannot be confirmed.

### FR-SUR-008 — Readiness (pre-surgery safety) checklist
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon, Veterinary Technician (primary)
- **Trigger:** Day of surgery.
- **Preconditions:** Case `SCHEDULED` (confirmed); pet checked in.
- **Inputs:** Clinic-defined checklist items (e.g. identity confirmed, consent verified, fasting confirmed, pre-op results reviewed, equipment checked), each confirmed by a named person.
- **Behavior:** The system shall verify, at the moment of start, that the consent is still valid, the required pre-op results are released and reviewed, the deposit condition is met or waived, and every mandatory item is confirmed. It blocks the start otherwise. An emergency override is restricted to the responsible surgeon with a reason.
- **Outputs → Post:** Case `READY`.
- **Business Rules:** BR-SUR-002
- **Dependencies:** FR-LAB-007
- **AC:**
  - AC1: Given a pre-op result corrected after review, Then the "results reviewed" item resets and the start is blocked until it is re-confirmed.

### FR-SUR-009 — Anaesthesia record
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinarian with anaesthesia duty, Veterinary Technician (primary)
- **Trigger:** Induction.
- **Preconditions:** Case `READY` or `IN_SURGERY`.
- **Inputs:** Drugs administered (item, batch, dose, time, route), monitoring entries at clinic-defined intervals (vital parameters configured by the clinic), events, recovery start time.
- **Behavior:** The system shall record a time-stamped anaesthesia log, deduct stock for drugs, and alert when a monitoring interval is missed. Entries are append-only; a correction is a new entry referencing the original.
- **Outputs → Post:** AnesthesiaRecord.
- **Business Rules:** BR-SUR-010, BR-INV-002, BR-DAT-001
- **Dependencies:** FR-SUR-011
- **AC:**
  - AC1: Given a monitoring interval of N minutes (clinic-defined) missed, Then a visual alert is shown on the case screen.

### FR-SUR-010 — Operation record
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary)
- **Trigger:** Surgery start and end.
- **Preconditions:** Case `READY`.
- **Inputs:** Start and end times, procedures performed (may differ from the plan), findings, technique notes, specimens sent to lab, complications, intra-operative changes (FR-SUR-012).
- **Behavior:** The system shall set the case `IN_SURGERY` at the start and `POST_OP` at the end, and record the operation details. Signing by the responsible surgeon finalizes the record. Later changes are addenda.
- **Outputs → Post:** OperationRecord `FINALIZED`.
- **Business Rules:** BR-SUR-005, BR-DAT-001
- **Dependencies:** FR-LAB-002
- **AC:**
  - AC1: Given the case ended, Then its status is `POST_OP` (not discharged).

### FR-SUR-011 — Record consumables and drugs actually used
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Veterinary Technician (primary); Inventory Staff (secondary)
- **Trigger:** During and after surgery.
- **Preconditions:** Case `IN_SURGERY` or `POST_OP`.
- **Inputs:** Items, batches, quantities.
- **Behavior:** The system shall deduct the actual quantities exactly once, release any remaining planned reservations, create charge lines from the actual use, and compare them with the accepted quotation (BR-SUR-007).
- **Outputs → Post:** Stock movements; charges; variance report.
- **Business Rules:** BR-INV-002, BR-INV-003, BR-SUR-007, BR-FIN-011
- **Dependencies:** FR-INV-005, FR-INV-006
- **AC:**
  - AC1: Given actual charges exceeding the quotation by more than the threshold, Then the case shows "owner notification required" before the invoice can be issued.

### FR-SUR-012 — Handle intra-operative plan changes
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary); Receptionist, Pet Owner (secondary)
- **Trigger:** An unexpected finding requires a different or additional procedure.
- **Preconditions:** Case `IN_SURGERY`.
- **Inputs:** Proposed change, cost impact, contact attempts (time, channel, result), decision basis (owner verbal consent / pre-authorised contingency / clinical necessity when the owner is unreachable).
- **Behavior:** The system shall record the change event with its decision basis and contact log. It applies the pre-authorised contingency limits automatically and flags decisions outside those limits for post-operative owner communication.
- **Outputs → Post:** Change event; plan "as performed" differs from the plan version.
- **Business Rules:** BR-SUR-006
- **Dependencies:** FR-SUR-005
- **AC:**
  - AC1: Given an additional procedure within the pre-authorised limit, Then it is recorded as "authorised by contingency clause" without a new consent.

### FR-SUR-013 — Postpone or cancel surgery
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon, Receptionist (primary); Pet Owner (secondary)
- **Trigger:** Clinical reason, unmet readiness, owner request, or resource or staff unavailability.
- **Preconditions:** Case not `IN_SURGERY` or terminal.
- **Inputs:** Postpone or cancel, reason category (clinical / owner / clinic-operational), new date.
- **Behavior:** The system shall release or move the reservations. Deposit handling: a clinic-operational or clinical cause leads to the deposit being carried over or fully refunded at the owner's choice; an owner cause follows the policy. On cancellation it releases planned stock reservations; consumed items stay charged per policy.
- **Outputs → Post:** Case `POSTPONED` (back to `APPROVED`/`CONSENTED`) or `CANCELLED`.
- **Business Rules:** BR-FIN-007, BR-INV-007
- **Dependencies:** FR-PAY-010, FR-RES-003
- **AC:**
  - AC1: Given a postponement for a clinic reason, Then the owner is offered "carry over deposit" or "full refund".

### FR-SUR-014 — Monitor recovery
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Technician, Veterinarian (primary)
- **Trigger:** Case `POST_OP`.
- **Preconditions:** Recovery resource assigned.
- **Inputs:** Monitoring entries at the clinic-defined frequency, medication administrations (FR-RX-005), observations, escalation events.
- **Behavior:** The system shall maintain the RecoveryLog, alert on missed checks, and allow the recovery to span several days within the surgery case.
- **Outputs → Post:** Case `IN_RECOVERY`.
- **Business Rules:** BR-SUR-005, BR-SUR-010
- **Dependencies:** FR-RX-005
- **AC:**
  - AC1: Given a missed check, Then the responsible vet is alerted.

### FR-SUR-015 — Approve discharge and hand over
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinarian/Surgeon (primary); Receptionist, Pet Owner (secondary)
- **Trigger:** The pet meets the discharge criteria.
- **Preconditions:** Case `IN_RECOVERY`.
- **Inputs:** Clinic-defined discharge criteria checklist, post-op instructions, discharge prescription (FR-RX-001), follow-up appointments (FR-MED-007), handover person.
- **Behavior:** The system shall require a vet sign-off on the criteria, generate the discharge summary for the owner, schedule post-op reminders, and record the handover. The surgery ending does **not** imply discharge.
- **Outputs → Post:** Case `DISCHARGED`.
- **Business Rules:** BR-SUR-005, BR-GRM-007
- **Dependencies:** FR-RX-001, FR-MED-007, FR-NOT-002
- **AC:**
  - AC1: Given an unchecked mandatory criterion, Then discharge is refused.

### FR-SUR-016 — Transition to continued care
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinarian/Surgeon (primary)
- **Trigger:** The pet needs care beyond the clinic's recovery capability.
- **Preconditions:** Case `IN_RECOVERY`.
- **Inputs:** Destination (another facility via referral; this clinic's continued recovery with extension; home with intensive follow-up), summary.
- **Behavior:** The system shall close the case as `TRANSFERRED` with a referral (FR-MED-008), or extend the recovery with reason and a cost update notice to the owner.
- **Outputs → Post:** Case `TRANSFERRED` or still `IN_RECOVERY`.
- **Business Rules:** BR-SUR-005, BR-FIN-011
- **Dependencies:** FR-MED-008
- **AC:**
  - AC1: Given a transfer, Then the referral letter includes the operation and anaesthesia summaries.

### FR-SUR-017 — Record serious adverse event or death
- **Priority:** MUST · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary); Branch Manager, Pet Owner (secondary)
- **Trigger:** A serious complication or death at any stage.
- **Preconditions:** Case exists.
- **Inputs:** Event, time, actions, outcome, people informed, time the owner was informed.
- **Behavior:** The system shall record the event (append-only). For death it sets the case `DECEASED` and triggers FR-MED-013 and FR-PET-009. It opens an internal case-review task for the Branch Manager. Invoicing remains possible but is never automatic; the cashier must confirm the charges.
- **Outputs → Post:** Adverse event; review task.
- **Business Rules:** BR-SUR-009, BR-FIN-001
- **Dependencies:** FR-MED-013
- **AC:**
  - AC1: Given death recorded, Then no automated payment-reminder message is sent to the owner for this case.

### FR-SUR-018 — Surgery report and owner summary
- **Priority:** SHOULD · **Release:** R3 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Veterinary Surgeon (primary); Pet Owner (secondary)
- **Trigger:** Discharge or transfer.
- **Preconditions:** Operation record finalized.
- **Inputs:** –
- **Behavior:** The system shall generate a staff report (full) and an owner summary (procedures, key findings, instructions) and publish the summary to the owner portal.
- **Outputs → Post:** PDFs.
- **Business Rules:** BR-SEC-007
- **Dependencies:** FR-SUR-010
- **AC:**
  - AC1: Given the owner portal, Then the owner sees the summary but not the anaesthesia log details unless the clinic shares them.
