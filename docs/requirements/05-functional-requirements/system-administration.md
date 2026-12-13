# FR – System Administration (ADM)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-ADM |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [17 Security & Privacy](../17-security-and-privacy.md), [Global Rules](../06-business-rules/global-business-rules.md), [07 NFR](../07-non-functional-requirements.md) |

**Note:**
- Backup and recovery are specified as NFRs (NFR-BKP-01, NFR-DR-01), not as functions.
- "Data Access Control" is specified in AUTH (FR-AUTH-010).
- "Data Sharing Consent" is specified in PET (FR-PET-011).
- This avoids duplicate definitions (RRI-04).

---

### FR-ADM-001 — Manage tenant lifecycle
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Platform Administrator (primary)
- **Trigger:** Verification outcome, policy violation, or non-payment of the subscription.
- **Preconditions:** Organization exists.
- **Inputs:** Action (activate, suspend, reinstate, start offboarding), reason.
- **Behavior:** The system shall change the organization status with effects per BR-ORG-005, notify the Organization Owner, and audit the action. The platform administrator does not gain data access through this function.
- **Outputs → Post:** Organization status changed.
- **Business Rules:** BR-ORG-005, BR-SEC-004
- **Dependencies:** FR-ORG-009
- **AC:**
  - AC1: Given a suspension, Then online booking for the organization's branches stops immediately.

### FR-ADM-002 — Manage platform reference data
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Platform Administrator (primary)
- **Trigger:** Setup or updates.
- **Preconditions:** –
- **Inputs:** Species, breeds, coat types, service categories (the six groups and shared ones), units of measure, administrative address units, document categories, permission catalogue.
- **Behavior:** The system shall maintain shared reference data with versioning. Deactivated values remain resolvable in historical records.
- **Outputs → Post:** Reference data version.
- **Business Rules:** BR-DAT-005
- **Dependencies:** –
- **AC:**
  - AC1: Given a breed deactivated, Then existing pets keep showing it and new pets cannot select it.

### FR-ADM-003 — Record and query the audit log
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** System (primary); Organization Owner, Branch Manager, Platform Administrator (secondary, query within scope)
- **Trigger:** Auditable events (BR-DAT-002).
- **Preconditions:** –
- **Inputs:** Actor, context, action, target, time, outcome, reason, before/after summary for changes.
- **Behavior:** The system shall write audit entries in an append-only, tamper-evident way (NFR-AUD-01). Each actor can query only within their scope. Owners can see who accessed their pets' records through sharing or break-glass.
- **Outputs → Post:** Audit entries.
- **Business Rules:** BR-DAT-002
- **Dependencies:** NFR-AUD-01
- **AC:**
  - AC1: Given a read of a shared record by Org B, Then the pet owner can see "Org B viewed vaccination history on <date>".

### FR-ADM-004 — Break-glass support access
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Platform Support Agent (primary); Organization Owner (secondary, approver)
- **Trigger:** A support ticket requires viewing tenant data.
- **Preconditions:** Ticket exists.
- **Inputs:** Ticket reference, justification, requested scope (module, records), duration.
- **Behavior:** The system shall grant time-boxed, read-only access only after the Organization Owner approves. In an emergency (security incident) it allows a two-person platform approval with immediate notification to the Organization Owner. Every access is audited and the grant expires automatically.
- **Outputs → Post:** Grant `ACTIVE` → `EXPIRED`/`REVOKED`.
- **Business Rules:** BR-SEC-005
- **Dependencies:** FR-ADM-003
- **AC:**
  - AC1: Given an expired grant, When the agent retries access, Then it is denied.
  - AC2: Given a grant, When the agent attempts a write, Then it is denied.

### FR-ADM-005 — Platform and tenant configuration
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Platform Administrator (primary); Organization Owner (secondary, tenant settings)
- **Trigger:** Configuration change.
- **Preconditions:** –
- **Inputs:** Feature flags per tenant (e.g. modules enabled per plan), provider credentials (stored as secrets), global limits.
- **Behavior:** The system shall manage configuration with versioning and audit. Organizations configure their own gateway, email sender and messaging credentials, which are never displayed after entry.
- **Outputs → Post:** Configuration version.
- **Business Rules:** BR-DAT-002
- **Dependencies:** NFR-SEC-10
- **AC:**
  - AC1: Given saved gateway secrets, When viewed, Then only a masked value is shown.

### FR-ADM-006 — Detect anomalous activity
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** System (primary); Platform Administrator, Organization Owner (secondary)
- **Trigger:** Rule thresholds.
- **Preconditions:** –
- **Inputs:** Rules: repeated authorization denials, mass export, unusual record access volume, logins from new locations for privileged roles.
- **Behavior:** The system shall raise security alerts to the platform security contact and, for tenant-scoped events, to the Organization Owner.
- **Outputs → Post:** Security alert.
- **Business Rules:** BR-SEC-012
- **Dependencies:** FR-ADM-003
- **AC:**
  - AC1: Given 50 denied cross-tenant requests from one user within 10 minutes (PROPOSED threshold), Then an alert is raised.

### FR-ADM-007 — Tenant data export and offboarding
- **Priority:** SHOULD · **Release:** R2 · **Status:** NEED VALIDATION · **Objective:** BO-08
- **Actors:** Organization Owner (primary); Platform Administrator (secondary)
- **Trigger:** The organization leaves the platform or requests portability.
- **Preconditions:** Wind-down completed (FR-ORG-009).
- **Inputs:** Scope.
- **Behavior:** The system shall produce a complete, documented export (CSV/JSON plus files) of the organization's data. After the contractual and legal retention periods it deletes or anonymises the data. Owners keep access to owner-visible copies as defined in the retention policy.
- **Outputs → Post:** Export package; retention schedule.
- **Business Rules:** BR-DAT-009
- **Dependencies:** FR-ORG-009
- **AC:**
  - AC1: Given an export, Then it includes clinical records with their version history and the audit trail.

### FR-ADM-008 — Handle data subject requests
- **Priority:** MUST · **Release:** R1 · **Status:** NEED VALIDATION · **Objective:** BO-08
- **Actors:** Pet Owner (primary); Platform Administrator, Organization Owner (secondary)
- **Trigger:** A request to access, correct, delete or restrict personal data, or to withdraw consent.
- **Preconditions:** Identity verified.
- **Inputs:** Request type, scope.
- **Behavior:** The system shall log the request, route it to the responsible controllers (the platform for account data, each organization for its customer files), track the statutory deadline (NEED VALIDATION), and execute deletion as anonymisation where records must be retained (clinical, financial).
- **Outputs → Post:** Request record with outcome.
- **Business Rules:** BR-DAT-009, BR-DAT-010
- **Dependencies:** FR-ADM-003
- **AC:**
  - AC1: Given an account deletion request from an owner with past invoices, Then the account is closed and personal identifiers are anonymised where allowed, while the invoices remain with a pseudonymised customer reference.

## Approved backend decisions

### Q50

**Temporary support access.** Platform Admin manages platform metadata and tenant status. Support needs a ticket, reason, scoped read-only grant, organization owner approval, per-access audit and a maximum of four hours. Allow early revocation and tenant-visible history. Emergency access requires two platform approvers and immediate notice to the organization owner.
