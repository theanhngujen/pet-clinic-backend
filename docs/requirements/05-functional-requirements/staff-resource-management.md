# FR – Staff (STF) and Resource (RES) Management

| Field | Value |
|---|---|
| Document ID | PHSMS-05-STF-RES |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Scheduling Rules](../06-business-rules/scheduling-business-rules.md), [APT FRs](appointment-service-order.md), [03 Actors](../03-stakeholders-and-actors.md) |

**Module purpose:**
- **STF:** employee memberships, qualifications, branch assignment, rosters, leave, service capabilities and reassignment.
- **RES:** bookable physical resources and their reservations and operational status.

---

## Part A – Staff (STF)

### FR-STF-001 — Invite employee and create membership
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner, Branch Manager (primary); invited User (secondary)
- **Trigger:** New hire.
- **Preconditions:** Organization exists.
- **Inputs:** Invitee phone/email, job title, branches, initial roles.
- **Behavior:** The system shall send an invitation. On acceptance it shall create an Employee membership linked to the invitee's User (created on the spot if needed). A person with an existing User keeps one identity.
- **Outputs → Post:** Membership `ACTIVE`.
- **Business Rules:** BR-SEC-002, BR-DAT-012
- **Dependencies:** FR-AUTH-009
- **AC:**
  - AC1: Given an invitee who already has a User (e.g. as a pet owner), When they accept, Then no second User is created and both contexts are available.

### FR-STF-002 — Manage qualifications and licences
- **Priority:** MUST · **Release:** R1 · **Status:** NEED VALIDATION · **Objective:** BO-08
- **Actors:** Organization Owner, Branch Manager (primary)
- **Trigger:** Onboarding or renewal.
- **Preconditions:** Membership exists.
- **Inputs:** Qualification type (e.g. veterinary practice certificate by practice type, `SURGERY`, `ANESTHESIA`, `LAB_VERIFIER`, `GROOMING`), number, issuer, valid from/to, evidence file, verified-by.
- **Behavior:** The system shall store qualifications with validity dates, warn 30 days (configurable) before expiry, and treat expired qualifications as absent when checking qualification-gated permissions.
- **Outputs → Post:** Qualification recorded.
- **Business Rules:** BR-MED-001, BR-ORG-002
- **Dependencies:** FR-AUTH-008
- **AC:**
  - AC1: Given a surgeon whose `SURGERY` qualification expired yesterday, When they try to approve a surgery, Then it is denied with the reason "qualification expired".

### FR-STF-003 — Assign employee to branches
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Organization Owner (primary)
- **Trigger:** Staffing change.
- **Preconditions:** Membership exists.
- **Inputs:** Branch list, effective dates.
- **Behavior:** The system shall maintain branch assignments. They limit the employee's branch-scoped roles and roster eligibility.
- **Outputs → Post:** Assignment updated.
- **Business Rules:** BR-SEC-002
- **Dependencies:** FR-STF-001
- **AC:**
  - AC1: Given an employee unassigned from Branch 2, Then they cannot be rostered or booked at Branch 2 after the effective date.

### FR-STF-004 — Manage rosters and shifts
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Roster planning.
- **Preconditions:** Branch hours defined.
- **Inputs:** Shifts (date, start, end, branch, service lines), recurring patterns.
- **Behavior:** The system shall store shifts. An employee cannot have overlapping shifts at different branches. Shifts define bookable staff availability.
- **Outputs → Post:** Roster published.
- **Business Rules:** BR-SCH-002, BR-SCH-003
- **Dependencies:** FR-STF-003, FR-ORG-004
- **AC:**
  - AC1: Given a vet rostered 08:00–12:00 at Branch 1, When adding 10:00–14:00 at Branch 2, Then the save is rejected.

### FR-STF-005 — Record leave and unavailability
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary); employee (secondary, request)
- **Trigger:** Planned leave or sudden absence.
- **Preconditions:** Employee rostered.
- **Inputs:** Period, type (planned/sudden), reason category.
- **Behavior:** The system shall remove the availability and mark every assignment in the period "needs reassignment". It shall list the affected appointments for action (FR-STF-007).
- **Outputs → Post:** Availability updated; affected work list.
- **Business Rules:** BR-SCH-013
- **Dependencies:** FR-STF-004
- **AC:**
  - AC1: Given 4 assignments in the period, When leave is recorded, Then all 4 are flagged and visible on the branch dashboard.

### FR-STF-006 — Define service capabilities
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup or training completed.
- **Preconditions:** Service catalogue exists.
- **Inputs:** Employee and the services they may perform (optionally a skill level).
- **Behavior:** The system shall restrict assignment and availability calculation to capable employees. Qualification-gated services also require a valid qualification.
- **Outputs → Post:** Capability list.
- **Business Rules:** BR-MED-001
- **Dependencies:** FR-SVC-002
- **AC:**
  - AC1: Given a groomer not capable of "hand stripping", Then availability for that service never offers that groomer.

### FR-STF-007 — Reassign work from an unavailable employee
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager, Receptionist (primary); Pet Owner (secondary, notified)
- **Trigger:** Work flagged "needs reassignment".
- **Preconditions:** Flagged assignments exist.
- **Inputs:** Replacement employee or reschedule decision per item.
- **Behavior:** The system shall propose capable, available replacements. When a replacement is chosen it reassigns the item. Otherwise it starts a clinic-initiated reschedule or cancellation, and it notifies owners when the assigned professional or the time changes.
- **Outputs → Post:** No item remains assigned to an unavailable employee.
- **Business Rules:** BR-SCH-013, BR-SCH-006
- **Dependencies:** FR-APT-006, FR-APT-007, FR-NOT-001
- **AC:**
  - AC1: Given an owner who booked a specific vet by name, When that vet is replaced, Then the owner is notified and can accept or reschedule.

### FR-STF-008 — Offboard employee
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-08
- **Actors:** Organization Owner (primary)
- **Trigger:** Resignation or termination.
- **Preconditions:** Membership active.
- **Inputs:** Last working date, reason.
- **Behavior:** The system shall end the membership at the effective time (FR-AUTH-011), flag future assignments and rosters for reassignment, and transfer ownership of the employee's open drafts (unfinalized records, open tasks) to a nominated colleague. Authored records stay attributed to the leaver.
- **Outputs → Post:** Membership `ENDED`.
- **Business Rules:** BR-SEC-006, BR-MED-003
- **Dependencies:** FR-AUTH-011, FR-STF-007
- **AC:**
  - AC1: Given a vet with 2 unfinalized encounters, When offboarded, Then the Owner must nominate a vet to finalize or addend them before the membership ends.

## Part B – Resources (RES)

### FR-RES-001 — Manage resources
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup.
- **Preconditions:** Branch exists.
- **Inputs:** Type (`EXAM_ROOM`, `OPERATING_ROOM`, `EQUIPMENT`, `GROOMING_STATION`, `KENNEL`, `RECOVERY_CAGE`, `LAB_ANALYZER`), name, capacity (concurrent units), attributes (size, species, features).
- **Behavior:** The system shall maintain resources per branch with a capacity used in conflict checks.
- **Outputs → Post:** Resource `AVAILABLE`.
- **Business Rules:** BR-SCH-001
- **Dependencies:** FR-ORG-003
- **AC:**
  - AC1: Given a grooming area with capacity 3, Then up to 3 overlapping reservations are allowed and a 4th is rejected.

### FR-RES-002 — Define resource requirements per service
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Service setup.
- **Preconditions:** FR-SVC-002, FR-RES-001.
- **Inputs:** For each branch service: required resource types and quantity, required staff capability and count, setup/cleanup buffer.
- **Behavior:** The system shall use these requirements when calculating availability and creating reservations.
- **Outputs → Post:** Requirement profile.
- **Business Rules:** BR-SCH-001, BR-SCH-002
- **Dependencies:** FR-SVC-002
- **AC:**
  - AC1: Given "Dental scaling" requires 1 operating room, 1 vet and 1 tech, When the only operating room is reserved, Then no slot is offered.

### FR-RES-003 — Reserve resource capacity for an interval
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** System (on behalf of Receptionist, Pet Owner, Veterinarian) (primary)
- **Trigger:** Hold, booking confirmation, surgery scheduling, boarding reservation, walk-in start.
- **Preconditions:** Resource `AVAILABLE` in the interval.
- **Inputs:** Resource or resource type, interval, quantity, source reference, status (`HELD` with expiry, or `CONFIRMED`).
- **Behavior:** The system shall create the reservation atomically only if the capacity in every overlapping interval stays within limits, including under concurrent requests. Otherwise it rejects with the conflicting window.
- **Outputs → Post:** Reservation `HELD`/`CONFIRMED`.
- **Business Rules:** BR-SCH-001, BR-SCH-004, BR-SCH-011
- **Dependencies:** NFR-CON-01
- **AC:**
  - AC1: Given 2 simultaneous requests for the last unit, When both are processed, Then exactly one succeeds.
  - AC2: Given a `HELD` reservation past its expiry, Then it no longer counts against capacity.

### FR-RES-004 — Manage resource operational status
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager, Boarding Staff, Veterinary Technician (primary)
- **Trigger:** Breakdown, maintenance, cleaning.
- **Preconditions:** Resource exists.
- **Inputs:** Status (`AVAILABLE`, `OUT_OF_SERVICE`, `MAINTENANCE`), period, reason.
- **Behavior:** The system shall block new reservations in the period and flag existing reservations that overlap the period for reallocation, with alternatives proposed where possible.
- **Outputs → Post:** Flagged reservations list.
- **Business Rules:** BR-SCH-014
- **Dependencies:** FR-RES-003
- **AC:**
  - AC1: Given an analyser marked out of service for 2 days, Then lab work on it is flagged and new bookings requiring it are not offered.

### FR-RES-005 — View resource calendar and occupancy
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Branch Manager, Receptionist (primary)
- **Trigger:** Planning.
- **Preconditions:** –
- **Inputs:** Date range, resource types.
- **Behavior:** The system shall show reservations, holds and out-of-service periods per resource on a calendar.
- **Outputs → Post:** Calendar view.
- **Business Rules:** –
- **Dependencies:** FR-RES-003
- **AC:**
  - AC1: Given a held but unconfirmed reservation, Then it is visually distinct from confirmed ones.

## Approved backend decisions

### Q17

**Rehire.** Keep one Employee per organization and User. Record each spell in EmploymentPeriod. End the previous grants and branch assignments on departure. Rehire opens a new period and requires fresh grants while preserving authorship.
