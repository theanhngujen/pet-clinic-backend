# Use Case Specifications

| Field | Value |
|---|---|
| Document ID | PHSMS-10-SPEC |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Use Case Catalog](use-case-catalog.md), [05 FRs](../05-functional-requirements/README.md), [06 BRs](../06-business-rules/README.md), [11 State Machines](../11-state-machines.md) |

**Template notes:**
- *Scope* is "PHSMS" plus the module.
- *Stakeholders* lists interests beyond the actors.
- Steps refer to FRs; validations are defined in the BRs, not repeated here.
- Alternative flows are labelled `nA`; exception flows are labelled `nE`.

---

## UC-APT-01 Book Multi-Service Appointment
- **Goal:** The owner secures a feasible time for one or more services for one pet. · **Scope:** PHSMS – APT
- **Primary:** Pet Owner (or Authorized Caregiver with book scope; or Receptionist on the phone) · **Supporting:** Payment Gateway, System Scheduler
- **Stakeholders:** Branch (utilisation, deposits), staff (realistic plan)
- **Trigger:** The owner starts a booking. · **Preconditions:** Owner verified; pet active; branch verified and open.
- **Main success scenario:**
  1. The owner selects the branch, pet, services and preferred date.
  2. The system computes candidate plans (FR-APT-002).
  3. The owner chooses a plan.
  4. The system holds all reservations atomically and creates the appointment with a policy snapshot and price estimate (FR-APT-003, FR-APT-004, FR-SVC-008).
  5. If a deposit is required, the owner pays online (UC-PAY-02) within the hold time.
  6. The system confirms (auto) or sets REQUESTED (manual).
  7. The system sends a confirmation (FR-NOT-001).
- **Alternative flows:**
  - 1A: The receptionist books for the owner; the deposit is recorded offline.
  - 3A: The owner selects a specific vet and only that vet's slots are shown.
  - 6A: Manual confirmation leads to UC-APT-02.
- **Exception flows:**
  - 4E: A hold conflict means nothing is created and the plans are refreshed (BR-SCH-001).
  - 5E: The hold expires, so the appointment becomes EXPIRED. A later payment follows BR-FIN-008.
  - 2E: No feasible plan, so the reasons are shown and other dates are suggested.
  - 1E: The pet has an overlapping appointment (BR-SCH-009).
- **Postconditions:** The appointment is CONFIRMED, REQUESTED or PENDING_PAYMENT, with reservations HELD or CONFIRMED. On failure, nothing is persisted.
- **Business Rules:** BR-SCH-001, BR-SCH-003, BR-SCH-004, BR-SCH-005, BR-SCH-008, BR-SCH-009, BR-ORG-003, BR-FIN-007, BR-FIN-008
- **Related FR:** FR-APT-002, FR-APT-003, FR-APT-004, FR-SVC-008, FR-PAY-006, FR-PAY-007, FR-NOT-001
- **Special requirements:** NFR-PERF-01, NFR-CON-01.

## UC-APT-02 Confirm Appointment
- **Goal:** Staff accepts or declines a requested booking. · **Scope:** PHSMS – APT
- **Primary:** Receptionist · **Supporting:** Pet Owner · **Stakeholders:** Branch Manager
- **Trigger:** An appointment is REQUESTED. · **Preconditions:** Holds are still valid.
- **Main success scenario:**
  1. The receptionist opens the pending list.
  2. The receptionist reviews the pet's alerts and the plan.
  3. The receptionist confirms.
  4. The system converts holds to confirmed reservations and notifies the owner (FR-APT-005).
- **Alternative flows:**
  - 3A: The receptionist proposes another time (reschedule via FR-APT-006), and the owner accepts.
- **Exception flows:**
  - 3E: Reject with a reason. The holds are released and the deposit is fully refunded (FR-PAY-010).
  - 1E: The confirmation deadline passes, so the system rejects automatically (SM-01).
- **Postconditions:** CONFIRMED or REJECTED.
- **Business Rules:** BR-SCH-005, BR-FIN-007 · **Related FR:** FR-APT-005, FR-APT-006, FR-PAY-010, FR-NOT-001 · **Special requirements:** –

## UC-APT-03 Check-in Pet
- **Goal:** Record the arrival and start the visit. · **Scope:** PHSMS – APT
- **Primary:** Receptionist · **Supporting:** Pet Owner · **Stakeholders:** Performing staff
- **Trigger:** The pet arrives. · **Preconditions:** Appointment CONFIRMED for today.
- **Main success scenario:**
  1. The receptionist finds the appointment (by phone, name or QR).
  2. The receptionist confirms the pet details and weight.
  3. The receptionist confirms the item list with the owner.
  4. The system creates the ServiceOrder and items, and queues the pet (FR-APT-009, FR-APT-010).
- **Alternative flows:**
  - 3A: The owner drops an item, which is cancelled and its reservation released.
  - 3B: The owner adds an item, which goes through the add-item approval (FR-APT-012).
  - 1A: Early arrival per policy.
- **Exception flows:**
  - 1E: A late arrival beyond the grace period needs staff confirmation and re-planning (BR-SCH-012).
  - 2E: A weight change alters the price tier, so the owner is informed (BR-FIN-012).
  - 4E: The assigned staff member is unavailable, so the item is flagged for reassignment (BR-SCH-013).
- **Postconditions:** Appointment CHECKED_IN; ServiceOrder OPEN.
- **Business Rules:** BR-SCH-007, BR-SCH-012, BR-SCH-013, BR-FIN-012 · **Related FR:** FR-APT-009, FR-APT-010, FR-APT-012, FR-PET-004 · **Special requirements:** NFR-USA-01.

## UC-MED-01 Perform Medical Examination
- **Goal:** Assess the pet, document the care and plan the next steps. · **Scope:** PHSMS – MED
- **Primary:** Veterinarian · **Supporting:** Veterinary Technician · **Stakeholders:** Pet Owner (instructions), Cashier (charges)
- **Trigger:** The exam item is called from the queue. · **Preconditions:** ServiceOrder OPEN; vet qualified.
- **Main success scenario:**
  1. The technician records intake and vitals (FR-MED-001).
  2. The vet opens the encounter and reviews the history (FR-MED-002, FR-MED-012).
  3. The vet records SOAP notes (FR-MED-003).
  4. The vet records diagnoses (FR-MED-004).
  5. The vet records procedures performed (FR-MED-005).
  6. The vet orders lab tests, a prescription or a surgery request as needed (extensions).
  7. The vet sets the follow-up (FR-MED-007).
  8. The vet finalizes with an owner summary (FR-MED-010).
- **Alternative flows:**
  - 6A: Lab results are pending, so the vet finalizes now and reviews in a later encounter or addendum.
  - 6B: Referral (FR-MED-008).
  - 4A: The vet links the encounter to an episode (FR-MED-006).
- **Exception flows:**
  - 3E: Edit conflict (BR-DAT-006).
  - 5E: Insufficient stock for a consumable, so the vet chooses an alternative or skips (BR-INV-001).
  - 8E: Mandatory fields are missing.
  - Any step: the pet dies (FR-MED-013).
- **Postconditions:** Encounter FINALIZED; charges added; follow-up recorded.
- **Business Rules:** BR-MED-001, BR-MED-002, BR-MED-004, BR-MED-006, BR-MED-008, BR-DAT-006 · **Related FR:** FR-MED-001, FR-MED-002, FR-MED-003, FR-MED-004, FR-MED-005, FR-MED-007, FR-MED-010, FR-MED-012 · **Special requirements:** Autosave; NFR-PERF-02.

## UC-VAC-01 Perform Vaccination
- **Goal:** Give a due vaccine safely and record it with traceability. · **Scope:** PHSMS – VAC
- **Primary:** Veterinarian · **Supporting:** Veterinary Technician · **Stakeholders:** Owner, regulators (rabies)
- **Trigger:** The vaccination item is called. · **Preconditions:** Plan active or ad-hoc vaccine ordered; stock exists.
- **Main success scenario:**
  1. Screening is recorded (includes UC-MED-01, lightweight).
  2. The vet decides ELIGIBLE (FR-VAC-004).
  3. The system proposes a batch by FEFO.
  4. The vet or technician administers and records the product, batch, site and time (FR-VAC-005).
  5. Stock is issued once.
  6. Observation is recorded (FR-VAC-008).
  7. The system updates the plan and the next due dates (FR-VAC-007).
- **Alternative flows:**
  - 2A: POSTPONE, so the item is NOT_PERFORMED and a new due date is set.
  - 2B: DECLINE_BY_OWNER, so an informed-refusal note is recorded.
  - 4A: Drawn from an open multi-dose vial (FR-VAC-012).
- **Exception flows:**
  - 3E: The batch is expired or recalled, so it is refused (BR-VAC-001).
  - 3E2: No stock, so the vet chooses an alternative product or reschedules (SC-03).
  - 6E: An adverse reaction is recorded and alerts are raised.
- **Postconditions:** VaccinationRecord VERIFIED; dose SATISFIED; stock decreased.
- **Business Rules:** BR-VAC-001, BR-VAC-002, BR-VAC-005, BR-VAC-007, BR-VAC-008, BR-INV-002, BR-INV-004 · **Related FR:** FR-VAC-004, FR-VAC-005, FR-VAC-007, FR-VAC-008, FR-VAC-012, FR-INV-010 · **Special requirements:** NFR-REL-01.

## UC-VAC-02 Recall Vaccine Batch
- **Goal:** Stop the use of a defective batch and follow up with affected pets. · **Scope:** PHSMS – VAC/INV
- **Primary:** Inventory Staff · **Supporting:** Branch Manager, Veterinarian, Pet Owner · **Stakeholders:** Regulators
- **Trigger:** A recall notice is received. · **Preconditions:** The batch exists in the organization.
- **Main success scenario:**
  1. Staff marks the batch RECALLED with a reason (FR-INV-012).
  2. The system blocks the batch organization-wide.
  3. The system lists the administrations (FR-INV-013).
  4. The system creates per-pet follow-ups for the vets (FR-VAC-009).
  5. A vet approves the owner notification template.
  6. Owners are notified.
  7. Each follow-up is closed with a vet decision.
- **Alternative flows:**
  - 1A: Quarantine first (QUARANTINED), then either a release or a recall.
- **Exception flows:**
  - 6E: Notification fails, so the pet is added to the call list (FR-NOT-005).
  - 3E: Pets in another organization received the same manufacturer batch. That is out of the organization's scope; the system does not cross tenants (BR-SEC-001).
- **Postconditions:** The batch is non-issuable; recall case with follow-ups.
- **Business Rules:** BR-VAC-006, BR-INV-005, BR-SEC-001 · **Related FR:** FR-INV-012, FR-INV-013, FR-VAC-009, FR-NOT-001, FR-NOT-005 · **Special requirements:** Recall notices to the platform level are out of scope (RRI-12).

## UC-RX-01 Create Prescription
- **Goal:** Issue a safe, unambiguous prescription. · **Scope:** PHSMS – RX
- **Primary:** Veterinarian · **Supporting:** – · **Stakeholders:** Owner, technician who dispenses
- **Trigger:** The treatment plan needs medication. · **Preconditions:** Encounter or surgery case open; prescriber qualified.
- **Main success scenario:**
  1. The vet adds lines (FR-RX-001).
  2. The system checks allergies (FR-RX-002).
  3. The vet issues the prescription (FR-RX-003).
  4. The system makes it owner-visible and printable (FR-RX-006).
- **Alternative flows:**
  - 1A: External product (free text), to be dispensed externally.
  - 3A: Cancel and replace.
- **Exception flows:**
  - 2E: Allergy match, so an override reason is required.
  - 3E: The prescriber's qualification expired, so the prescription is refused.
- **Postconditions:** Prescription ISSUED.
- **Business Rules:** BR-MED-001, BR-MED-005, BR-MED-006, BR-RX-001 · **Related FR:** FR-RX-001, FR-RX-002, FR-RX-003, FR-RX-006 · **Special requirements:** No dose calculation by the system.

## UC-RX-02 Dispense Medication
- **Goal:** Hand over the prescribed medication with correct stock and charges. · **Scope:** PHSMS – RX/INV
- **Primary:** Veterinary Technician · **Supporting:** Veterinarian, Cashier · **Stakeholders:** Inventory Staff
- **Trigger:** Owner pick-up. · **Preconditions:** Prescription ISSUED or PARTIALLY_DISPENSED, and within validity.
- **Main success scenario:**
  1. The technician opens the prescription.
  2. The system proposes FEFO batches.
  3. The technician confirms the quantities per line.
  4. The system issues stock once per line and adds charges (FR-RX-004).
- **Alternative flows:**
  - 3A: Partial dispense; the remaining quantity is marked "to fill later or externally".
- **Exception flows:**
  - 3E: Over-dispense is refused (BR-RX-002).
  - 4E: A batch becomes recalled during the process, so it is re-validated and refused (BR-INV-005).
  - 1E: The prescription is expired (BR-RX-005).
- **Postconditions:** PARTIALLY_DISPENSED or DISPENSED.
- **Business Rules:** BR-RX-002, BR-RX-003, BR-RX-005, BR-INV-001, BR-INV-004, BR-INV-005 · **Related FR:** FR-RX-004, FR-INV-005, FR-INV-010 · **Special requirements:** NFR-DI-01.

## UC-GRM-01 Perform Grooming Service
- **Goal:** Groom the pet safely with agreed scope and price. · **Scope:** PHSMS – GRM
- **Primary:** Groomer · **Supporting:** Pet Owner, Receptionist, Veterinarian · **Stakeholders:** Branch Manager
- **Trigger:** The grooming item is called. · **Preconditions:** ServiceOrder OPEN; groomer capable.
- **Main success scenario:**
  1. The groomer completes the assessment with photos (FR-GRM-001).
  2. The price is confirmed (FR-GRM-002).
  3. The groomer works through the checklist (FR-GRM-003).
  4. The groomer completes with after-photos (FR-GRM-005).
  5. The owner is notified.
  6. Handover (FR-GRM-008).
- **Alternative flows:**
  - 3A: An add-on is approved (FR-GRM-004).
  - 3B: An add-on is declined, so the original scope continues.
- **Exception flows:**
  - 3E: An incident leads to a pause and possibly a vet exam (FR-GRM-006).
  - 3E2: The pet does not cooperate, so the item is aborted with a partial charge (FR-GRM-007).
  - 6E: An unauthorised pick-up person (BR-GRM-007).
- **Postconditions:** GroomingRecord HANDED_OVER; item terminal.
- **Business Rules:** BR-GRM-001, BR-GRM-002, BR-GRM-003, BR-GRM-004, BR-GRM-005, BR-GRM-006, BR-GRM-007 · **Related FR:** FR-GRM-001, FR-GRM-002, FR-GRM-003, FR-GRM-004, FR-GRM-005, FR-GRM-006, FR-GRM-007, FR-GRM-008 · **Special requirements:** Photo privacy (NFR-SEC-07).

## UC-HTL-01 Reserve Boarding Room
- **Goal:** Secure kennel capacity for a date range. · **Scope:** PHSMS – HTL
- **Primary:** Pet Owner · **Supporting:** Receptionist, Payment Gateway · **Stakeholders:** Boarding Staff
- **Trigger:** The owner requests a stay. · **Preconditions:** Branch offers boarding; pet active.
- **Main success scenario:**
  1. The owner enters the dates and the pet.
  2. The system shows available types with estimates (FR-HTL-002).
  3. The owner selects a type.
  4. The system holds capacity per night, creates the quotation and runs the eligibility pre-check as a warning (FR-HTL-003, FR-HTL-004).
  5. The owner pays the deposit.
  6. The reservation is CONFIRMED.
- **Alternative flows:**
  - 3A: Add-on services (a bath before check-out).
  - 5A: No deposit required.
- **Exception flows:**
  - 4E: Lost race for the last kennel, so the options are refreshed.
  - 5E: The hold expires.
  - 4E2: Eligibility gaps are shown, with an offer to book a vaccination before the stay.
- **Postconditions:** Reservation CONFIRMED; quotation ACCEPTED (by paying the deposit or by explicit acceptance).
- **Business Rules:** BR-HTL-001, BR-HTL-002, BR-HTL-010, BR-SCH-004, BR-FIN-007, BR-FIN-010 · **Related FR:** FR-HTL-002, FR-HTL-003, FR-HTL-004, FR-PAY-001, FR-PAY-008 · **Special requirements:** NFR-CON-01.

## UC-HTL-02 Check-in Boarding
- **Goal:** Admit the pet with its documented condition, belongings and instructions. · **Scope:** PHSMS – HTL
- **Primary:** Boarding Staff · **Supporting:** Receptionist, Pet Owner · **Stakeholders:** Veterinarian
- **Trigger:** The pet arrives. · **Preconditions:** Reservation CONFIRMED.
- **Main success scenario:**
  1. Eligibility check, which blocks if unmet (FR-HTL-004).
  2. Select a READY kennel.
  3. Record weight, belongings, care instructions, emergency contact and emergency-care consent (FR-HTL-005).
  4. The system creates the stay, the ServiceOrder and the care plan.
- **Alternative flows:**
  - 1A: A manager override or vet exemption with a reason.
  - 1B: A vaccination is added to the same visit before admission.
- **Exception flows:**
  - 2E: No READY kennel of the type, so cleaning is expedited or the pet is moved to another type with consent.
  - 3E: The owner refuses emergency consent, so "contact first" is recorded.
- **Postconditions:** Stay IN_STAY; kennel OCCUPIED.
- **Business Rules:** BR-HTL-002, BR-HTL-003, BR-HTL-004, BR-HTL-006 · **Related FR:** FR-HTL-004, FR-HTL-005, FR-HTL-006 · **Special requirements:** –

## UC-HTL-03 Record Daily Care
- **Goal:** Document the care given and detect problems early. · **Scope:** PHSMS – HTL
- **Primary:** Boarding Staff · **Supporting:** Veterinary Technician, Veterinarian, Pet Owner · **Stakeholders:** Branch Manager
- **Trigger:** A care task becomes due. · **Preconditions:** Stay IN_STAY.
- **Main success scenario:**
  1. Staff opens the due tasks.
  2. Staff records feeding, medication, exercise and observations (FR-HTL-006).
  3. Staff optionally posts an update to the owner (FR-HTL-007).
- **Alternative flows:**
  - 2A: A spa add-on is requested, so a grooming item is added (UC-GRM-01).
- **Exception flows:**
  - 2E: A medication task is overdue, so the shift lead is alerted.
  - 2E2: Abnormal observations lead to escalation (FR-HTL-008) and possibly isolation (FR-HTL-009).
- **Postconditions:** Care log updated.
- **Business Rules:** BR-HTL-005, BR-HTL-006, BR-HTL-011, BR-GRM-005 · **Related FR:** FR-HTL-006, FR-HTL-007, FR-HTL-008, FR-HTL-009 · **Special requirements:** Tablet-friendly (NFR-USA-03).

## UC-HTL-04 Extend Boarding Stay
- **Goal:** Lengthen a stay without overbooking. · **Scope:** PHSMS – HTL
- **Primary:** Pet Owner · **Supporting:** Receptionist · **Stakeholders:** Other customers with reservations
- **Trigger:** An extension request. · **Preconditions:** Stay IN_STAY or reservation CONFIRMED.
- **Main success scenario:**
  1. The owner requests a new check-out date.
  2. The system checks the current kennel (FR-HTL-010).
  3. Capacity is available, so the stay is extended and the quotation updated.
  4. The owner is notified.
- **Alternative flows:**
  - 2A: The current kennel is booked but another kennel of the same type is free, so the extension includes a kennel move (FR-HTL-009).
  - 2B: Only another type is free, so the owner accepts the price difference.
- **Exception flows:**
  - 2E: No capacity anywhere, so the extension is refused and another branch is suggested (SC-17).
- **Postconditions:** Stay extended, or unchanged.
- **Business Rules:** BR-HTL-001, BR-HTL-007 · **Related FR:** FR-HTL-010, FR-HTL-009, FR-PAY-001 · **Special requirements:** NFR-CON-01.

## UC-HTL-05 Check-out Boarding
- **Goal:** Hand back the pet and settle the actual charges. · **Scope:** PHSMS – HTL/PAY
- **Primary:** Receptionist · **Supporting:** Boarding Staff, Pet Owner, Cashier · **Stakeholders:** Branch Manager
- **Trigger:** Pick-up. · **Preconditions:** Stay IN_STAY or OVERDUE.
- **Main success scenario:**
  1. The system computes the nights and fees (FR-HTL-011).
  2. Belongings are reconciled.
  3. The pick-up person is verified.
  4. The invoice is issued net of the deposit (FR-HTL-012, UC-PAY-01).
  5. Payment.
  6. The kennel becomes NEEDS_CLEANING (FR-HTL-014).
- **Alternative flows:**
  - 1A: Early check-out releases nights per policy.
  - 5A: Payment later (policy permitting).
- **Exception flows:**
  - 2E: Missing belongings, so an incident is recorded.
  - 3E: Unauthorised person, so the handover is refused.
- **Postconditions:** Stay CHECKED_OUT.
- **Business Rules:** BR-HTL-004, BR-HTL-008, BR-HTL-010, BR-GRM-007, BR-FIN-001 · **Related FR:** FR-HTL-011, FR-HTL-012, FR-HTL-014, FR-PAY-003 · **Special requirements:** –

## UC-LAB-01 Request Laboratory Test
- **Goal:** Order the needed tests with correct sample requirements. · **Scope:** PHSMS – LAB
- **Primary:** Veterinarian · **Supporting:** – · **Stakeholders:** Lab Technician, Owner (cost)
- **Trigger:** A diagnostic need. · **Preconditions:** Encounter or surgery case open.
- **Main success scenario:**
  1. The vet selects tests or panels, priority and location.
  2. The system derives the samples (FR-LAB-002).
  3. Charges are added after approval if needed.
  4. The order becomes ORDERED.
- **Alternative flows:**
  - 1A: External lab.
  - 1B: Pre-operative panel from the surgery case.
- **Exception flows:**
  - 3E: The owner declines the cost, so the order is cancelled and the refusal noted (FR-LAB-012).
- **Postconditions:** LabOrder ORDERED.
- **Business Rules:** BR-LAB-007, BR-MED-008 · **Related FR:** FR-LAB-002, FR-LAB-012, FR-APT-012 · **Special requirements:** –

## UC-LAB-02 Manage Laboratory Sample
- **Goal:** Collect, track and accept or reject samples. · **Scope:** PHSMS – LAB
- **Primary:** Laboratory Technician · **Supporting:** Veterinary Technician · **Stakeholders:** Ordering vet
- **Trigger:** Collection. · **Preconditions:** Order ORDERED.
- **Main success scenario:**
  1. Collect the sample and print the label (FR-LAB-003).
  2. Receive it at the bench.
  3. Accept it (FR-LAB-004).
- **Alternative flows:**
  - 1A: One sample is allocated to several tests.
  - 2A: Sent to an external lab (IN_TRANSIT).
- **Exception flows:**
  - 3E: Reject with a reason, then recollection.
  - 2E: Lost in transit.
- **Postconditions:** Sample ACCEPTED (or a recollection is pending).
- **Business Rules:** BR-LAB-002, BR-LAB-007 · **Related FR:** FR-LAB-003, FR-LAB-004 · **Special requirements:** Labels contain no personal data (BR-SEC-012).

## UC-LAB-03 Verify Laboratory Result
- **Goal:** Release accurate results. · **Scope:** PHSMS – LAB
- **Primary:** Veterinarian (or a verifier with LAB_VERIFIER) · **Supporting:** Laboratory Technician · **Stakeholders:** Owner, surgeon
- **Trigger:** Results entered. · **Preconditions:** Item RESULTED.
- **Main success scenario:**
  1. The technician enters the values; the system flags them (FR-LAB-005).
  2. The verifier reviews the flags and attempts.
  3. The verifier verifies and releases (FR-LAB-007).
  4. The result is published.
- **Alternative flows:**
  - 2A: A rerun is requested (FR-LAB-006).
- **Exception flows:**
  - 1E: A critical value needs an immediate acknowledgement.
  - 3E: Self-verification is not allowed, so another verifier is needed.
- **Postconditions:** Result RELEASED.
- **Business Rules:** BR-LAB-001, BR-LAB-004, BR-LAB-006 · **Related FR:** FR-LAB-005, FR-LAB-006, FR-LAB-007 · **Special requirements:** –

## UC-SUR-01 Create Surgery Request
- **Goal:** Start a surgical case with its pre-operative workup. · **Scope:** PHSMS – SUR
- **Primary:** Veterinarian · **Supporting:** Veterinary Surgeon · **Stakeholders:** Owner
- **Trigger:** An indication for surgery. · **Preconditions:** Encounter exists.
- **Main success scenario:**
  1. The vet creates the request (FR-SUR-001).
  2. The surgeon performs the pre-op assessment and orders pre-op labs (FR-SUR-002, UC-LAB-01).
- **Alternative flows:**
  - 1A: EMERGENCY urgency starts the emergency path.
- **Exception flows:**
  - 2E: The surgeon does not recommend surgery, so the case is CLOSED.
- **Postconditions:** Case UNDER_ASSESSMENT.
- **Business Rules:** BR-MED-001, BR-SUR-002 · **Related FR:** FR-SUR-001, FR-SUR-002, FR-LAB-002 · **Special requirements:** –

## UC-SUR-02 Approve Surgery
- **Goal:** Clinically approve a defined plan. · **Scope:** PHSMS – SUR
- **Primary:** Veterinary Surgeon · **Supporting:** Veterinarian (anaesthesia) · **Stakeholders:** Owner
- **Trigger:** Assessment complete. · **Preconditions:** `SURGERY` qualification valid.
- **Main success scenario:**
  1. The surgeon creates the plan with anaesthesia, team, resources and contingencies (FR-SUR-003).
  2. The surgeon approves (FR-SUR-004).
  3. The quotation is issued (FR-PAY-001).
- **Alternative flows:**
  - 2A: Refer to another facility.
- **Exception flows:**
  - 2E: The qualification has expired, so approval is refused.
- **Postconditions:** Case APPROVED; quotation SENT.
- **Business Rules:** BR-MED-001, BR-SUR-001, BR-SUR-008 · **Related FR:** FR-SUR-003, FR-SUR-004, FR-PAY-001 · **Special requirements:** –

## UC-SUR-03 Confirm Surgical Consent
- **Goal:** Obtain the owner's informed consent and financial acceptance. · **Scope:** PHSMS – SUR/PAY
- **Primary:** Pet Owner · **Supporting:** Veterinary Surgeon, Receptionist · **Stakeholders:** Branch (liability)
- **Trigger:** Plan and quotation presented. · **Preconditions:** Case APPROVED; quotation SENT.
- **Main success scenario:**
  1. The owner reviews the plan summary and quotation.
  2. The owner accepts the quotation (FR-PAY-002).
  3. The owner signs the consent with contingency choices (FR-SUR-005).
  4. The deposit is paid if required.
- **Alternative flows:**
  - 3A: Paper consent signed and uploaded by staff with a witness.
  - 3B: An authorised caregiver with consent scope signs.
- **Exception flows:**
  - 2E: The owner declines (SC-10).
  - 3E: The quotation has expired, so a re-quote is needed.
  - Later: the owner withdraws (FR-SUR-006, SC-11).
- **Postconditions:** Case CONSENTED; consent VALID.
- **Business Rules:** BR-SUR-001, BR-SUR-003, BR-SUR-004, BR-FIN-010 · **Related FR:** FR-PAY-002, FR-SUR-005, FR-SUR-006, FR-PAY-008 · **Special requirements:** E-signature validity (OQ-04).

## UC-SUR-04 Schedule Surgery
- **Goal:** Reserve the operating room, team, equipment and recovery capacity. · **Scope:** PHSMS – SUR/RES
- **Primary:** Veterinary Surgeon · **Supporting:** Receptionist · **Stakeholders:** Team members
- **Trigger:** Case APPROVED or CONSENTED. · **Preconditions:** Resources configured.
- **Main success scenario:**
  1. Select the date, operating room, team and equipment.
  2. The system reserves them atomically (FR-SUR-007).
  3. The schedule is TENTATIVE until BR-SUR-001 holds, then CONFIRMED.
  4. Soft stock reservation of the planned consumables (FR-INV-006).
- **Alternative flows:**
  - 1A: Tentative booking before consent.
- **Exception flows:**
  - 2E: Resource conflict.
  - 2E2: The team member lacks the qualification.
  - Later: equipment failure (FR-RES-004).
- **Postconditions:** Case SCHEDULED.
- **Business Rules:** BR-SUR-001, BR-SUR-008, BR-SCH-001, BR-SCH-002 · **Related FR:** FR-SUR-007, FR-RES-003, FR-INV-006 · **Special requirements:** NFR-CON-01.

## UC-SUR-05 Perform Surgery
- **Goal:** Carry out and document the surgery safely. · **Scope:** PHSMS – SUR
- **Primary:** Veterinary Surgeon · **Supporting:** Veterinary Technician, Veterinarian (anaesthesia) · **Stakeholders:** Owner
- **Trigger:** Scheduled time. · **Preconditions:** Case SCHEDULED (confirmed); pet checked in.
- **Main success scenario:**
  1. Readiness checklist (FR-SUR-008).
  2. Start (IN_SURGERY).
  3. Anaesthesia log (FR-SUR-009).
  4. Operation record (FR-SUR-010).
  5. Consumables (FR-SUR-011).
  6. End (POST_OP).
- **Alternative flows:**
  - 4A: An intra-operative change within the contingency (FR-SUR-012).
- **Exception flows:**
  - 1E: Readiness fails, so the case is postponed (FR-SUR-013).
  - 4E: A change outside the contingency, so contact attempts are logged.
  - Any step: death (FR-SUR-017).
- **Postconditions:** Case POST_OP; records finalized.
- **Business Rules:** BR-SUR-002, BR-SUR-005, BR-SUR-006, BR-SUR-007, BR-SUR-010, BR-INV-002 · **Related FR:** FR-SUR-008, FR-SUR-009, FR-SUR-010, FR-SUR-011, FR-SUR-012, FR-SUR-013, FR-SUR-017 · **Special requirements:** Time-stamped entries; usable on a tablet in the operating room.

## UC-SUR-06 Monitor Recovery
- **Goal:** Monitor the patient until discharge or transfer. · **Scope:** PHSMS – SUR
- **Primary:** Veterinary Technician · **Supporting:** Veterinarian · **Stakeholders:** Owner
- **Trigger:** Case POST_OP. · **Preconditions:** Recovery resource reserved.
- **Main success scenario:**
  1. Monitoring entries at the clinic-defined frequency (FR-SUR-014).
  2. Medication administrations (FR-RX-005).
  3. Owner updates.
- **Alternative flows:**
  - 1A: Recovery spans several days.
- **Exception flows:**
  - 1E: A missed check raises an alert.
  - 1E2: Deterioration leads to vet escalation, transfer (FR-SUR-016) or death (FR-SUR-017).
- **Postconditions:** Case IN_RECOVERY with a log.
- **Business Rules:** BR-SUR-005, BR-SUR-010 · **Related FR:** FR-SUR-014, FR-RX-005, FR-SUR-016 · **Special requirements:** –

## UC-SUR-07 Approve Discharge
- **Goal:** Release the pet only when the criteria are met, with instructions. · **Scope:** PHSMS – SUR
- **Primary:** Veterinary Surgeon (or Veterinarian) · **Supporting:** Receptionist, Pet Owner · **Stakeholders:** Cashier
- **Trigger:** Recovery is progressing. · **Preconditions:** Case IN_RECOVERY.
- **Main success scenario:**
  1. The vet completes the discharge criteria checklist.
  2. The vet issues the discharge prescription and follow-ups.
  3. The system generates the owner summary (FR-SUR-015, FR-SUR-018).
  4. Handover to an authorised person.
  5. Invoice with variance disclosure.
- **Alternative flows:**
  - 1A: Transfer to another facility instead (FR-SUR-016).
- **Exception flows:**
  - 1E: A criterion is unmet, so discharge is refused.
  - 4E: Unauthorised pick-up person.
- **Postconditions:** Case DISCHARGED or TRANSFERRED.
- **Business Rules:** BR-SUR-005, BR-SUR-007, BR-GRM-007 · **Related FR:** FR-SUR-015, FR-SUR-016, FR-SUR-018, FR-RX-001, FR-MED-007 · **Special requirements:** –

## UC-PAY-01 Generate Invoice
- **Goal:** Produce an accurate bill from the work performed. · **Scope:** PHSMS – PAY
- **Primary:** Cashier · **Supporting:** Receptionist · **Stakeholders:** Owner, Branch Manager
- **Trigger:** ServiceOrder COMPLETED or check-out. · **Preconditions:** Chargeable lines exist.
- **Main success scenario:**
  1. The system drafts the invoice from the uninvoiced lines with snapshots (FR-PAY-003).
  2. The cashier applies discounts and entitlements (FR-PAY-004).
  3. The deposits are shown.
  4. The cashier issues the invoice.
- **Alternative flows:**
  - 1A: Interim invoice for a long stay.
- **Exception flows:**
  - 2E: The discount is above the cashier's authority, so manager approval is needed.
  - 4E: The variance disclosure is pending, so the issue is blocked.
  - 4E2: An unapproved add-on is excluded.
- **Postconditions:** Invoice ISSUED.
- **Business Rules:** BR-FIN-002, BR-FIN-011, BR-FIN-016, BR-DAT-003, BR-SUR-007 · **Related FR:** FR-PAY-003, FR-PAY-004 · **Special requirements:** NFR-DI-02.

## UC-PAY-02 Process Payment
- **Goal:** Collect money correctly and exactly once. · **Scope:** PHSMS – PAY
- **Primary:** Cashier (offline) / Pet Owner (online) · **Supporting:** Payment Gateway · **Stakeholders:** Branch Manager
- **Trigger:** Invoice or deposit due. · **Preconditions:** Target outstanding.
- **Main success scenario:**
  1. Choose the method.
  2. Offline: record the amount and reference (FR-PAY-005). Online: the server creates an intent and the gateway is paid (FR-PAY-006).
  3. The system allocates and updates the status (FR-PAY-009).
  4. Receipt (FR-PAY-014).
- **Alternative flows:**
  - 2A: Split across methods.
  - 2B: Customer credit is used.
- **Exception flows:**
  - 2E: Duplicate callback is ignored (FR-PAY-007).
  - 2E2: Payment after hold expiry (BR-FIN-008).
  - 3E: Concurrent overpayment is prevented.
  - 2E3: Gateway down, so offline methods are used.
- **Postconditions:** Payment CAPTURED; invoice PAID or PARTIALLY_PAID.
- **Business Rules:** BR-FIN-003, BR-FIN-004, BR-FIN-008, BR-FIN-014 · **Related FR:** FR-PAY-005, FR-PAY-006, FR-PAY-007, FR-PAY-009, FR-PAY-014 · **Special requirements:** NFR-SEC-08, NFR-CON-03.

## UC-PAY-03 Process Refund
- **Goal:** Return money correctly with approval and traceability. · **Scope:** PHSMS – PAY
- **Primary:** Cashier · **Supporting:** Branch Manager, Organization Owner, Payment Gateway · **Stakeholders:** Owner
- **Trigger:** A policy event or a request. · **Preconditions:** A captured payment.
- **Main success scenario:**
  1. Create the refund with the amount and reason (FR-PAY-010).
  2. Approval.
  3. Execution through the gateway or a payout record.
  4. Credit note or invoice update (FR-PAY-011).
  5. Owner notified.
- **Alternative flows:**
  - 2A: A policy-driven refund is approved automatically.
- **Exception flows:**
  - 1E: The amount exceeds the refundable total, so it is refused.
  - 3E: Gateway failure, so the refund is FAILED and can be retried.
  - 2E: The approver is the requester, so it is refused.
- **Postconditions:** Refund COMPLETED. Clinical and stock data unchanged.
- **Business Rules:** BR-FIN-001, BR-FIN-005, BR-FIN-006, BR-SEC-011, BR-INV-007 · **Related FR:** FR-PAY-010, FR-PAY-011 · **Special requirements:** –

## UC-INV-01 Manage Inventory Transaction
- **Goal:** Keep accurate stock by batch. · **Scope:** PHSMS – INV
- **Primary:** Inventory Staff · **Supporting:** Branch Manager · **Stakeholders:** Clinical staff
- **Trigger:** Receipt, transfer, count, write-off or return. · **Preconditions:** Item and warehouse exist.
- **Main success scenario:**
  1. Choose the transaction type.
  2. Enter the lines with batch, expiry and quantity (FR-INV-004, FR-INV-007, FR-INV-008, FR-INV-009, FR-INV-015).
  3. The system converts the units and validates.
  4. Post the transaction (append-only).
- **Alternative flows:**
  - 4A: An adjustment above the threshold needs approval.
- **Exception flows:**
  - 3E: An expired batch at receipt is refused.
  - 3E2: Negative stock is refused.
  - 4E: Retried posting creates a single transaction.
- **Postconditions:** Ledger updated.
- **Business Rules:** BR-INV-001, BR-INV-002, BR-INV-006, BR-INV-008, BR-INV-009, BR-INV-010 · **Related FR:** FR-INV-004, FR-INV-005, FR-INV-007, FR-INV-008, FR-INV-009, FR-INV-010, FR-INV-015 · **Special requirements:** –

## UC-PET-01 Transfer Pet Ownership
- **Goal:** Move ownership while keeping history and privacy. · **Scope:** PHSMS – PET
- **Primary:** Pet Owner · **Supporting:** New owner, Receptionist · **Stakeholders:** Organizations holding records
- **Trigger:** The owner initiates a transfer. · **Preconditions:** No open stay or surgery case.
- **Main success scenario:**
  1. The owner enters the new owner's phone and the history visibility choice (FR-PET-008).
  2. The new owner accepts.
  3. The system closes the old ownership period and opens the new one.
  4. The system revokes the old owner's and caregivers' access and ends the old owner's sharing consents.
- **Alternative flows:**
  - 1A: Clinic-assisted transfer with evidence and manager approval.
- **Exception flows:**
  - 2E: The new owner does not accept within N days, so the transfer expires.
  - 1E: An open boarding stay blocks the transfer.
- **Postconditions:** New ownership.
- **Business Rules:** BR-PET-001, BR-PET-002, BR-PET-003 · **Related FR:** FR-PET-008, FR-PET-007, FR-PET-011 · **Special requirements:** –

## UC-PET-02 Share Medical Record
- **Goal:** Give another clinic controlled access to the pet's history. · **Scope:** PHSMS – PET/MED
- **Primary:** Pet Owner · **Supporting:** Receiving Veterinarian · **Stakeholders:** Source organization
- **Trigger:** A visit to a new clinic. · **Preconditions:** Recipient organization is on the platform.
- **Main success scenario:**
  1. The owner selects the recipient, categories and period, and reads the disclosure.
  2. The consent becomes ACTIVE (FR-PET-011).
  3. The recipient vet views the shared history (FR-MED-012).
  4. Each read is audited and visible to the owner (FR-ADM-003).
- **Alternative flows:**
  - 1A: The clinic requests access and the owner approves.
  - 1B: A referral creates the consent (FR-MED-008).
- **Exception flows:**
  - 3E: The consent was revoked or expired, so access is denied.
  - 3E2: A category is not shared, so it is hidden.
- **Postconditions:** Consent ACTIVE or REVOKED; access trail.
- **Business Rules:** BR-PET-005, BR-SEC-007, BR-DAT-002 · **Related FR:** FR-PET-011, FR-MED-012, FR-ADM-003, FR-MED-008 · **Special requirements:** OQ-02.
