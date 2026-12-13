# 14 – Cross-module Business Scenarios

| Field | Value |
|---|---|
| Document ID | PHSMS-14 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [05 FRs](05-functional-requirements/README.md), [06 BRs](06-business-rules/README.md), [10 Use Cases](10-use-cases/use-case-specifications.md), [22 Review Report](22-requirements-review-report.md) |

## How to read this document

- Each scenario was walked through against the draft requirements.
- **Identified Gap** records what was missing when the scenario was first walked. Every gap was **fixed in the requirement documents**, and the fixing IDs are given. A gap that needs a stakeholder decision is linked to an Open Question.
- **Risk:** H (high), M (medium) or L (low).
- **AC:** the scenario-level acceptance criterion, used as an end-to-end test (see [15](15-acceptance-criteria.md)).

---

### SC-01 Exam, vaccination and grooming booked together
- **Actors:** Pet Owner, Receptionist, Veterinarian, Groomer, Cashier
- **Preconditions:** All three services are online-bookable. A sequencing rule exists: screening/exam → vaccination; grooming before vaccination (clinic choice).
- **Flow:**
  1. The owner selects 3 services.
  2. The planner builds a plan: grooming 09:00–10:00, exam 10:00–10:20, vaccination 10:20–10:30.
  3. Holds are placed and the deposit is paid.
  4. Check-in creates a ServiceOrder with 3 items.
  5. Each item is performed.
  6. One invoice is issued and paid.
- **Expected result:** One appointment, one ServiceOrder, one invoice. The pet is never double-booked.
- **Related FR:** FR-APT-002, FR-APT-003, FR-APT-009, FR-SVC-009, FR-PAY-003 · **Related BR:** BR-SCH-008, BR-SCH-009, BR-SCH-001 · **Related UC:** UC-APT-01, UC-APT-03
- **Identified gap:** No sequencing or prerequisite concept → added FR-SVC-009, BR-SCH-008.
- **Risk:** M
- **AC:** Given the rules above, When booked, Then the items are planned without overlap in rule order, and one invoice contains all 3 items.

### SC-02 Pet not eligible for vaccination after screening
- **Actors:** Veterinarian, Pet Owner, Receptionist
- **Preconditions:** Vaccination booked with a soft stock reservation.
- **Flow:**
  1. The screening finds fever.
  2. The vet decides POSTPONE with a new date.
  3. The vaccination item becomes NOT_PERFORMED.
  4. The stock reservation is released.
  5. The exam is charged; the vaccine is not.
  6. A follow-up booking is offered.
- **Expected result:** No stock is deducted, the due date moves, and reminders are re-planned.
- **Related FR:** FR-VAC-004, FR-APT-013, FR-INV-006, FR-VAC-007 · **Related BR:** BR-VAC-002, BR-VAC-007, BR-INV-003 · **Related UC:** UC-VAC-01
- **Identified gap:** No `NOT_PERFORMED` outcome in the item lifecycle → added to SM-04.
- **Risk:** M
- **AC:** Given POSTPONE, Then the vaccine charge = 0, stock is unchanged and the planned dose shows the new due date.

### SC-03 Vaccine out of stock when the pet arrives
- **Actors:** Receptionist, Veterinarian, Inventory Staff
- **Preconditions:** The booking had a soft reservation, but the stock was consumed by walk-ins (soft reservations do not block issues).
- **Flow:**
  1. At screening, the system shows available = 0.
  2. The vet chooses an equivalent product (a clinical decision) or reschedules.
  3. A low-stock alert exists.
- **Expected result:** No negative stock. The owner is informed. If rescheduled, it is a clinic-initiated change with no fee.
- **Related FR:** FR-INV-006, FR-INV-011, FR-VAC-005, FR-APT-006 · **Related BR:** BR-INV-001, BR-SCH-006 · **Related UC:** UC-VAC-01
- **Identified gap:** Whether a reservation should hard-block other issues → kept soft (a warning) to avoid blocking urgent care. Stock warnings on the day's schedule were added as part of FR-INV-006 AC.
- **Risk:** M
- **AC:** Given available = 0, When administration is attempted, Then it is refused and reschedule options are shown with no fee.

### SC-04 Vaccine batch recalled after use
- **Actors:** Inventory Staff, Branch Manager, Veterinarian, Pet Owner
- **Preconditions:** Batch X was administered to 12 pets in 2 branches.
- **Flow:**
  1. RECALLED is set.
  2. Issuing is blocked organization-wide.
  3. A trace lists 12 administrations.
  4. 12 vet follow-ups are created.
  5. The vet approves the template and owners are notified.
  6. The vets record decisions (e.g. revaccinate).
- **Expected result:** Every affected pet is tracked to closure.
- **Related FR:** FR-INV-012, FR-INV-013, FR-VAC-009, FR-NOT-001, FR-NOT-005 · **Related BR:** BR-VAC-006, BR-INV-005 · **Related UC:** UC-VAC-02
- **Identified gap:** Recalls spanning tenants (the same manufacturer batch in other organizations) cannot be handled under tenant isolation → recorded as RRI-12 (open, future platform-level recall bulletin).
- **Risk:** H
- **AC:** Given the recall, Then 12 follow-ups exist, none can close without a vet decision, and the batch cannot be issued anywhere in the organization.

### SC-05 Vet orders several lab tests
- **Actors:** Veterinarian, Lab Technician
- **Preconditions:** Encounter open.
- **Flow:**
  1. The vet orders CBC, a biochemistry panel and a urinalysis.
  2. The system derives the sample needs (blood ×N per catalogue, urine ×1).
  3. Charges are added with owner approval.
- **Expected result:** One LabOrder with 3 items and the sample requirements.
- **Related FR:** FR-LAB-002, FR-APT-012 · **Related BR:** BR-LAB-007, BR-MED-008 · **Related UC:** UC-LAB-01
- **Identified gap:** None.
- **Risk:** L
- **AC:** Given 3 tests, Then 3 order items exist and are billed once each.

### SC-06 One sample serves several tests
- **Actors:** Veterinary Technician, Lab Technician
- **Preconditions:** CBC and biochemistry accept the same sample type (per the clinic catalogue).
- **Flow:**
  1. One blood sample is collected and allocated to 2 items.
  2. It is accepted.
  3. Both are resulted.
- **Expected result:** One label and two results.
- **Related FR:** FR-LAB-003, FR-LAB-004 · **Related BR:** BR-LAB-007 · **Related UC:** UC-LAB-02
- **Identified gap:** A 1:1 sample–test model → changed to SampleAllocation M:N in [12](12-conceptual-domain-model.md).
- **Risk:** M
- **AC:** Given one sample for 2 items, Then rejecting it moves both items to AWAITING_RECOLLECTION.

### SC-07 Invalid sample
- **Actors:** Lab Technician, Veterinarian, Pet Owner
- **Preconditions:** The sample was collected.
- **Flow:**
  1. The sample is rejected (haemolysed).
  2. The items go to AWAITING_RECOLLECTION.
  3. The vet is notified.
  4. A recollection is made at the same visit or by booking.
- **Expected result:** The reason is kept. No result is released from the rejected sample.
- **Related FR:** FR-LAB-004 · **Related BR:** BR-LAB-002 · **Related UC:** UC-LAB-02
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given a rejection without a reason, Then it is refused.

### SC-08 Released lab result needs correction
- **Actors:** Verifier, Veterinarian, Pet Owner, Surgeon
- **Preconditions:** The result is RELEASED, seen by the owner and used for surgery readiness.
- **Flow:**
  1. A correction with a reason creates version 2.
  2. Version 1 is shown as superseded.
  3. The vet, the owner and the surgery case are notified.
  4. The readiness item resets.
- **Expected result:** Full traceability. Surgery is not started on outdated data.
- **Related FR:** FR-LAB-008, FR-SUR-008 · **Related BR:** BR-LAB-003, BR-SUR-002 · **Related UC:** UC-LAB-03, UC-SUR-05
- **Identified gap:** The impact on surgery readiness was not defined → added FR-LAB-008 AC1 and BR-SUR-002.
- **Risk:** H
- **AC:** Given a correction, Then the surgery start is blocked until the vet re-reviews.

### SC-09 Lab result leads to a surgery indication
- **Actors:** Veterinarian, Surgeon
- **Preconditions:** The result is released.
- **Flow:**
  1. The vet reviews the result.
  2. The vet creates a surgery request linked to the encounter and result.
  3. The surgeon performs the pre-op assessment.
- **Expected result:** The case is REQUESTED and then UNDER_ASSESSMENT, with linked evidence.
- **Related FR:** FR-SUR-001, FR-SUR-002 · **Related BR:** BR-MED-001 · **Related UC:** UC-SUR-01
- **Identified gap:** None.
- **Risk:** L
- **AC:** Given the request, Then the case references the encounter and the lab result.

### SC-10 Owner declines the surgery quotation
- **Actors:** Pet Owner, Surgeon, Receptionist
- **Preconditions:** Case APPROVED; quotation SENT; tentative OR slot.
- **Flow:**
  1. The owner declines.
  2. The case is CLOSED.
  3. The tentative reservation is released.
  4. The pre-op exam and labs already performed remain charged.
- **Expected result:** No consent and no surgery. The financial outcome is clear.
- **Related FR:** FR-PAY-002, FR-SUR-007 · **Related BR:** BR-FIN-010, BR-SUR-001 · **Related UC:** UC-SUR-03
- **Identified gap:** The tentative schedule state was not defined → TENTATIVE added (FR-SUR-007, SM-16).
- **Risk:** M
- **AC:** Given a decline, Then no OR reservation remains and the case is CLOSED.

### SC-11 Owner withdraws consent before surgery
- **Actors:** Pet Owner, Surgeon
- **Preconditions:** Case SCHEDULED (confirmed) with a deposit paid.
- **Flow:**
  1. The withdrawal is recorded.
  2. The case is ON_HOLD.
  3. The start is blocked.
  4. Reservations are released or kept by decision.
  5. The deposit follows the policy (owner-initiated).
- **Expected result:** It is impossible to start the surgery.
- **Related FR:** FR-SUR-006, FR-SUR-013 · **Related BR:** BR-SUR-004, BR-FIN-007 · **Related UC:** UC-SUR-03
- **Identified gap:** None after SM-21 was added.
- **Risk:** H
- **AC:** Given WITHDRAWN, When start is attempted, Then it is refused.

### SC-12 Surgery postponed after the deposit
- **Actors:** Surgeon, Receptionist, Pet Owner, Cashier
- **Preconditions:** A deposit was paid. The postponement is for a clinical reason (abnormal pre-op result).
- **Flow:**
  1. The surgery is postponed with a clinical reason.
  2. The owner chooses carry-over.
  3. The deposit allocation moves to the new schedule.
- **Expected result:** No forfeiture for a clinical or clinic cause.
- **Related FR:** FR-SUR-013, FR-PAY-008 · **Related BR:** BR-FIN-007 · **Related UC:** UC-SUR-04
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given a clinical postponement, Then "carry over" and "full refund" are both offered.

### SC-13 Extra drugs and supplies beyond the quotation
- **Actors:** Surgeon, Technician, Cashier, Pet Owner
- **Preconditions:** The accepted quotation upper bound is 5,000,000 VND. The actual charge is 6,000,000 VND (20% over; the threshold is 10%).
- **Flow:**
  1. The actuals are recorded.
  2. The system flags the variance.
  3. The cashier cannot issue the invoice until the owner notification is recorded.
- **Expected result:** Transparent billing.
- **Related FR:** FR-SUR-011, FR-PAY-003 · **Related BR:** BR-SUR-007, BR-FIN-011 · **Related UC:** UC-PAY-01
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given a 20% variance, Then the invoice issue is blocked until a notification is recorded.

### SC-14 Pet needs continued care after surgery
- **Actors:** Surgeon, Pet Owner
- **Preconditions:** Case IN_RECOVERY; the clinic cannot provide intensive care overnight.
- **Flow:**
  1. The surgeon selects "transfer".
  2. A referral letter with the operation and anaesthesia summaries is produced.
  3. A sharing consent is created with the owner's agreement.
  4. The case is TRANSFERRED.
- **Expected result:** A clean hand-off. The boundary with inpatient care is respected.
- **Related FR:** FR-SUR-016, FR-MED-008, FR-PET-011 · **Related BR:** BR-SUR-005, BR-PET-005 · **Related UC:** UC-SUR-07
- **Identified gap:** Inpatient care was out of scope while surgery was in scope (a conflict) → DEC-05, FR-SUR-014..016; non-surgical observation is OQ-05.
- **Risk:** H
- **AC:** Given a transfer, Then the case is TRANSFERRED and the referral includes the surgery summaries.

### SC-15 Complication or death
- **Actors:** Surgeon, Branch Manager, Pet Owner, Cashier
- **Preconditions:** Case IN_SURGERY.
- **Flow:**
  1. The adverse event is recorded.
  2. The case is DECEASED.
  3. The pet is DECEASED.
  4. Reminders are suppressed.
  5. A review task is created.
  6. The invoice is prepared manually and no automated payment reminders are sent.
- **Expected result:** A dignified and complete record.
- **Related FR:** FR-SUR-017, FR-MED-013, FR-PET-009 · **Related BR:** BR-SUR-009, BR-MED-007, BR-FIN-001 · **Related UC:** UC-SUR-05
- **Identified gap:** Automated payment reminders after death → suppressed (FR-SUR-017 AC1).
- **Risk:** H
- **AC:** Given death, Then no reminder of any kind is sent for the pet.

### SC-16 Boarded pet shows signs of illness
- **Actors:** Boarding Staff, Veterinarian, Pet Owner
- **Preconditions:** Emergency consent with a limit of 1,000,000 VND.
- **Flow:**
  1. An abnormal observation is recorded.
  2. Escalation.
  3. The owner is notified.
  4. A vet exam item is added within the limit.
  5. Contagion is suspected, so the pet moves to an isolation kennel.
- **Expected result:** Fast care within the consented limit and isolation.
- **Related FR:** FR-HTL-006, FR-HTL-008, FR-HTL-009 · **Related BR:** BR-HTL-006, BR-HTL-011 · **Related UC:** UC-HTL-03
- **Identified gap:** No emergency-care consent at check-in → added to FR-HTL-005.
- **Risk:** H
- **AC:** Given charges within the limit, Then no further approval is needed and the owner is informed.

### SC-17 Extension when the kennel is booked by someone else
- **Actors:** Pet Owner, Receptionist
- **Preconditions:** Kennel K1 is booked by another pet from tomorrow. Kennel K2 (same type) is free.
- **Flow:**
  1. Extension request.
  2. The system offers the extension with a move to K2.
  3. The owner accepts.
  4. The move is scheduled.
- **Expected result:** No overbooking.
- **Related FR:** FR-HTL-010, FR-HTL-009 · **Related BR:** BR-HTL-001, BR-HTL-007 · **Related UC:** UC-HTL-04
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given no capacity in any type, Then the extension is refused with suggestions and no reservation is changed.

### SC-18 Owner does not pick up the pet
- **Actors:** System Scheduler, Receptionist, Branch Manager
- **Preconditions:** The check-out time and grace have passed.
- **Flow:**
  1. The stay becomes OVERDUE.
  2. Charges continue.
  3. Escalation: owner, then caregivers, then the emergency contact, with every attempt logged.
  4. Manager alerts.
  5. Disposition is decided by the manager on legal advice.
- **Expected result:** Documented due diligence. No automated disposal.
- **Related FR:** FR-HTL-013 · **Related BR:** BR-HTL-009 · **Related UC:** UC-HTL-05
- **Identified gap:** The legal procedure is unknown → OQ-07.
- **Risk:** H
- **AC:** Given 24 h overdue, Then a manager alert exists with the attempt log.

### SC-19 Incident during grooming
- **Actors:** Groomer, Branch Manager, Veterinarian, Pet Owner
- **Preconditions:** Grooming IN_PROGRESS.
- **Flow:**
  1. A small cut occurs.
  2. An incident is recorded with photos.
  3. The item is paused.
  4. The owner and the manager are notified.
  5. A vet exam item is added with the zero-charge flag pending review.
- **Expected result:** Transparent handling. The pre-existing marks recorded at assessment protect against false claims.
- **Related FR:** FR-GRM-001, FR-GRM-006 · **Related BR:** BR-GRM-001, BR-GRM-004 · **Related UC:** UC-GRM-01
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given an incident, Then the item is PAUSED and the manager is notified.

### SC-20 Owner refuses a spa surcharge
- **Actors:** Groomer, Pet Owner
- **Preconditions:** A de-matting surcharge requires approval.
- **Flow:**
  1. The request is sent.
  2. The owner declines.
  3. The original scope continues.
  4. The surcharge is not on the invoice.
- **Expected result:** No unapproved charges.
- **Related FR:** FR-GRM-004, FR-PAY-003 · **Related BR:** BR-GRM-002, BR-GRM-003 · **Related UC:** UC-GRM-01
- **Identified gap:** None.
- **Risk:** L
- **AC:** Given a decline, Then the invoice excludes the surcharge.

### SC-21 Two people book the same slot
- **Actors:** Two Pet Owners
- **Preconditions:** One unit of capacity left.
- **Flow:**
  1. Both submit at the same time.
  2. The atomic hold lets one succeed.
  3. The other sees refreshed availability.
- **Expected result:** No double booking.
- **Related FR:** FR-RES-003, FR-APT-003 · **Related BR:** BR-SCH-001 · **Related UC:** UC-APT-01
- **Identified gap:** None.
- **Risk:** H
- **AC:** NFR-CON-01: 50 parallel requests give exactly 1 success.

### SC-22 Staff member suddenly absent
- **Actors:** Branch Manager, Receptionist, Pet Owners
- **Preconditions:** A vet has 6 assigned items today.
- **Flow:**
  1. Leave is recorded.
  2. The 6 items are flagged.
  3. The system proposes replacements.
  4. 4 are reassigned and 2 are rescheduled with clinic-initiated rules.
  5. Owners are notified.
- **Expected result:** No item stays assigned to an absent person.
- **Related FR:** FR-STF-005, FR-STF-007 · **Related BR:** BR-SCH-013, BR-SCH-006 · **Related UC:** UC-STF-01
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given flagged items, When an item is started, Then the start is blocked until it is reassigned.

### SC-23 Reserved equipment breaks down
- **Actors:** Branch Manager, Surgeon
- **Preconditions:** The anaesthesia machine is reserved for 2 surgeries tomorrow.
- **Flow:**
  1. The machine is set OUT_OF_SERVICE.
  2. The 2 reservations are flagged.
  3. Alternatives are proposed (another machine or a reschedule).
- **Expected result:** No surgery starts without the required equipment.
- **Related FR:** FR-RES-004, FR-SUR-007 · **Related BR:** BR-SCH-014 · **Related UC:** UC-SUR-04
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given OUT_OF_SERVICE, Then capacity is 0 and the reservations show NEEDS_REALLOCATION.

### SC-24 Online payment succeeds after the hold expired
- **Actors:** Pet Owner, Payment Gateway
- **Preconditions:** A 15-minute hold. The payment is completed at minute 17. The slot was taken at minute 16.
- **Flow:**
  1. The callback is verified.
  2. Re-hold fails.
  3. The owner is offered alternatives within 24 hours.
  4. With no choice made, an automatic refund follows.
- **Expected result:** No overbooking and no money kept without a service.
- **Related FR:** FR-PAY-007, FR-APT-004, FR-PAY-010 · **Related BR:** BR-FIN-008, BR-SCH-004 · **Related UC:** UC-PAY-02
- **Identified gap:** This was completely missing → added BR-FIN-008.
- **Risk:** H
- **AC:** Given the slot taken, Then the appointment is not confirmed and a refund is created if no alternative is chosen.

### SC-25 Payment callback received several times
- **Actors:** Payment Gateway
- **Preconditions:** Payment PENDING.
- **Flow:**
  1. Three identical callbacks arrive.
  2. The first captures the payment.
  3. The others are acknowledged with no effect.
- **Expected result:** One payment, one receipt, one notification.
- **Related FR:** FR-PAY-007 · **Related BR:** BR-FIN-003, BR-DAT-007 · **Related UC:** UC-PAY-02
- **Identified gap:** None.
- **Risk:** H
- **AC:** Given 3 callbacks, Then 1 Payment exists.

### SC-26 Partial refund after some services were performed
- **Actors:** Cashier, Branch Manager, Pet Owner
- **Preconditions:** A prepaid invoice of 1,500,000 VND. The grooming was aborted (clinic cause) after the exam was done.
- **Flow:**
  1. The grooming item is ABORTED with no charge.
  2. A credit note removes the grooming line.
  3. A refund of the grooming amount is approved and executed.
  4. The exam record is untouched.
- **Expected result:** Correct money. Clinical data is unaffected.
- **Related FR:** FR-PAY-011, FR-PAY-010, FR-APT-013 · **Related BR:** BR-FIN-001, BR-FIN-005, BR-GRM-006 · **Related UC:** UC-PAY-03
- **Identified gap:** None.
- **Risk:** M
- **AC:** Given the refund, Then the encounter remains unchanged and refunded ≤ captured.

### SC-27 Prescription dispensed partially
- **Actors:** Veterinary Technician, Pet Owner
- **Preconditions:** 30 tablets prescribed, 12 in stock.
- **Flow:**
  1. 12 are dispensed (status PARTIALLY_DISPENSED).
  2. The remaining 18 are marked "fill later".
  3. Two days later, after a receipt, 18 are dispensed with a new invoice on the same completed order for same-branch pickup (status DISPENSED).
- **Expected result:** Correct cumulative quantities and stock.
- **Related FR:** FR-RX-004 · **Related BR:** BR-RX-002, BR-RX-003 · **Related UC:** UC-RX-02
- **Identified gap:** None.
- **Risk:** L
- **AC:** Given 30 dispensed in total, Then a further dispense is refused.

### SC-28 Pet ownership transfer
- **Actors:** Pet Owner A, Pet Owner B
- **Preconditions:** No open stay or surgery.
- **Flow:**
  1. A initiates the transfer and chooses "vaccinations only" history.
  2. B accepts.
  3. A and A's caregivers lose access.
  4. A's sharing consents end.
- **Expected result:** Privacy for A; continuity for B.
- **Related FR:** FR-PET-008 · **Related BR:** BR-PET-002, BR-PET-003 · **Related UC:** UC-PET-01
- **Identified gap:** The ending of the previous owner's consents was not stated → added to UC-PET-01 step 4 and to the WF-13 exceptions.
- **Risk:** M
- **AC:** Given the transfer, Then A cannot open the pet and B sees only the vaccination history from before the transfer.

### SC-29 Revoking record sharing
- **Actors:** Pet Owner, Org B Veterinarian
- **Preconditions:** An active consent for Org B.
- **Flow:**
  1. The owner revokes.
  2. Org B's next access is denied.
  3. Org B's own encounters that cite the shared data remain.
- **Expected result:** Revocation works prospectively, as disclosed.
- **Related FR:** FR-PET-011, FR-MED-012 · **Related BR:** BR-PET-005 · **Related UC:** UC-PET-02
- **Identified gap:** Whether the originating clinic must also consent → OQ-02.
- **Risk:** M
- **AC:** FR-PET-011.AC2.

### SC-30 Branch closes with future appointments and unused packages
- **Actors:** Organization Owner, Pet Owners, Cashier
- **Preconditions:** 20 future appointments, 5 package holders, 2 customers with credit.
- **Flow:**
  1. The branch is set to CLOSING.
  2. The wind-down list is produced.
  3. Appointments are transferred to another branch or cancelled with full refunds.
  4. Packages are honoured elsewhere or refunded pro rata.
  5. Credits are refunded.
  6. CLOSED.
- **Expected result:** No orphaned obligations.
- **Related FR:** FR-ORG-009, FR-APT-007, FR-PAY-010 · **Related BR:** BR-ORG-004, BR-FIN-013 · **Related UC:** UC-ORG-02
- **Identified gap:** Package and credit obligations on closure were missing → BR-ORG-004, BR-FIN-013.
- **Risk:** H
- **AC:** FR-ORG-009.AC1.

### SC-31 (additional) Vet working in two independent organizations
- **Actors:** Veterinarian
- **Preconditions:** Memberships in Org A and Org B.
- **Flow:**
  1. The vet signs in and selects Org A.
  2. The vet sees only Org A data.
  3. The vet switches to Org B, which is audited.
- **Expected result:** No mixing of data or permissions.
- **Related FR:** FR-AUTH-012, FR-AUTH-010 · **Related BR:** BR-SEC-001, BR-SEC-003 · **Related UC:** UC-AUTH-02
- **Identified gap:** None.
- **Risk:** H
- **AC:** FR-AUTH-012.AC1.

### SC-32 (additional) Staff member applies a discount to their own pet's invoice
- **Actors:** Branch Manager (also a Pet Owner)
- **Preconditions:** An invoice for their own pet.
- **Flow:** The manager tries to approve a 30% discount → refused → another approver is required.
- **Expected result:** Conflict of interest is controlled.
- **Related FR:** FR-PAY-004 · **Related BR:** BR-SEC-009 · **Related UC:** UC-PAY-01
- **Identified gap:** Not covered → BR-SEC-009 (NEED VALIDATION).
- **Risk:** M
- **AC:** FR-PAY-004.AC1.

### SC-33 (additional) Price list changes between booking and visit
- **Actors:** Pet Owner, Receptionist
- **Preconditions:** Booked at 300,000 VND; the price is 350,000 VND on the visit day; the threshold is 10%.
- **Flow:**
  1. At check-in, the system shows the change.
  2. The owner acknowledges.
  3. The invoice uses the new price (default policy).
- **Expected result:** No surprise at the cashier.
- **Related FR:** FR-SVC-004, FR-SVC-008, FR-APT-009 · **Related BR:** BR-FIN-012 · **Related UC:** UC-APT-03
- **Identified gap:** Price-basis policy was undefined → BR-FIN-012 (NEED VALIDATION).
- **Risk:** M
- **AC:** Given a change > threshold, Then acknowledgement is required at check-in.

### SC-34 (additional) Late arrival causes a chain of delays
- **Actors:** Receptionist, Pet Owners
- **Preconditions:** The owner arrives 25 minutes late; the grace period is 15 minutes; the vet has back-to-back appointments.
- **Flow:**
  1. Late check-in needs staff confirmation.
  2. The system shows the downstream conflicts.
  3. The receptionist chooses to reschedule the late pet to the next free slot.
- **Expected result:** Later customers are protected. Confirmed appointments are never moved automatically.
- **Related FR:** FR-APT-009, FR-APT-015 · **Related BR:** BR-SCH-012 · **Related UC:** UC-APT-03
- **Identified gap:** None.
- **Risk:** M
- **AC:** FR-APT-015.AC1.

### SC-35 (additional) Platform support troubleshoots clinic data
- **Actors:** Platform Support Agent, Organization Owner
- **Preconditions:** A ticket exists.
- **Flow:**
  1. Request scope and duration.
  2. The owner approves.
  3. Read-only access.
  4. Automatic expiry.
  5. The access is visible in the audit log.
- **Expected result:** Least-privilege support.
- **Related FR:** FR-ADM-004, FR-ADM-003 · **Related BR:** BR-SEC-005 · **Related UC:** UC-ADM-01
- **Identified gap:** A support actor was missing → ACT-16.
- **Risk:** H
- **AC:** FR-ADM-004.AC1, FR-ADM-004.AC2.

### SC-36 (additional) Emergency walk-in needing urgent surgery; owner unreachable for a change
- **Actors:** Receptionist, Veterinarian, Surgeon
- **Preconditions:** Hit-by-car walk-in; owner present at admission, then leaves.
- **Flow:**
  1. URGENT walk-in.
  2. Encounter.
  3. EMERGENCY surgery request.
  4. Verbal consent recorded with contingency up to X.
  5. Quotation deferred.
  6. Intra-operative change beyond the contingency; the owner is unreachable; the contact attempts and the clinical necessity are documented.
  7. Disclosure after surgery.
- **Expected result:** Care is not blocked by administration, and every decision is documented.
- **Related FR:** FR-APT-008, FR-SUR-001, FR-SUR-005, FR-SUR-012 · **Related BR:** BR-SUR-001, BR-SUR-006, BR-SCH-011 · **Related UC:** UC-SUR-05
- **Identified gap:** The emergency path was not defined → BR-SUR-001 emergency clause. The legal acceptability of the clinical-necessity path is NEED VALIDATION (OQ-04).
- **Risk:** H
- **AC:** Given EMERGENCY urgency, Then the schedule can be confirmed without an accepted quotation, and the documentation is mandatory.

### SC-37 (additional) Walk-in pet later claimed by an owner who already created the same pet
- **Actors:** Receptionist, Pet Owner, Branch Manager
- **Preconditions:** The clinic created an unclaimed pet "Milo". The owner has also created "Milo" in the app.
- **Flow:**
  1. The owner claims the clinic's customer record by phone verification.
  2. The system detects two pets with the same owner, name and species.
  3. The owner confirms they are the same pet.
  4. A merge keeps the clinic records linked to the owner's pet.
- **Expected result:** One timeline.
- **Related FR:** FR-PET-002, FR-PET-012 · **Related BR:** BR-PET-001, BR-DAT-012 · **Related UC:** UC-PET-03
- **Identified gap:** Cross-scope duplicates (a platform pet vs a clinic-created pet) → FR-PET-002 claim flow. Merge ownership rules → DEC-02 risk note.
- **Risk:** M
- **AC:** Given the merge, Then the clinic's encounters appear in the owner's timeline exactly once.

**Scenario count:** 37 (30 required + 7 additional).
