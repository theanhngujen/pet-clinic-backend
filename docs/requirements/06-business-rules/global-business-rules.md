# Global Business Rules (SEC, DAT, ORG)

| Field | Value |
|---|---|
| Document ID | PHSMS-06-GLOBAL |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [03 Actors](../03-stakeholders-and-actors.md), [17 Security & Privacy](../17-security-and-privacy.md), [AUTH FRs](../05-functional-requirements/authentication-authorization.md) |

## A. Authorization rules (SEC)

### BR-SEC-001 — Tenant isolation
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Every organization-scoped record (customers, clinical, financial, inventory, operational).
- **Rule:** Each organization-scoped record belongs to exactly one Organization. It can be accessed only by (a) members of that organization within their scope, (b) a recipient organization under an active sharing consent for owner-visible categories (BR-PET-005), (c) the pet owner for owner-visible data, or (d) a break-glass grant (BR-SEC-005).
- **Validation:** The server checks tenant ownership of the target object on every request. Tenant identity is taken from the authenticated context, never from client input alone.
- **On failure:** Respond as "not found", write a security audit event, and count it towards anomaly detection.
- **Related FR:** FR-AUTH-010, FR-AUTH-012, FR-PET-003, FR-MED-012, FR-NOT-006

### BR-SEC-002 — Branch scope
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Branch-scoped role assignments.
- **Rule:** A branch-scoped role grants its permissions only for records of the assigned branches. Organization-scoped roles (ORG_OWNER) cover all branches. Customer and pet master data are organization-wide (readable by all branches of the organization); operational, financial and inventory records are branch-owned.
- **Validation:** The branch of the target record is within the membership's scope.
- **On failure:** Deny and audit.
- **Related FR:** FR-AUTH-009, FR-STF-003, FR-INV-002, FR-RPT-006, FR-RPT-008, FR-APT-018

### BR-SEC-003 — Least privilege and context separation
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Permission evaluation.
- **Rule:** Effective permissions are the union of the roles assigned within the **active** organization context only. Permissions never combine across organizations, or between the owner context and the staff context.
- **Validation:** The authorization check uses only the assignments of the active context.
- **On failure:** Deny.
- **Related FR:** FR-AUTH-008, FR-AUTH-009, FR-AUTH-012

### BR-SEC-004 — Clinical record access
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Encounters, diagnoses, prescriptions, lab results, surgery records, documents.
- **Rule:**
  - (a) Write, finalize and amend are limited to the clinical roles named in each FR, with a valid qualification where required.
  - (b) Branch Manager and Organization Owner see administrative summaries by default. Full clinical read is an organization setting (off by default) and is audited. They can never write clinical content.
  - (c) Platform Administrator has no clinical access.
  - (d) Non-clinical roles (Groomer, Boarding Staff, Receptionist, Cashier, Inventory Staff) see only alerts, allergies, care instructions and the identifiers needed for their task.
- **Validation:** Permission plus qualification plus field-level visibility class.
- **On failure:** Deny and audit.
- **Related FR:** FR-AUTH-008, FR-AUTH-010, FR-AUTH-013, FR-INV-013, FR-RPT-003, FR-ADM-001
- **Config:** `manager_clinical_read` (default: false).

### BR-SEC-005 — Break-glass access
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Platform Support access to tenant data.
- **Rule:** Access requires a ticket and a justification, and approval by the Organization Owner (or two platform approvers in a security emergency with immediate notification). It is read-only, time-boxed (PROPOSED maximum 4 h), scoped, and fully audited, including a visible access trail for the tenant.
- **Validation:** An active, unexpired grant matches the request scope.
- **On failure:** Deny.
- **Related FR:** FR-ADM-004

### BR-SEC-006 — Immediate revocation
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Membership end, role removal, password reset, account suspension.
- **Rule:** Revocation takes effect on the next request after the effective time. Sessions and tokens of the affected context are invalidated. Previously authored records remain attributed.
- **Validation:** Each request checks that the membership and assignment are active (or uses a token lifetime short enough to meet NFR-SEC-12).
- **On failure:** Reject as unauthenticated or unauthorized.
- **Related FR:** FR-AUTH-005, FR-AUTH-007, FR-AUTH-011, FR-STF-008

### BR-SEC-007 — Owner-visible data
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Owner portal, sharing, notifications.
- **Rule:** Owners (and caregivers with the "view records" scope) see only **owner-visible** items: finalized encounter summaries (not raw drafts), vaccination records, released lab results (if the organization enables owner release), issued prescriptions, surgery owner summaries, grooming and boarding records, invoices and receipts. Staff-only notes are never exposed.
- **Validation:** Each record or field has a visibility class (`STAFF_ONLY`, `OWNER_VISIBLE`).
- **On failure:** Hide.
- **Related FR:** FR-AUTH-010, FR-PET-011, FR-PET-013, FR-MED-009, FR-RX-006, FR-SUR-018, FR-CX-002
- **Config:** `release_lab_to_owner` (default: after vet release, true; NEED VALIDATION with clinics).

### BR-SEC-008 — Caregiver limits
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Delegations.
- **Rule:** A caregiver acts only within the granted scopes (book, pick up, view records, approve add-on charges, sign consent). A caregiver can never transfer ownership, grant sharing, or create further delegations.
- **Validation:** The delegation is active and the scope matches the action.
- **On failure:** Deny.
- **Related FR:** FR-PET-007

### BR-SEC-009 — Conflict of interest
- **Type:** Authorization Rule · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Staff acting on their own pets or customer records.
- **Rule:** A staff member cannot approve discounts, refunds, write-offs or deposit waivers on invoices where they are the customer. Clinical care of their own pet is allowed but flagged in the audit log.
- **Validation:** Approver ≠ customer User.
- **On failure:** Require another approver.
- **Related FR:** FR-PAY-004

### BR-SEC-010 — Strong authentication for privileged roles
- **Type:** Authorization Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** PLATFORM_ADMIN, PLATFORM_SUPPORT, ORG_OWNER, and roles flagged by the organization.
- **Rule:** These roles require a second factor at sign-in and re-authentication for sensitive actions (role grants, exports, break-glass approval).
- **Validation:** The session has the required authentication level.
- **On failure:** Step-up challenge.
- **Related FR:** FR-AUTH-003, FR-AUTH-006

### BR-SEC-011 — Segregation of duties
- **Type:** Authorization Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Refunds above the threshold, stock adjustments above the threshold, role grants.
- **Rule:** The requester and the approver must be different people.
- **Validation:** approver ≠ requester.
- **On failure:** Refuse approval.
- **Related FR:** FR-AUTH-009, FR-INV-008, FR-PAY-010
- **Config:** Thresholds per organization.

### BR-SEC-012 — Opaque identifiers and no security by obscurity
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** All externally visible identifiers (URLs, QR codes, sample labels, notification links).
- **Rule:** External identifiers are non-sequential and non-guessable, and contain no personal data. Holding an identifier never grants access; authorization (BR-SEC-001) is always evaluated.
- **Validation:** Security tests (NFR-SEC-03) attempt ID enumeration.
- **On failure:** Not applicable (a design constraint).
- **Related FR:** FR-AUTH-010, FR-PET-014, FR-LAB-003, FR-ADM-006

## B. Data integrity and privacy rules (DAT)

### BR-DAT-001 — Immutability of confirmed clinical records
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Finalized encounters, issued prescriptions, released lab results, signed consents, finalized operation and anaesthesia records, verified vaccination records.
- **Rule:** Confirmed content is never overwritten or physically deleted. Changes create a new version (addendum or correction) with author, time and reason, and the earlier versions stay retrievable.
- **Validation:** Update operations on confirmed records are rejected. Only versioning operations exist.
- **On failure:** Refuse and offer an addendum.
- **Related FR:** FR-MED-011, FR-LAB-008, FR-SUR-009, FR-SUR-010, FR-VAC-002

### BR-DAT-002 — Audit trail
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:**
  - All writes to clinical, financial, inventory, permission and policy data.
  - Reads of clinical data from outside the authoring organization (sharing, break-glass, manager clinical read).
  - Exports.
  - Authentication events.
- **Rule:** An audit entry (who, context, what, target, when, outcome, reason) is written in the same unit of work as the change.
- **Validation:** A change without an audit entry is not committed.
- **On failure:** The operation fails.
- **Related FR:** FR-ADM-003, FR-AUTH-003, FR-PET-011, FR-PET-012, FR-RPT-007, FR-MED-012, FR-ADM-005, FR-CX-001

### BR-DAT-003 — Price snapshot
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Quotation lines, invoice lines, booking estimates.
- **Rule:** The unit price, pricing basis, price version, discount and tax category are copied onto the document line when it is created. Later price changes never alter that line.
- **Validation:** Document lines store values, not references only.
- **On failure:** Not applicable (design constraint).
- **Related FR:** FR-SVC-004, FR-PAY-001, FR-PAY-003

### BR-DAT-004 — Provenance and verification status
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Health data (measurements, allergies, history, vaccinations, documents).
- **Rule:** Each entry records its source (`CLINICIAN`, `STAFF`, `OWNER`, `EXTERNAL_FACILITY`) and verification status (`VERIFIED`, `UNVERIFIED`, `REJECTED`). Owner-provided or external data is never displayed as clinician-verified.
- **Validation:** Source and status are mandatory.
- **On failure:** Reject the save.
- **Related FR:** FR-PET-001, FR-PET-004, FR-PET-005, FR-PET-010, FR-PET-013, FR-VAC-006, FR-VAC-010, FR-MED-001, FR-MED-009

### BR-DAT-005 — Deactivate, do not delete, referenced master data
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Services, items, suppliers, reference data, staff, resources.
- **Rule:** Master data referenced by transactions can only be deactivated.
- **Validation:** Check references before deletion.
- **On failure:** Offer deactivation.
- **Related FR:** FR-SVC-001, FR-INV-003, FR-ADM-002

### BR-DAT-006 — No lost updates
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Concurrently editable records (drafts, appointments, plans, configuration).
- **Rule:** Updates carry the version that was read. A stale version is rejected with a conflict, and the user can merge.
- **Validation:** Version match.
- **On failure:** Conflict response; no silent overwrite.
- **Related FR:** FR-MED-003

### BR-DAT-007 — Idempotent commands
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Payment callbacks, stock issues, notifications, scheduled jobs, client retries of create operations.
- **Rule:** Each such command carries an idempotency key (gateway transaction ID, source line ID, event ID, or a client-generated request ID). Re-processing the same key has no further effect and returns the original result.
- **Validation:** Uniqueness on the key.
- **On failure:** Return the original result.
- **Related FR:** FR-PAY-007, FR-NOT-001, FR-NOT-005, FR-VAC-005

### BR-DAT-008 — Time handling
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** All timestamps and dates.
- **Rule:** Instants are stored in UTC and displayed in the branch's time zone (default Asia/Ho_Chi_Minh). Business dates (boarding nights, due dates) are calendar dates in the branch time zone.
- **Validation:** Time-zone-aware types.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-003, FR-HTL-002

### BR-DAT-009 — Retention and anonymisation
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Account deletion, tenant offboarding, data subject requests.
- **Rule:** Clinical and financial records are kept for the retention periods defined by law and policy (**periods unknown**, OQ-10). When personal data must be erased but the records must be kept, the personal identifiers are anonymised or pseudonymised and the record content is kept.
- **Validation:** A retention schedule exists per record class.
- **On failure:** Block physical deletion.
- **Related FR:** FR-ADM-007, FR-ADM-008

### BR-DAT-010 — Lawful processing and consent
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Personal data of owners, caregivers and staff.
- **Rule:**
  - Processing is based on a recorded lawful basis or consent per Law 91/2025/QH15 and its implementing decree ([02 L3](../02-business-context-and-research.md#4-legal-and-regulatory-findings)).
  - Marketing communications need a separate opt-in.
  - The privacy notice and consent versions are recorded.
- **Validation:** Consent records exist where consent is the basis.
- **On failure:** Do not process for that purpose.
- **Related FR:** FR-AUTH-001, FR-NOT-001, FR-NOT-004, FR-ADM-008

### BR-DAT-011 — Financial records are append-only
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Issued invoices, payments, refunds, adjustments, cash shifts.
- **Rule:** These records are corrected only by compensating documents (credit/debit notes, refunds, reversals).
- **Validation:** No update or delete operations on issued documents.
- **On failure:** Refuse.
- **Related FR:** FR-PAY-011, FR-RPT-001

### BR-DAT-012 — One identity per person
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Users.
- **Rule:**
  - A verified phone number belongs to at most one active User.
  - Organization customer records link to Users only after the person verifies.
  - Duplicate Users are resolved by a verified merge process, never automatically.
- **Validation:** Uniqueness on the verified phone and verified email.
- **On failure:** Offer recovery or claim.
- **Related FR:** FR-AUTH-001, FR-AUTH-002, FR-AUTH-004, FR-PET-002, FR-STF-001

## C. Organization policy rules (ORG)

### BR-ORG-001 — Verification before public exposure
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Public listing, online booking, online payment.
- **Rule:** Only `ACTIVE` (verified) organizations with active branches are listed and accept online bookings.
- **Validation:** Organization status and branch status.
- **On failure:** Hidden from search; booking refused.
- **Related FR:** FR-ORG-001, FR-ORG-002, FR-ORG-010, FR-APT-001

### BR-ORG-002 — Clinical services require verified capability
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Enabling services of domain types EXAM, VACCINATION, PROCEDURE, LAB_TEST, SURGERY.
- **Rule:** These services can be enabled at a branch only if (a) the organization's clinical service group has been verified (FR-ORG-002) and (b) at least one active employee assigned to the branch holds a valid qualification mapped to that service type.
- **Validation:** Checked when the service is enabled and daily (a qualification can expire).
- **On failure:** Refuse to enable. If the qualification lapses: stop online booking of the service and alert the Organization Owner.
- **Related FR:** FR-ORG-001, FR-ORG-002, FR-SVC-001, FR-SVC-002, FR-STF-002

### BR-ORG-003 — Per-branch policies with booking-time snapshot
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Booking, cancellation, deposit, boarding policies, price lists.
- **Rule:** No price or policy is global across organizations. Each branch has its own versions (inherited from organization defaults if not overridden). A booking, reservation or quotation records the policy versions in force at creation and is governed by them.
- **Validation:** Documents reference policy versions.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-003, FR-ORG-005, FR-ORG-006, FR-ORG-007, FR-SVC-003, FR-APT-003

### BR-ORG-004 — Branch closure wind-down
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** The `CLOSING` → `CLOSED` transition.
- **Rule:** A branch can only become `CLOSED` when no future appointments, active stays, open surgery cases, unresolved deposits, unused package entitlements or customer credits remain unresolved. Resolution means transfer, clinic-initiated cancellation with full refund, or a recorded agreement.
- **Validation:** The wind-down list is empty or resolved.
- **On failure:** Refuse the closure.
- **Related FR:** FR-ORG-009

### BR-ORG-005 — Suspended tenant behaviour
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** A suspended organization.
- **Rule:**
  - Staff have read-only access, with no new bookings or charges.
  - Owners keep read access to owner-visible records and receipts.
  - Scheduled reminders from that organization stop, except service-critical messages (e.g. cancellations).
- **Validation:** Organization status is checked on writes.
- **On failure:** Refuse writes.
- **Related FR:** FR-ORG-009, FR-ADM-001
