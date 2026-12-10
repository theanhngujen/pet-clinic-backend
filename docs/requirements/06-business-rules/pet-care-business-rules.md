# Pet-care Business Rules (PET, GRM, HTL)

| Field | Value |
|---|---|
| Document ID | PHSMS-06-PETCARE |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [PET](../05-functional-requirements/customer-pet-management.md), [GRM](../05-functional-requirements/spa-grooming.md), [HTL](../05-functional-requirements/pet-hotel-boarding.md) |

## A. Pet identity and ownership (PET)

### BR-PET-001 — Single primary owner
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Pets.
- **Rule:** A Pet has exactly one current primary owner: a platform User, or, while the pet is unclaimed, an organization Customer. Ownership periods do not overlap and are kept as history.
- **Validation:** At ownership changes.
- **On failure:** Refuse.
- **Related FR:** FR-PET-001, FR-PET-012

### BR-PET-002 — Ownership transfer
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Transfers.
- **Rule:**
  - The current owner initiates and the new owner accepts. A clinic-assisted transfer requires evidence and a Branch Manager approval.
  - At the effective time: the previous owner and their caregivers lose access, the new owner gets the history visibility chosen by the previous owner, and organization-held records stay with their organizations.
  - Open boarding stays or surgery cases block the transfer.
- **Validation:** Preconditions.
- **On failure:** Refuse.
- **Related FR:** FR-PET-008

### BR-PET-003 — Caregiver delegation
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Delegations.
- **Rule:** A delegation is explicit (invitation plus acceptance), scoped, optionally time-limited, revocable at once by the owner, and automatically revoked on ownership transfer or pet death.
- **Validation:** Delegation state.
- **On failure:** Deny.
- **Related FR:** FR-PET-007, FR-PET-008, FR-GRM-008

### BR-PET-004 — Microchip uniqueness
- **Type:** Data Integrity Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Identifiers.
- **Rule:** A microchip number is unique among active pets on the platform. A conflict opens a resolution case and never auto-merges pets or reveals the other owner.
- **Validation:** Uniqueness check.
- **On failure:** Block the save and open a case.
- **Related FR:** FR-PET-006

### BR-PET-005 — Cross-organization sharing by owner consent
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Access to other organizations' records.
- **Rule:**
  - An organization can read another organization's records about a pet only under an active owner consent that names the recipient organization, categories and period.
  - Only owner-visible content is shareable.
  - Each access is audited and visible to the owner.
  - Revocation stops future access; data the recipient has already incorporated is not retracted (disclosed to the owner at grant time).
- **Validation:** Active consent matches the request.
- **On failure:** Deny.
- **Related FR:** FR-PET-011, FR-MED-008, FR-MED-012
- **Note:** Whether the originating organization must also consent (as data controller) is NEED VALIDATION (OQ-02).

### BR-PET-006 — Organization customer files are separate
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Customer records.
- **Rule:** An organization sees only the profile data the person shared with it, and only its own customer notes. Customer search never crosses organizations.
- **Validation:** Tenant check.
- **On failure:** Deny.
- **Related FR:** FR-PET-002, FR-PET-003

### BR-PET-007 — Valid weight for weight-based pricing
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Weight-tier pricing.
- **Rule:** Pricing uses the latest staff-measured weight within `weight_validity_days`. Otherwise the estimate shows a range and the final price is set after weighing.
- **Validation:** Weight age and source.
- **On failure:** Show a range.
- **Related FR:** FR-PET-004, FR-SVC-008, FR-GRM-001
- **Config:** `weight_validity_days` (PROPOSED 30).

## B. Grooming (GRM)

### BR-GRM-001 — Assessment before grooming
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Grooming items.
- **Rule:** An assessment with pre-existing conditions documented (photos where marks are found) is required before work begins.
- **Validation:** At the progress transition.
- **On failure:** Block.
- **Related FR:** FR-GRM-001

### BR-GRM-002 — Owner approval for add-ons and surcharges
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Add-ons and approval-required surcharges; price increases above the threshold after assessment.
- **Rule:** Approval is needed from the owner or a caregiver with the approval scope (in-app, or recorded verbal approval with staff identity and time) before performing the add-on or billing it.
- **Validation:** Approval record exists.
- **On failure:** Exclude from the invoice; block the start of the add-on.
- **Related FR:** FR-SVC-005, FR-GRM-002, FR-GRM-004, FR-APT-012

### BR-GRM-003 — Declined add-on
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** A declined or expired approval.
- **Rule:** Continue with the original scope, or stop if the owner chooses to stop (partial charge per BR-GRM-006). Staff cannot perform the declined work.
- **Validation:** Not applicable.
- **On failure:** Not applicable.
- **Related FR:** FR-GRM-004

### BR-GRM-004 — Health concerns and sedation
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Grooming incidents, non-cooperative pets.
- **Rule:** Groomers do not give medication or sedation. Health concerns are escalated to a vet (FR-GRM-006). Any sedation is a veterinary procedure under MED with its own consent.
- **Validation:** Grooming add-on catalogue excludes sedation items.
- **On failure:** Not applicable.
- **Related FR:** FR-GRM-006, FR-GRM-007

### BR-GRM-005 — Photo privacy
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Grooming and boarding photos.
- **Rule:** Photos are private to the organization and the owner (and authorised caregivers). Public or marketing use requires the owner's explicit, withdrawable consent per photo or as a blanket consent.
- **Validation:** Visibility flag plus consent.
- **On failure:** Not publishable.
- **Related FR:** FR-GRM-005, FR-GRM-009, FR-HTL-007

### BR-GRM-006 — Partial service charge
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Aborted or partially completed grooming.
- **Rule:** The charge follows the branch rule: per completed checklist step, a percentage, or no charge. Clinic-caused aborts are not charged.
- **Validation:** At item abort.
- **On failure:** Not applicable.
- **Related FR:** FR-GRM-007, FR-APT-013

### BR-GRM-007 — Authorised handover
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Handing a pet over after any service or stay.
- **Rule:** Only the owner or a caregiver with the "pick up" scope, or a person confirmed by the owner through a recorded channel, can collect the pet.
- **Validation:** Identity check recorded.
- **On failure:** Refuse the handover and contact the owner.
- **Related FR:** FR-GRM-008, FR-HTL-012, FR-SUR-015

## C. Boarding (HTL)

### BR-HTL-001 — No boarding overbooking
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Boarding reservations, extensions, kennel moves.
- **Rule:** For each kennel type and night: active reservations ≤ the number of kennels in service. Overbooking is not supported (DEC-17).
- **Validation:** Per-night capacity check, atomic (inherits BR-SCH-001).
- **On failure:** Reject with alternatives.
- **Related FR:** FR-HTL-001, FR-HTL-002, FR-HTL-003, FR-HTL-009, FR-HTL-010, FR-RPT-004

### BR-HTL-002 — Pre-stay requirements
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Reservation and check-in.
- **Rule:** The branch defines the requirements (vaccinations by disease, parasite control, health declaration, temperament). They are checked as a warning at reservation and are blocking at check-in, unless a manager overrides or a vet exempts with a reason.
- **Validation:** Eligibility evaluation.
- **On failure:** Block the check-in.
- **Related FR:** FR-ORG-008, FR-HTL-004

### BR-HTL-003 — Kennel readiness
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Kennel assignment.
- **Rule:** Only kennels with operational status `READY` can be assigned.
- **Validation:** Status check.
- **On failure:** Reject.
- **Related FR:** FR-HTL-005, FR-HTL-009, FR-HTL-014

### BR-HTL-004 — Belongings accountability
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Check-in and check-out.
- **Rule:** Belongings are listed at check-in (with photos for items of value) and reconciled at check-out. A discrepancy creates an incident record.
- **Validation:** Reconciliation checklist.
- **On failure:** Incident.
- **Related FR:** FR-HTL-005, FR-HTL-012

### BR-HTL-005 — Medication during stay
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Medication given to boarding pets.
- **Rule:** Only owner-provided medication per the written instructions recorded at check-in, or medication under a vet order, is given. Each dose is logged (given, refused, missed).
- **Validation:** The care plan task exists.
- **On failure:** Refuse unlisted administrations.
- **Related FR:** FR-HTL-006, FR-RX-005

### BR-HTL-006 — Emergency care during stay
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Health concerns during a stay.
- **Rule:** The owner is notified at once. Care proceeds within the emergency-care consent (limit and scope) recorded at check-in. Beyond it, owner approval is needed, except for a vet-documented emergency necessity.
- **Validation:** Consent limit vs charges.
- **On failure:** Hold for approval.
- **Related FR:** FR-HTL-005, FR-HTL-006, FR-HTL-008

### BR-HTL-007 — Extension subject to availability
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Extensions.
- **Rule:** Extensions never displace confirmed reservations of other pets. Alternatives are offered: same type with a kennel move, another type, or another branch.
- **Validation:** Capacity check.
- **On failure:** Show alternatives.
- **Related FR:** FR-HTL-010

### BR-HTL-008 — Early and late departure charges
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Early or late check-in and check-out.
- **Rule:** Charges follow the snapshotted boarding policy (e.g. late check-out after the cut-off = a fraction of a night; early departure = nights stayed plus N nights penalty, or none).
- **Validation:** At check-out.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-008, FR-HTL-011, FR-HTL-012

### BR-HTL-009 — Overdue pick-up escalation
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Stays past check-out plus grace.
- **Rule:** Charges continue at the policy rate. The contact escalation steps are logged and the manager is alerted at configured thresholds. The final disposition after `abandonment_days` is a recorded manager decision based on legal advice (OQ-07). The system never automates disposal.
- **Validation:** Escalation log.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-008, FR-HTL-013

### BR-HTL-010 — Charge unit and cut-off times
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Boarding pricing.
- **Rule:** The branch chooses the charge unit (per night or per calendar day) and the check-in/check-out cut-off times. The night count = number of nights between the check-in date and the check-out date in the branch time zone.
- **Validation:** Pricing calculation.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-008, FR-HTL-002, FR-HTL-011

### BR-HTL-011 — Isolation for suspected contagion
- **Type:** Clinical Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Boarding pets with suspected contagious disease.
- **Rule:** The pet is moved to an isolation-capable kennel, or referred if none is available. Kennels used by such pets require deep disinfection before `READY`.
- **Validation:** Kennel flag.
- **On failure:** Not applicable.
- **Related FR:** FR-HTL-008, FR-HTL-014
