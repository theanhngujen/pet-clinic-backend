# Medical Business Rules (MED, VAC, RX, LAB, SUR)

| Field | Value |
|---|---|
| Document ID | PHSMS-06-MED |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [MED](../05-functional-requirements/medical-examination-treatment.md), [VAC](../05-functional-requirements/vaccination-preventive-care.md), [RX](../05-functional-requirements/prescription-management.md), [LAB](../05-functional-requirements/laboratory-diagnostics.md), [SUR](../05-functional-requirements/advanced-surgery.md) |

> **Clinical validation notice:** every rule of type *Clinical Rule* must be reviewed by practising veterinarians before the SRS is baselined. Where a rule needs medical content (intervals, criteria, ranges), the system provides only the **mechanism**. The content is clinic-defined.

## A. Medical (MED)

### BR-MED-001 — Clinical acts require a qualified veterinarian
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Starting and finalizing encounters, recording diagnoses, issuing prescriptions, vaccination eligibility decisions, surgery approval.
- **Rule:** The acting user must hold the `VETERINARIAN` role in the active branch and a valid qualification mapped to the act (e.g. veterinary practice certificate for treatment, vaccination or surgery per Law 79/2015 Art. 107–108 as reported in [02 L1](../02-business-context-and-research.md#4-legal-and-regulatory-findings)). Technicians act only under a vet order.
- **Validation:** Role plus qualification validity on the act date.
- **On failure:** Refuse.
- **Related FR:** FR-MED-002, FR-MED-010, FR-RX-001, FR-VAC-004, FR-SUR-001, FR-SUR-004, FR-STF-002, FR-STF-006

### BR-MED-002 — Finalized records are amended by addendum only
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Finalized encounters.
- **Rule:** Specialisation of BR-DAT-001 for encounters: amendment = new version + reason + author. Recipients are notified.
- **Validation:** Encounter state.
- **On failure:** Refuse direct edits.
- **Related FR:** FR-MED-010, FR-MED-011

### BR-MED-003 — Drafts must be finalized
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Draft encounters.
- **Rule:** Drafts older than `finalize_within` raise an alert to the author and the Branch Manager. The draft of a leaving employee must be reassigned before offboarding.
- **Validation:** Daily job.
- **On failure:** Alert.
- **Related FR:** FR-MED-010, FR-STF-008
- **Config:** `finalize_within` (PROPOSED 24 h).

### BR-MED-004 — Diagnosis status semantics
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Diagnoses.
- **Rule:** Each diagnosis has a status `PROVISIONAL`, `CONFIRMED` or `RULED_OUT`. Several diagnoses per encounter are allowed. A status change in a later encounter does not modify the earlier encounter's record; it is shown on the episode.
- **Validation:** Status mandatory.
- **On failure:** Reject the save.
- **Related FR:** FR-MED-004, FR-MED-006

### BR-MED-005 — No automated clinical decisions
- **Type:** System Invariant · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Diagnosis, prescription, vaccination eligibility, surgery and anaesthesia decisions, any AI features.
- **Rule:** The system never creates, selects or signs a diagnosis, dose, eligibility decision or surgical decision. Any future suggestion feature must be labelled, must require an explicit clinician action, and must be logged.
- **Validation:** Design review; no such automation in scope.
- **On failure:** Not applicable.
- **Related FR:** FR-MED-004, FR-RX-001

### BR-MED-006 — Allergy and alert acknowledgement
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Prescribing and administration (drug, vaccine, product).
- **Rule:** If the item matches a recorded active allergy (by item or by clinic-defined substance group), the user must see a warning and enter an override reason to continue.
- **Validation:** Match on item or group.
- **On failure:** Block until a reason is given.
- **Related FR:** FR-PET-005, FR-RX-002, FR-MED-001, FR-VAC-008

### BR-MED-007 — Deceased pets
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Pets with status `DECEASED`.
- **Rule:** No new bookings, reminders or marketing. Future appointments and reservations are cancelled as clinic-initiated. Records are retained read-only.
- **Validation:** Pet status is checked on booking and reminder generation.
- **On failure:** Refuse or skip.
- **Related FR:** FR-PET-009, FR-MED-013, FR-VAC-007, FR-NOT-002

### BR-MED-008 — Owner approval for added charges
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Unplanned chargeable items (lab tests, procedures, add-ons, vet exam from grooming or boarding).
- **Rule:** Owner approval (by the owner or a caregiver with the approval scope; in-app or recorded verbal) is required before performing them, unless (a) the item is within an accepted quotation, (b) it is covered by an emergency-care consent within its limit, or (c) a vet documents an emergency necessity.
- **Validation:** At item start.
- **On failure:** Block the start.
- **Related FR:** FR-APT-012, FR-MED-005, FR-GRM-006, FR-HTL-008, FR-LAB-002

## B. Vaccination (VAC)

### BR-VAC-001 — Only valid batches may be administered
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Vaccine administration.
- **Rule:** The batch must be unexpired on the administration date, not `QUARANTINED`/`RECALLED`, available in the branch warehouse, and, for a multi-dose vial, within the open-vial window.
- **Validation:** At recording.
- **On failure:** Refuse.
- **Related FR:** FR-VAC-005

### BR-VAC-002 — Same-visit eligibility decision
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Vaccine administration.
- **Rule:** An `ELIGIBLE` decision by a veterinarian must exist in the same ServiceOrder before administration.
- **Validation:** Prerequisite check.
- **On failure:** Block.
- **Related FR:** FR-VAC-004, FR-VAC-005, FR-SVC-009

### BR-VAC-003 — Protocols are clinic-defined and approved
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Protocol templates and plans.
- **Rule:** The platform provides no default protocol content. A protocol is usable only after approval by a veterinarian of the organization. Plans reference the protocol version.
- **Validation:** Protocol status.
- **On failure:** Not selectable.
- **Related FR:** FR-VAC-001, FR-VAC-002, FR-VAC-003

### BR-VAC-004 — Unverified records
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** External or owner-entered vaccination records.
- **Rule:** Unverified records are shown separately. They satisfy plan steps or boarding prerequisites only if the organization's policy allows unverified evidence for that purpose.
- **Validation:** Record status plus policy flag.
- **On failure:** The requirement is treated as unmet.
- **Related FR:** FR-VAC-003, FR-VAC-006, FR-PET-010, FR-HTL-004
- **Config:** `accept_unverified_for_boarding` (default: false).

### BR-VAC-005 — Multi-dose vial window
- **Type:** Clinical Rule · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Multi-dose presentations.
- **Rule:** After opening, doses can be drawn only within the clinic-configured usable window (per product; the content comes from the manufacturer's instructions entered by the clinic). The remaining doses are written off at the end of the window.
- **Validation:** Time since opening.
- **On failure:** Refuse the draw; automatic write-off.
- **Related FR:** FR-VAC-001, FR-VAC-012, FR-INV-009

### BR-VAC-006 — Recall handling
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Recalled batches.
- **Rule:** A recall blocks the batch organization-wide, identifies all administrations, creates a vet follow-up for each affected pet, and requires a vet decision to close each follow-up.
- **Validation:** Recall case completeness.
- **On failure:** Not applicable.
- **Related FR:** FR-VAC-008, FR-VAC-009, FR-INV-012

### BR-VAC-007 — Due-date status
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Planned doses and preventive treatments.
- **Rule:** Status is `UPCOMING` before (due − reminder offset), `DUE` until (due + grace), `OVERDUE` afterwards, and `SATISFIED` when a matching verified (or policy-accepted) record exists. Postponement moves the due date with a reason.
- **Validation:** Daily job and events.
- **On failure:** Not applicable.
- **Related FR:** FR-VAC-003, FR-VAC-005, FR-VAC-007, FR-VAC-011, FR-NOT-002
- **Config:** `reminder_offsets` (PROPOSED 7 days and 1 day), `overdue_grace` (clinic-defined).

### BR-VAC-008 — Rabies vaccination traceability
- **Type:** Regulatory Rule · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Rabies vaccinations of dogs and cats.
- **Rule:** Rabies vaccination records must be complete (product, batch, date, administering facility and vet) and exportable, because rabies vaccination of dogs and cats is reported to be compulsory ([02 L2](../02-business-context-and-research.md#4-legal-and-regulatory-findings)). Any duty to report to local authorities is to be confirmed (OQ-08).
- **Validation:** Mandatory fields for products covering rabies.
- **On failure:** Refuse the save without the mandatory fields.
- **Related FR:** FR-VAC-005, FR-VAC-010

## C. Prescription (RX)

### BR-RX-001 — Issued prescriptions are immutable
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Prescriptions in `ISSUED` or later.
- **Rule:** No edits. A change is a cancellation plus a replacement linked to the original.
- **Validation:** State check.
- **On failure:** Refuse.
- **Related FR:** FR-RX-003

### BR-RX-002 — Dispensed quantity limit
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Dispense lines.
- **Rule:** The cumulative quantity dispensed per line is ≤ the prescribed quantity (in base units).
- **Validation:** At dispense.
- **On failure:** Refuse the excess.
- **Related FR:** FR-RX-004

### BR-RX-003 — Single stock deduction per dispense line
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Dispensing.
- **Rule:** Each dispense line produces exactly one stock issue (BR-INV-002).
- **Validation:** Idempotency key = dispense line ID.
- **On failure:** Return the original result.
- **Related FR:** FR-RX-004

### BR-RX-004 — Prescription-only items
- **Type:** Regulatory Rule · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Items flagged as prescription-only.
- **Rule:** They can be sold or dispensed only against an issued prescription of the organization. The legal list and the requirements are to be validated (OQ-09).
- **Validation:** Sale or dispense line references a prescription line.
- **On failure:** Refuse.
- **Related FR:** FR-INV-001, FR-RX-004

### BR-RX-005 — Prescription validity
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Dispensing against older prescriptions.
- **Rule:** A prescription can be dispensed only within `rx_validity_days` of issue.
- **Validation:** At dispense.
- **On failure:** Refuse and ask for a new prescription.
- **Related FR:** FR-RX-003
- **Config:** `rx_validity_days` (clinic-defined).

## D. Laboratory (LAB)

### BR-LAB-001 — Release requires verification
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Lab results.
- **Rule:** Results are visible to owners, sharing recipients and surgery readiness checks only after an authorised verifier has verified and released them. Self-verification is permitted only by organization policy and is flagged.
- **Validation:** Result state and verifier privilege.
- **On failure:** Refuse the release.
- **Related FR:** FR-LAB-007, FR-LAB-009
- **Config:** `allow_self_verification` (default: false).

### BR-LAB-002 — Sample rejection handling
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Rejected or lost samples.
- **Rule:** A reason is mandatory. Each dependent item moves to `AWAITING_RECOLLECTION` or `CANCELLED`, and the ordering vet is notified.
- **Validation:** At rejection.
- **On failure:** Refuse a rejection without a reason.
- **Related FR:** FR-LAB-004

### BR-LAB-003 — Correction after release
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Released results.
- **Rule:** A correction creates a new version. The previous version remains visible as superseded. Notifications go to the ordering vet, the owner (if it was owner-visible), sharing recipients who viewed it, and linked surgery cases.
- **Validation:** Versioning only.
- **On failure:** Refuse direct edits.
- **Related FR:** FR-LAB-006, FR-LAB-008, FR-LAB-011

### BR-LAB-004 — Flagging uses a range snapshot
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Quantitative results.
- **Rule:** The reference range version (species, age band, analyser) used for flagging is stored with the value. Changing a range does not re-flag past results.
- **Validation:** Range reference stored.
- **On failure:** Not applicable.
- **Related FR:** FR-LAB-001, FR-LAB-005, FR-LAB-009, FR-LAB-010

### BR-LAB-005 — Reference ranges are clinic-defined
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** The test catalogue.
- **Rule:** The platform ships no ranges. Ranges are entered and approved by the organization.
- **Validation:** Range approval status.
- **On failure:** Without a range, results are stored unflagged and labelled "no reference range".
- **Related FR:** FR-LAB-001

### BR-LAB-006 — Critical value acknowledgement
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Values beyond clinic-defined critical limits.
- **Rule:** An immediate alert goes to the ordering vet and must be acknowledged; it escalates if not acknowledged within the configured time.
- **Validation:** Alert lifecycle.
- **On failure:** Escalation.
- **Related FR:** FR-LAB-005, FR-NOT-007

### BR-LAB-007 — Sample sharing compatibility
- **Type:** Data Integrity Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Sample allocation.
- **Rule:** One sample may serve several tests only if the catalogue marks the sample type as acceptable for each test.
- **Validation:** At allocation.
- **On failure:** Refuse the allocation.
- **Related FR:** FR-LAB-001, FR-LAB-002, FR-LAB-003

## E. Surgery (SUR)

### BR-SUR-001 — Conditions to confirm the schedule
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Confirming a surgery schedule.
- **Rule:** The schedule becomes `CONFIRMED` only if (a) the case is approved by a qualified surgeon, (b) the current quotation version is accepted (or waived by the Branch Manager with a reason), and (c) a valid consent is bound to the current plan version. **Emergency path:** for `EMERGENCY` urgency, (b) can be deferred and (c) can be a documented verbal consent; if the owner is unreachable, the vet records the emergency necessity per clinic policy. All of this is audited.
- **Validation:** At confirmation.
- **On failure:** The schedule stays `TENTATIVE`.
- **Related FR:** FR-SUR-004, FR-SUR-005, FR-SUR-007

### BR-SUR-002 — Readiness gate at start
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Starting surgery.
- **Rule:** At the start, consent is still valid, the required pre-op results are released and marked reviewed, all mandatory clinic-defined checklist items are confirmed by named staff, and the deposit condition is satisfied or waived. An override is allowed only for the responsible surgeon in an emergency, with a reason.
- **Validation:** At the start event.
- **On failure:** Block the start.
- **Related FR:** FR-SUR-002, FR-SUR-008

### BR-SUR-003 — Consent bound to plan version
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Plan changes.
- **Rule:** A material change to the plan (procedures, approach, anaesthesia plan, a cost increase beyond the threshold) creates a new plan version and sets the existing consent to `INVALIDATED`. Re-consent is required.
- **Validation:** Plan version comparison.
- **On failure:** Readiness fails.
- **Related FR:** FR-SUR-003, FR-SUR-005

### BR-SUR-004 — Consent withdrawal
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Withdrawal of consent.
- **Rule:** Before the start: the case goes `ON_HOLD` and cannot start. After the start: the withdrawal is recorded and the clinical handling is documented by the surgeon. The system takes no automatic action.
- **Validation:** Case state.
- **On failure:** Not applicable.
- **Related FR:** FR-SUR-006

### BR-SUR-005 — End of surgery ≠ discharge
- **Type:** System Invariant · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Post-operative transitions.
- **Rule:** The end of the operation moves the case to `POST_OP`/`IN_RECOVERY` only. `DISCHARGED` requires a vet sign-off on the clinic-defined discharge criteria.
- **Validation:** State machine guard.
- **On failure:** Refuse the discharge.
- **Related FR:** FR-SUR-010, FR-SUR-014, FR-SUR-015, FR-SUR-016

### BR-SUR-006 — Intra-operative changes
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Unplanned procedures during surgery.
- **Rule:** These are allowed within the pre-authorised contingency clause of the consent. Beyond it: contact attempts are logged, and verbal consent is recorded if reached. If the owner is unreachable, the surgeon's documented clinical necessity applies per clinic policy, followed by post-op disclosure.
- **Validation:** Change event completeness.
- **On failure:** Refuse to save the change event without a decision basis.
- **Related FR:** FR-SUR-005, FR-SUR-012

### BR-SUR-007 — Cost variance disclosure
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Actual charges vs accepted quotation.
- **Rule:** If the actual charges exceed the accepted quotation (upper bound) by more than `variance_threshold`, the owner must be informed with an itemised explanation before the invoice is issued.
- **Validation:** At invoicing.
- **On failure:** Block the invoice issue until the notification is recorded.
- **Related FR:** FR-SUR-011
- **Config:** `variance_threshold` (PROPOSED 10%).

### BR-SUR-008 — Team composition
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Surgery scheduling.
- **Rule:** The team includes one responsible surgeon (`SURGERY` qualification) and one person responsible for anaesthesia monitoring. Whether these can be the same person is a clinic policy (OQ-13).
- **Validation:** At schedule confirmation.
- **On failure:** Refuse the confirmation.
- **Related FR:** FR-SUR-003, FR-SUR-007
- **Config:** `allow_surgeon_as_anesthetist` (default: false, NEED VALIDATION).

### BR-SUR-009 — Death or serious adverse event
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Adverse events.
- **Rule:**
  - Events are append-only.
  - Death sets the case `DECEASED` and the pet `DECEASED`.
  - Automated payment reminders are suppressed for the case.
  - An internal review task is created.
  - Communication uses a sensitive template.
- **Validation:** Event type.
- **On failure:** Not applicable.
- **Related FR:** FR-SUR-017, FR-MED-013

### BR-SUR-010 — Monitoring frequency is clinic-defined
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Anaesthesia and recovery monitoring.
- **Rule:** The parameters and intervals come from the clinic's protocol. The system alerts on missed intervals but does not define them.
- **Validation:** The protocol is attached to the case.
- **On failure:** Without a protocol, the case cannot start.
- **Related FR:** FR-SUR-009, FR-SUR-014

## Approved backend decisions

### Q54

**Approval of additional work.** Record the approving owner or authorized caregiver, covered scope, amount, timestamp, method and supporting evidence before added chargeable work. Methods cover digital confirmation, documented verbal agreement, signed document, accepted quotation and documented emergency override. Record the responsible clinician and reason for an override.
