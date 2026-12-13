# FR – Medical Examination & Treatment (MED)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-MED |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Medical Rules](../06-business-rules/medical-business-rules.md), [Medical Workflow](../09-business-workflows/medical-workflow.md), [RX](prescription-management.md), [LAB](laboratory-diagnostics.md), [SUR](advanced-surgery.md) |

**Terminology:**
- **Medical Encounter:** one clinical contact (exam, screening, procedure visit). One ServiceOrderItem of type EXAM/PROCEDURE creates one encounter.
- **Medical Record:** the encounter's documented content (SOAP, diagnoses, procedures, attachments) and its versions.
- **Treatment Episode:** groups the encounters for one clinical problem over time.

Lab orders are specified in LAB (FR-LAB-002), surgery requests in SUR (FR-SUR-001) and prescriptions in RX. MED does not duplicate them.

---

### FR-MED-001 — Intake and triage
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinary Technician, Receptionist (primary)
- **Trigger:** Check-in of an exam item.
- **Preconditions:** ServiceOrder open.
- **Inputs:** Chief complaint (owner's words), weight, vital signs (clinic-configured set), urgency.
- **Behavior:** The system shall record intake data linked to the item. It shows active alerts and allergies, and appends the weight to the measurement history.
- **Outputs → Post:** Intake recorded; queue priority updated.
- **Business Rules:** BR-DAT-004, BR-MED-006
- **Dependencies:** FR-PET-004, FR-APT-010
- **AC:**
  - AC1: Given an urgency raised to `URGENT`, Then the queue reorders and the change is audited.

### FR-MED-002 — Open medical encounter
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Vet starts an exam, screening or procedure item.
- **Preconditions:** Item `WAITING`; vet assigned or claims it.
- **Inputs:** –
- **Behavior:** The system shall create an Encounter in `DRAFT` linked to the pet, ServiceOrderItem, branch and attending vet, and show the pet's history (FR-MED-012). A lightweight "screening" template is available for vaccination visits.
- **Outputs → Post:** Encounter `DRAFT`; item `IN_PROGRESS`.
- **Business Rules:** BR-MED-001
- **Dependencies:** FR-APT-013
- **AC:**
  - AC1: Given a user without the `VETERINARIAN` role, When starting an encounter, Then it is refused.

### FR-MED-003 — Record SOAP clinical notes
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary); Veterinary Technician (secondary, objective data)
- **Trigger:** During or after the exam.
- **Preconditions:** Encounter `DRAFT`.
- **Inputs:** Subjective (history, complaint), Objective (exam findings by body system, vitals), Assessment (narrative), Plan (narrative plus links to orders).
- **Behavior:** The system shall save notes as drafts with autosave and optimistic concurrency. Simultaneous edits never overwrite each other silently.
- **Outputs → Post:** Draft updated.
- **Business Rules:** BR-DAT-006
- **Dependencies:** FR-MED-002
- **AC:**
  - AC1: Given two users editing the same draft, When the second saves on a stale version, Then a conflict is reported and no content is lost.

### FR-MED-004 — Record diagnoses
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Assessment.
- **Preconditions:** Encounter `DRAFT`, or an addendum on a finalized encounter.
- **Inputs:** One or more diagnoses: term (from a clinic-maintained list or free text), status (`PROVISIONAL`, `CONFIRMED`, `RULED_OUT`), primary flag, onset, linked episode.
- **Behavior:** The system shall store multiple diagnoses per encounter and keep their status history. A later confirmation or rule-out in another encounter updates the episode, while the original encounter keeps its original status.
- **Outputs → Post:** Diagnoses.
- **Business Rules:** BR-MED-004, BR-MED-005
- **Dependencies:** FR-MED-006
- **AC:**
  - AC1: Given a provisional diagnosis confirmed after lab results in a later encounter, Then the episode shows "confirmed on <date> by <vet>" and the first encounter still shows "provisional".
- **Note:** The diagnosis coding system (none, clinic list, or a standard veterinary terminology) is NEED VALIDATION (OQ-06).

### FR-MED-005 — Record procedures and outpatient treatments
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Veterinary Technician (primary)
- **Trigger:** In-clinic treatment (e.g. injection, wound care, fluid therapy).
- **Preconditions:** Encounter exists.
- **Inputs:** Procedure, performer, time, drugs or consumables used (item, batch, quantity), notes.
- **Behavior:** The system shall record the procedure, create the stock consumption for the materials used (exactly once), and add chargeable lines to the ServiceOrder (for chargeable procedures and materials).
- **Outputs → Post:** Procedure record; stock movement; charge lines.
- **Business Rules:** BR-INV-002, BR-INV-003, BR-MED-008
- **Dependencies:** FR-INV-005, FR-APT-012
- **AC:**
  - AC1: Given 2 ml of a drug from batch X, Then on-hand stock of X decreases by 2 ml in base units, once.

### FR-MED-006 — Manage treatment episodes
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** A new problem, or a link to an existing one.
- **Preconditions:** Encounter exists.
- **Inputs:** Episode title, status (`ACTIVE`, `RESOLVED`, `CHRONIC`), linked encounters.
- **Behavior:** The system shall allow an encounter to contribute to several episodes and group encounters, diagnoses, lab results and prescriptions for each problem and show progress over time.
- **Outputs → Post:** Episode.
- **Business Rules:** BR-MED-004
- **Dependencies:** FR-MED-002
- **AC:**
  - AC1: Given an episode with 3 encounters, Then its view lists them chronologically with diagnoses and released lab results.

### FR-MED-007 — Schedule follow-up
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary); Receptionist, Pet Owner (secondary)
- **Trigger:** The plan includes a recheck.
- **Preconditions:** Encounter exists.
- **Inputs:** Recommended date or interval, reason, service.
- **Behavior:** The system shall create a follow-up recommendation. It offers to book an appointment immediately and schedules reminders if none is booked.
- **Outputs → Post:** Follow-up `RECOMMENDED`/`BOOKED`/`COMPLETED`/`MISSED`.
- **Business Rules:** BR-SCH-003
- **Dependencies:** FR-APT-003, FR-NOT-002
- **AC:**
  - AC1: Given a recommended follow-up with no booking by the date, Then it becomes `MISSED` and appears in the clinic's call-back list.

### FR-MED-008 — Refer or transfer the patient
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary); Pet Owner (secondary)
- **Trigger:** The case needs another facility (specialist, imaging, inpatient or emergency care not offered).
- **Preconditions:** Encounter exists.
- **Inputs:** Receiving facility (on-platform organization or free text), reason, urgency, summary, attachments.
- **Behavior:** The system shall generate a referral letter (PDF). If the receiving organization is on the platform and the owner consents, it creates a scoped sharing consent (FR-PET-011) for the referral.
- **Outputs → Post:** Referral record.
- **Business Rules:** BR-PET-005
- **Dependencies:** FR-PET-011
- **AC:**
  - AC1: Given the owner declines sharing, Then only the PDF letter is produced and no platform access is granted.

### FR-MED-009 — Manage medical documents and images
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Veterinary Technician (primary); Pet Owner (secondary, owner-provided)
- **Trigger:** Upload.
- **Preconditions:** Encounter or pet exists.
- **Inputs:** File (allowed types: images, PDF), category, description.
- **Behavior:** The system shall store files privately (NFR-SEC-07), link them to the encounter or pet, label their source and visibility (staff-only or owner-visible), and never serve them through public URLs.
- **Outputs → Post:** Document.
- **Business Rules:** BR-DAT-004, BR-SEC-007
- **Dependencies:** EXT-07
- **AC:**
  - AC1: Given an executable file renamed to .jpg, Then the upload is rejected.

### FR-MED-010 — Finalize encounter
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary, attending)
- **Trigger:** Vet signs off.
- **Preconditions:** Encounter `DRAFT`; mandatory fields set (clinic-configured).
- **Inputs:** Confirmation, owner-visible summary (instructions to the owner).
- **Behavior:** The system shall lock the record content as version 1, record the signer and time, publish the owner-visible summary, and complete the ServiceOrderItem if all linked work is done.
- **Outputs → Post:** Encounter `FINALIZED`.
- **Business Rules:** BR-MED-001, BR-MED-002, BR-MED-003
- **Dependencies:** FR-MED-003
- **AC:**
  - AC1: Given a finalized encounter, When anyone attempts to edit its content directly, Then the system refuses and offers an addendum.

### FR-MED-011 — Amend a finalized record (addendum)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Correction or late information.
- **Preconditions:** Encounter `FINALIZED`.
- **Inputs:** Addendum text or corrected fields, reason (mandatory).
- **Behavior:** The system shall create a new version containing the change. The previous version stays readable, the author, time and reason are recorded, and anyone who received the record (owner, sharing recipients) is notified that it was amended.
- **Outputs → Post:** Encounter `AMENDED` (version n+1).
- **Business Rules:** BR-MED-002, BR-DAT-001
- **Dependencies:** FR-MED-010
- **AC:**
  - AC1: Given an amendment, Then the record history shows both versions and the differences.

### FR-MED-012 — View clinical history
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Veterinary Technician (primary)
- **Trigger:** Opening a pet in clinical context.
- **Preconditions:** Access rights.
- **Inputs:** Filters.
- **Behavior:** The system shall show this organization's records for the pet, plus records shared by other organizations under an active consent (labelled with their source), plus owner-provided entries (labelled). Each view of shared records is audited.
- **Outputs → Post:** History view.
- **Business Rules:** BR-SEC-001, BR-PET-005, BR-DAT-002
- **Dependencies:** FR-PET-011
- **AC:**
  - AC1: Given no active consent, Then no other organization's records are visible.

### FR-MED-013 — Record death or euthanasia clinically
- **Priority:** MUST · **Release:** R1 · **Status:** NEED VALIDATION · **Objective:** BO-03
- **Actors:** Veterinarian (primary); Pet Owner (secondary)
- **Trigger:** Death in care, or euthanasia.
- **Preconditions:** Encounter or surgery case exists.
- **Inputs:** Time, circumstances, cause (if known), euthanasia consent evidence (if applicable), body handling instructions.
- **Behavior:** The system shall record the outcome in the encounter, require consent evidence for euthanasia, and trigger FR-PET-009. Financial handling follows the normal invoice flow with a configurable sensitive-communication template.
- **Outputs → Post:** Clinical death record; pet `DECEASED`.
- **Business Rules:** BR-MED-007, BR-SUR-009
- **Dependencies:** FR-PET-009
- **AC:**
  - AC1: Given euthanasia without recorded consent evidence, When finalizing, Then the system refuses.

## Approved backend decisions

### Q23

**Multiple clinicians.** For independent general and specialist consultations within one visit, create two ServiceOrderItems and two Encounters with separate attending vets and signatures. Use StaffAssignment for assistants.

### Q24

**Episodes across visits.** Encounters remain independent records. A TreatmentEpisode spans visits and one Encounter may address several episodes. Link them through encounter_episode, restricted to the same organization and pet.
