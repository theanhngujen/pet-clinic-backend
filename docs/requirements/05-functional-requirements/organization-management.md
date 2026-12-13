# FR – Organization & Branch Management (ORG)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-ORG |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Global Rules](../06-business-rules/global-business-rules.md), [Scheduling Rules](../06-business-rules/scheduling-business-rules.md), [ADM FRs](system-administration.md) |

**Module purpose:** tenant (Organization) and Branch lifecycle and branch-level policies. Policies are configurable data with org defaults and branch overrides (BR-ORG-003).

---

### FR-ORG-001 — Register organization
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner (primary)
- **Trigger:** Applicant submits registration.
- **Preconditions:** Applicant has a verified User.
- **Inputs:** Legal name, business registration number, tax code, legal representative, contact, first branch, declared service groups, supporting documents (business licence; veterinary practice evidence for clinical services).
- **Behavior:** The system shall create the Organization in `PENDING_VERIFICATION`, make the applicant its Organization Owner, and allow internal setup while blocking public listing and online booking.
- **Outputs → Post:** Organization `PENDING_VERIFICATION`.
- **Business Rules:** BR-ORG-001, BR-ORG-002
- **Dependencies:** FR-AUTH-001
- **AC:**
  - AC1: Given a pending organization, When an owner searches publicly, Then its branches are not listed.

### FR-ORG-002 — Verify organization
- **Priority:** MUST · **Release:** R1 · **Status:** NEED VALIDATION · **Objective:** BO-08
- **Actors:** Platform Administrator (primary); Organization Owner (secondary)
- **Trigger:** Registration submitted or documents updated.
- **Preconditions:** Organization `PENDING_VERIFICATION`.
- **Inputs:** Review decision, notes, verified service groups.
- **Behavior:** The system shall record the verification decision (approve, request more information, reject) per declared service group. Clinical service groups can be enabled only when supporting evidence is accepted.
- **Outputs → Post:** Organization `ACTIVE` or `REJECTED`; owner notified.
- **Business Rules:** BR-ORG-001, BR-ORG-002
- **Dependencies:** FR-ORG-001
- **AC:**
  - AC1: Given approval of grooming only, When the owner tries to enable vaccination services, Then it is blocked until clinical evidence is approved.
- **Note:** The evidence types required by Vietnamese law are NEED VALIDATION ([02 L1](../02-business-context-and-research.md#4-legal-and-regulatory-findings)).

### FR-ORG-003 — Manage branches
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner (primary)
- **Trigger:** Setup or expansion.
- **Preconditions:** Organization exists.
- **Inputs:** Name, address (structured), geolocation, contact, time zone (default Asia/Ho_Chi_Minh), offered service groups.
- **Behavior:** The system shall create and update branches. Each branch has its own staff scope, resources, warehouse, price lists and policies.
- **Outputs → Post:** Branch `ACTIVE` (internal) / listed when the organization is verified.
- **Business Rules:** BR-ORG-003, BR-DAT-008
- **Dependencies:** FR-ORG-001, EXT-06
- **AC:**
  - AC1: Given a new branch, Then a default warehouse and policy set copied from the organization defaults are created.

### FR-ORG-004 — Manage operating hours and closures
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Schedule change.
- **Preconditions:** Branch exists.
- **Inputs:** Weekly hours per service line, holiday/closure dates, ad-hoc closures.
- **Behavior:** The system shall store opening hours per weekday and service line and dated closures. When a closure overlaps existing appointments, it shall list those appointments for action before saving.
- **Outputs → Post:** Calendar updated; affected appointments flagged.
- **Business Rules:** BR-SCH-003, BR-SCH-013
- **Dependencies:** FR-ORG-003
- **AC:**
  - AC1: Given 3 confirmed appointments on a newly added closure date, When saving, Then the manager is shown the 3 appointments and must choose to reschedule or cancel (clinic-initiated) each one.

### FR-ORG-005 — Configure booking policy
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary); Organization Owner (secondary)
- **Trigger:** Setup or change.
- **Preconditions:** Branch exists.
- **Inputs:** Minimum lead time, maximum advance window, slot granularity, confirmation mode (auto/manual) per service, hold duration, online-bookable services, maximum reschedules.
- **Behavior:** The system shall store the policy with an effective date and version. Each appointment keeps a reference to the policy version in force when it was created.
- **Outputs → Post:** Policy version created.
- **Business Rules:** BR-ORG-003, BR-SCH-003, BR-SCH-004, BR-SCH-005, BR-SCH-010
- **Dependencies:** FR-ORG-003
- **AC:**
  - AC1: Given a policy change today, When an appointment created yesterday is cancelled, Then yesterday's policy version applies.

### FR-ORG-006 — Configure cancellation and no-show policy
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup or change.
- **Preconditions:** Branch exists.
- **Inputs:** Free-cancellation window, late-cancellation fee or deposit forfeiture rule, no-show grace period, no-show consequence.
- **Behavior:** The system shall store versioned cancellation and no-show rules, applied through the snapshot rule (BR-ORG-003).
- **Outputs → Post:** Policy version created.
- **Business Rules:** BR-SCH-006, BR-SCH-007, BR-FIN-007
- **Dependencies:** FR-ORG-005
- **AC:**
  - AC1: Given a free window of 24 h, When an owner cancels 30 h before the start, Then no fee applies.

### FR-ORG-007 — Configure deposit policy
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup or change.
- **Preconditions:** Branch exists.
- **Inputs:** Services or conditions requiring a deposit (e.g. boarding, surgery, grooming above an amount), amount or percentage, payment deadline, refund rules.
- **Behavior:** The system shall determine the deposit required for a booking or quotation from the active policy.
- **Outputs → Post:** Policy version created.
- **Business Rules:** BR-FIN-007, BR-ORG-003
- **Dependencies:** FR-ORG-005
- **AC:**
  - AC1: Given boarding requires 30% deposit, When a 3-night quote of 900,000 VND is created, Then the required deposit is 270,000 VND.

### FR-ORG-008 — Configure boarding policy
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-07
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup.
- **Preconditions:** Boarding service group enabled.
- **Inputs:** Check-in/check-out cut-off times, charge unit (night/day), early/late fees, required vaccinations and parasite control (clinic-defined), overdue-pickup grace and escalation steps, emergency-care default terms.
- **Behavior:** The system shall store a versioned boarding policy used by HTL functions.
- **Outputs → Post:** Policy version.
- **Business Rules:** BR-HTL-002, BR-HTL-008, BR-HTL-009, BR-HTL-010
- **Dependencies:** FR-ORG-005
- **AC:**
  - AC1: Given a check-out cut-off of 12:00 and a late fee of half a night, When a pet checks out at 15:00, Then the half-night fee is proposed on the invoice.

### FR-ORG-009 — Manage organization and branch operational status
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner (primary); Platform Administrator (secondary, suspension)
- **Trigger:** Temporary closure, wind-down, or suspension.
- **Preconditions:** Branch/Organization `ACTIVE`.
- **Inputs:** Target status (`TEMPORARILY_CLOSED`, `CLOSING`, `CLOSED`, `SUSPENDED`), effective date, reason.
- **Behavior:** The system shall stop new bookings from the effective date. For `CLOSING` it shall produce a wind-down list (future appointments, active boarding stays, open surgery cases, unused package entitlements, unpaid and credit balances). `CLOSED` is allowed only when the list is empty or every remaining item has a recorded resolution.
- **Outputs → Post:** Status changed; owners notified; wind-down tasks.
- **Business Rules:** BR-ORG-004, BR-ORG-005, BR-FIN-013
- **Dependencies:** FR-APT-007, FR-PAY-010
- **AC:**
  - AC1: Given 5 future appointments, When setting `CLOSED`, Then the system refuses and lists the 5 appointments.
  - AC2: Given `SUSPENDED` by the platform, Then staff have read-only access and owners can still see their pets' owner-visible records and receipts.

### FR-ORG-010 — Publish branch public profile
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary); Guest, Pet Owner (secondary)
- **Trigger:** Branch setup.
- **Preconditions:** Organization verified.
- **Inputs:** Description, photos, offered services, price "from" indications (optional), map location.
- **Behavior:** The system shall publish a public profile with verified service groups, opening hours and online-bookable services.
- **Outputs → Post:** Public profile visible.
- **Business Rules:** BR-ORG-001
- **Dependencies:** FR-ORG-002, EXT-06
- **AC:**
  - AC1: Given a service group not verified, Then it is not shown on the public profile.

## Approved backend decisions

### Q60

**Organization wind-down.** SUSPENDED restricts operations and preserves owner-visible access. ACTIVE or SUSPENDED may enter CLOSING, which stops new bookings. Resolve future bookings, deposits, credits, packages and pending services, reconcile debts, allow authorized exports and revoke staff access before CLOSED. Preserve published owner records under the retention policy.
