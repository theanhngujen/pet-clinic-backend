# FR – Customer & Pet Management (PET)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-PET |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Pet-care Rules](../06-business-rules/pet-care-business-rules.md), [12 Domain Model](../12-conceptual-domain-model.md) (Pet identity), [17 Security & Privacy](../17-security-and-privacy.md) |

**Module purpose:** a platform-level Pet identity owned by a primary owner (DEC-02). Organization-scoped customer files. Caregivers. Ownership history. Owner-controlled sharing.

---

### FR-PET-001 — Create pet profile (owner)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner (primary)
- **Trigger:** Owner adds a pet.
- **Preconditions:** Owner verified.
- **Inputs:** Name, species, breed (reference list or free text), sex, neuter status, date of birth or estimated age, colour/markings, photo.
- **Behavior:** The system shall create a Pet with the owner as primary owner and start the ownership history.
- **Outputs → Post:** Pet `ACTIVE`.
- **Business Rules:** BR-PET-001, BR-DAT-004
- **Dependencies:** FR-AUTH-002
- **AC:**
  - AC1: Given a new pet with an estimated age, Then the date of birth is stored as estimated and labelled "estimated" wherever displayed.

### FR-PET-002 — Register walk-in customer and pet (staff)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist (primary); Pet Owner (secondary)
- **Trigger:** A customer without an account arrives or calls.
- **Preconditions:** Staff in branch context.
- **Inputs:** Customer name and phone; pet basic data.
- **Behavior:** The system shall search existing organization customers by phone first. If none is found, it shall create an organization Customer and an unclaimed Pet. The owner can later claim them by verifying the same phone (FR-AUTH-002), which links the Customer to the User after confirmation. Shared, recycled or ambiguous numbers require clinic confirmation or additional evidence.
- **Outputs → Post:** Customer and Pet created; claim invitation optional.
- **Business Rules:** BR-PET-006, BR-DAT-012
- **Dependencies:** FR-PET-003
- **AC:**
  - AC1: Given an existing customer with the same phone in this organization, When registering, Then the receptionist is shown the match before a new record can be created.
  - AC2: Given an owner who verifies the phone used at the clinic, When claiming, Then the clinic's pet appears in the owner's portal after the owner confirms.

### FR-PET-003 — Maintain organization customer file
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist (primary); Pet Owner (secondary)
- **Trigger:** First booking or visit with an organization.
- **Preconditions:** –
- **Inputs:** Contact details shared with the organization, preferred channel, notes, linked pets.
- **Behavior:** The system shall keep one Customer record per person per organization. It holds only the data shared with that organization. When the person books online, the platform profile fields they choose are shared.
- **Outputs → Post:** Customer record.
- **Business Rules:** BR-PET-006, BR-SEC-001
- **Dependencies:** –
- **AC:**
  - AC1: Given an owner who has visited Org A only, When Org B staff search by that phone, Then no result is returned.

### FR-PET-004 — Record pet measurements
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinary Technician, Veterinarian, Groomer, Boarding Staff (primary); Pet Owner (secondary, self-reported)
- **Trigger:** Intake, grooming assessment, boarding check-in, owner update.
- **Preconditions:** Pet exists.
- **Inputs:** Weight (kg), date/time, source (staff-measured or owner-reported), optional body condition score.
- **Behavior:** The system shall append the measurement to the weight history with its source and never overwrite earlier values. Weight-based pricing uses the latest staff-measured weight within the validity window.
- **Outputs → Post:** Measurement added.
- **Business Rules:** BR-PET-007, BR-DAT-004
- **Dependencies:** –
- **AC:**
  - AC1: Given an owner-reported weight, Then it is labelled "owner-reported" and is not used for pricing if the policy requires a staff-measured weight.

### FR-PET-005 — Record allergies and alerts
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary); Pet Owner, Receptionist, Groomer (secondary, report only)
- **Trigger:** Information received.
- **Preconditions:** Pet exists.
- **Inputs:** Allergen/substance, reaction, severity, source, status (suspected/confirmed); behavioural alert (e.g. bites).
- **Behavior:** The system shall store allergies and alerts. Owner- or staff-reported entries are marked unverified until a veterinarian confirms them. Active alerts are shown on every pet header to every role that can access the pet.
- **Outputs → Post:** Alert list updated.
- **Business Rules:** BR-MED-006, BR-DAT-004
- **Dependencies:** –
- **AC:**
  - AC1: Given an active "aggressive – muzzle required" alert, When a Groomer opens the job, Then the alert is displayed prominently.

### FR-PET-006 — Record identifiers (microchip)
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Receptionist (primary)
- **Trigger:** Microchip implanted or read.
- **Preconditions:** Pet exists.
- **Inputs:** Identifier type, value, implant date, implanting organization.
- **Behavior:** The system shall check the identifier for uniqueness among active pets on the platform. A conflict is reported for resolution and never auto-merges pets.
- **Outputs → Post:** Identifier recorded or conflict case opened.
- **Business Rules:** BR-PET-004
- **Dependencies:** –
- **AC:**
  - AC1: Given a microchip already on another active pet, When it is entered, Then the save is blocked and the conflict is shown without revealing the other owner's personal data.

### FR-PET-007 — Manage authorized caregivers
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner (primary); Authorized Caregiver (secondary)
- **Trigger:** Owner invites a person.
- **Preconditions:** Owner of the pet.
- **Inputs:** Invitee phone, scopes (book, pick up, view records, approve add-on charges), optional expiry.
- **Behavior:** The system shall create a delegation after the invitee accepts and apply its scopes. The owner can revoke it at any time with immediate effect.
- **Outputs → Post:** Delegation active/revoked.
- **Business Rules:** BR-PET-003, BR-SEC-008
- **Dependencies:** FR-AUTH-001
- **AC:**
  - AC1: Given a caregiver with scope "pick up" only, When they try to view lab results, Then access is denied.
  - AC2: Given an expired delegation, When the caregiver books, Then the booking is refused.

### FR-PET-008 — Transfer pet ownership
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner (primary); new owner, Receptionist (secondary)
- **Trigger:** Owner initiates a transfer, or clinic-assisted transfer with evidence.
- **Preconditions:** Pet `ACTIVE`; no open boarding stay or surgery case. Unpaid balances stay with the previous owner's customer record.
- **Inputs:** New owner phone, effective date, sharing choices for history (all owner-visible history / vaccinations only / none).
- **Behavior:** The system shall transfer ownership after the new owner accepts, close the previous ownership period, revoke the previous owner's and their caregivers' access, and give the new owner the chosen history visibility. Keep the same active Pet and vaccination plan, resolve outstanding deposited bookings first, and re-evaluate recipients. Records held by organizations stay with their authors.
- **Outputs → Post:** New ownership period; history kept.
- **Business Rules:** BR-PET-002, BR-PET-003
- **Dependencies:** FR-PET-007
- **AC:**
  - AC1: Given a transfer accepted at time T, When the previous owner opens the pet after T, Then access is denied.
  - AC2: Given "vaccinations only" was chosen, Then the new owner sees vaccination history but not earlier encounter summaries.

### FR-PET-009 — Record pet death
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary, clinical); Pet Owner (primary, self-report)
- **Trigger:** Death during care, euthanasia, or owner report.
- **Preconditions:** Pet `ACTIVE`.
- **Inputs:** Date, source (clinical or owner-reported), optional note.
- **Behavior:** The system shall set the pet to `DECEASED`, cancel future appointments and reservations (clinic-initiated rules for financial treatment), stop all reminders and marketing, and keep all records read-only. Owner-reported deaths can be reverted by the owner within a configurable period; clinically recorded deaths can only be corrected by a veterinarian addendum.
- **Outputs → Post:** Pet `DECEASED`.
- **Business Rules:** BR-MED-007
- **Dependencies:** FR-MED-013, FR-APT-007
- **AC:**
  - AC1: Given a deceased pet, Then no vaccination reminder is generated afterwards.

### FR-PET-010 — Record owner-provided health history
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner (primary)
- **Trigger:** Owner adds past history or documents.
- **Preconditions:** Owner of the pet.
- **Inputs:** Past conditions, medications, external vaccination entries (see FR-VAC-006), document uploads.
- **Behavior:** The system shall store owner-provided history labelled "owner-provided, unverified", separate from clinical records.
- **Outputs → Post:** Entries stored.
- **Business Rules:** BR-DAT-004, BR-VAC-004
- **Dependencies:** FR-MED-009
- **AC:**
  - AC1: Given an owner-provided entry, Then it can never appear as a clinician-authored record.

### FR-PET-011 — Grant and revoke cross-organization sharing
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner (primary); receiving Veterinarian (secondary)
- **Trigger:** Owner shares with a new clinic, or a clinic requests access.
- **Preconditions:** Owner of the pet.
- **Inputs:** Recipient organization, categories (vaccinations, encounter summaries, released lab results, prescriptions, surgery summaries, allergies), period, purpose.
- **Behavior:** The system shall record a versioned consent and give the recipient read access to the owner-visible records in the chosen categories during the period. Revocation stops future access immediately. Information the recipient has already copied into its own record stays there, as explained to the owner at grant time.
- **Outputs → Post:** Consent `ACTIVE`/`REVOKED`; access audited.
- **Business Rules:** BR-PET-005, BR-SEC-007, BR-DAT-002
- **Dependencies:** FR-AUTH-010
- **AC:**
  - AC1: Given a consent for "vaccinations" only, When Org B opens the shared view, Then only vaccination records are visible.
  - AC2: Given a revocation at T, When Org B requests the shared view after T, Then access is denied. Org B's own encounter, which referenced the data, is unchanged.

### FR-PET-012 — Merge duplicate customers or pets within an organization
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Branch Manager (primary)
- **Trigger:** Duplicate detected.
- **Preconditions:** Both records belong to the same organization; neither is linked to a different platform owner.
- **Inputs:** Survivor and duplicate.
- **Behavior:** The system shall re-point all references to the survivor, keep the duplicate as a merged alias for traceability, and record an audit entry. Pets linked to different verified owners cannot be merged.
- **Outputs → Post:** Single record.
- **Business Rules:** BR-DAT-002, BR-DAT-012, BR-PET-001
- **Dependencies:** –
- **AC:**
  - AC1: Given a merge, Then all appointments, invoices and records of the duplicate appear under the survivor and the action is audited.

### FR-PET-013 — View pet health timeline (owner portal)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Pet Owner, Authorized Caregiver (primary)
- **Trigger:** Owner opens the pet.
- **Preconditions:** Access rights.
- **Inputs:** Filters.
- **Behavior:** The system shall show a chronological timeline of owner-visible items from every organization: visits, finalized encounter summaries, vaccinations and next due dates, released lab results, prescriptions, grooming and boarding history, surgery summaries, and owner-provided entries (labelled).
- **Outputs → Post:** Timeline.
- **Business Rules:** BR-SEC-007, BR-DAT-004
- **Dependencies:** FR-MED-010, FR-LAB-007
- **AC:**
  - AC1: Given a draft (unfinalized) encounter, Then it does not appear in the owner timeline.

### FR-PET-014 — QR pet passport
- **Priority:** COULD · **Release:** R4 · **Status:** DEFERRED · **Objective:** BO-03
- **Actors:** Pet Owner (primary); Guest (secondary, scanner)
- **Trigger:** Owner generates a QR code.
- **Preconditions:** Pet exists.
- **Inputs:** Fields to show (minimum: pet name, rabies vaccination status, owner contact preference), expiry.
- **Behavior:** The system shall generate an opaque, revocable, expiring token. Scanning shows only the selected minimal data. No direct record identifiers are exposed.
- **Outputs → Post:** Token active.
- **Business Rules:** BR-SEC-012
- **Dependencies:** NFR-SEC-09
- **AC:**
  - AC1: Given a revoked token, When scanned, Then no pet data is shown.

## Approved backend decisions

### Q15

**Walk-in ownership.** Reception can register a Customer and an unclaimed Pet without a User. Claiming requires a verified contact and confirmation. Close the Customer ownership period and open a User ownership period, preserving both.

### Q16

**Shared or reassigned phone.** Customer contact numbers may repeat. An active verified phone identifies one platform User. If a claim has multiple matches or evidence of number reassignment, require independent evidence or clinic confirmation before linking. Keep one linked Customer per organization and User.

### Q18

**Delegation and liability.** Each pet has one current primary owner and may have multiple caregivers with explicit scopes. Only the owner can transfer ownership, delegate or grant record sharing. Default the liable Customer to the owner's customer file. Record the booking actor and actual payer separately.

### Q19

**Transfer to another owner.** Keep the platform pet ID ACTIVE. Resolve appointments with deposits before transfer. Close the old ownership period, revoke its delegations and sharing consents and apply the selected history visibility. Old debt stays with the original Customer. Preserve the vaccination plan and re-evaluate reminder recipients and access.
