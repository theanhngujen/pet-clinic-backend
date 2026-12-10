# FR – Spa & Grooming (GRM)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-GRM |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Pet-care Rules](../06-business-rules/pet-care-business-rules.md), [Grooming Workflow](../09-business-workflows/grooming-workflow.md) |

**Model:** a grooming service is a ServiceOrderItem of domain type `GROOMING`. Execution progress uses the item state machine ([SM-04](../11-state-machines.md#sm-04-serviceorderitem)). The GroomingRecord holds the assessment, checklist, photos, incidents and handover data ([SM-11](../11-state-machines.md#sm-11-groomingrecord)).

---

### FR-GRM-001 — Pre-grooming assessment
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Groomer (primary); Pet Owner (secondary, present at drop-off)
- **Trigger:** Grooming item started.
- **Preconditions:** Item `WAITING`.
- **Inputs:** Weight, coat type and condition (e.g. matting level), skin or ear observations, existing injuries or marks, behaviour, before-photos, owner requests.
- **Behavior:** The system shall require the assessment before grooming can proceed. Pre-existing marks are documented with photos so they are not later blamed on the service.
- **Outputs → Post:** GroomingRecord `ASSESSED`.
- **Business Rules:** BR-GRM-001, BR-PET-007
- **Dependencies:** FR-PET-004
- **AC:**
  - AC1: Given no assessment, When the groomer tries to mark grooming in progress, Then the action is refused.

### FR-GRM-002 — Confirm final price after assessment
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Groomer, Receptionist (primary); Pet Owner (secondary)
- **Trigger:** The assessment changes the pricing basis (weight tier, coat type).
- **Preconditions:** Assessment done.
- **Inputs:** Re-evaluated tier.
- **Behavior:** The system shall recompute the price. If it differs from the booking estimate by more than the configured threshold, it requires owner acknowledgement before continuing.
- **Outputs → Post:** Confirmed price on the item.
- **Business Rules:** BR-FIN-012, BR-GRM-002
- **Dependencies:** FR-SVC-008
- **AC:**
  - AC1: Given an estimate of 200,000 VND and a reassessed price of 300,000 VND, When the threshold is 10%, Then owner acknowledgement is required.

### FR-GRM-003 — Grooming checklist
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Groomer (primary)
- **Trigger:** During service.
- **Preconditions:** `ASSESSED`.
- **Inputs:** Checklist items from the service template (bath, dry, trim, nails, ears…), each done / skipped with a reason.
- **Behavior:** The system shall track checklist completion and show progress to the owner.
- **Outputs → Post:** Checklist state.
- **Business Rules:** –
- **Dependencies:** FR-GRM-001
- **AC:**
  - AC1: Given a skipped item, Then a reason is mandatory and visible on the handover summary.

### FR-GRM-004 — Propose add-on or surcharge
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Groomer (primary); Pet Owner, Authorized Caregiver (secondary, approver)
- **Trigger:** An additional need is found (e.g. de-matting, flea bath).
- **Preconditions:** Item in progress.
- **Inputs:** Add-on service or surcharge, price, reason, optional photo.
- **Behavior:** The system shall send an approval request to the owner (in-app, or recorded verbal approval with the staff member's identity and time). The add-on stays `PENDING` until approved, and declining keeps the original scope (BR-GRM-003).
- **Outputs → Post:** Add-on `APPROVED`/`DECLINED`/`EXPIRED`.
- **Business Rules:** BR-GRM-002, BR-GRM-003
- **Dependencies:** FR-APT-012, FR-NOT-001
- **AC:**
  - AC1: Given a declined add-on, Then it cannot be added to the invoice.
  - AC2: Given no response within the configured time, Then the request expires and the groomer is alerted to proceed with the original scope.

### FR-GRM-005 — Record completion with photos
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Groomer (primary); Pet Owner (secondary)
- **Trigger:** Service finished.
- **Preconditions:** Checklist complete or skipped items have reasons.
- **Inputs:** After-photos, notes, products used (optional stock consumption).
- **Behavior:** The system shall complete the GroomingRecord and the item, notify the owner that the pet is ready, and store photos privately (BR-GRM-005).
- **Outputs → Post:** Item `COMPLETED`; owner notified.
- **Business Rules:** BR-GRM-005, BR-INV-003
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given completion, Then the owner receives a "ready for pick-up" notification once.

### FR-GRM-006 — Record incident and escalate to a vet
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Groomer (primary); Veterinarian, Branch Manager, Pet Owner (secondary)
- **Trigger:** Injury, distress, or a health concern discovered.
- **Preconditions:** Item in progress.
- **Inputs:** Incident type, description, time, photos, immediate action, severity.
- **Behavior:** The system shall record the incident, pause the item, and notify the Branch Manager and the owner. If a vet assessment is requested it adds a vet exam item to the same ServiceOrder, subject to owner approval for charges unless policy waives charges for clinic-caused incidents.
- **Outputs → Post:** Incident record; item `PAUSED`; optional exam item.
- **Business Rules:** BR-GRM-004, BR-MED-008
- **Dependencies:** FR-APT-012
- **AC:**
  - AC1: Given an incident marked "caused during service", Then the follow-up exam is added with a zero-charge flag pending manager review.

### FR-GRM-007 — Stop service for non-cooperation
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Groomer (primary); Pet Owner (secondary)
- **Trigger:** The pet cannot be groomed safely.
- **Preconditions:** Item in progress.
- **Inputs:** Reason, completed checklist portion, recommendation (e.g. vet consultation about sedation, done only by a vet).
- **Behavior:** The system shall abort the item with a partial-completion record, apply the partial charge policy, and notify the owner. Sedation is never offered as a grooming add-on.
- **Outputs → Post:** Item `ABORTED`.
- **Business Rules:** BR-GRM-004, BR-GRM-006
- **Dependencies:** FR-APT-013
- **AC:**
  - AC1: Given an abort at bath-only completed, Then the charge follows the configured partial rule and the reason is on the invoice line.

### FR-GRM-008 — Hand over the pet to the owner
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Receptionist, Groomer (primary); Pet Owner, Authorized Caregiver (secondary)
- **Trigger:** Pick-up.
- **Preconditions:** Item terminal.
- **Inputs:** Pick-up person identity (owner, or caregiver with scope "pick up"), handover notes.
- **Behavior:** The system shall verify that the person picking up is authorised, record the handover time and person, and show the summary (services done, skipped items, incidents).
- **Outputs → Post:** GroomingRecord `HANDED_OVER`.
- **Business Rules:** BR-GRM-007, BR-PET-003
- **Dependencies:** FR-PET-007
- **AC:**
  - AC1: Given a person who is neither owner nor authorised caregiver, Then handover requires the owner's confirmation and is audited.

### FR-GRM-009 — Grooming history and preferences
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Groomer, Pet Owner (primary)
- **Trigger:** Booking or service start.
- **Preconditions:** –
- **Inputs:** Preferences (style, blade length, sensitivities).
- **Behavior:** The system shall show past grooming records, photos and stored preferences to the assigned groomer.
- **Outputs → Post:** –
- **Business Rules:** BR-GRM-005
- **Dependencies:** FR-GRM-005
- **AC:**
  - AC1: Given stored preferences, Then they appear on the job card at assessment.
