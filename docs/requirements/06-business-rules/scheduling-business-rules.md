# Scheduling Business Rules (SCH)

| Field | Value |
|---|---|
| Document ID | PHSMS-06-SCH |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [APT FRs](../05-functional-requirements/appointment-service-order.md), [STF/RES FRs](../05-functional-requirements/staff-resource-management.md), [Service Workflow](../09-business-workflows/service-workflow.md) |

### BR-SCH-001 — Capacity is never exceeded
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Every ResourceReservation (`HELD` or `CONFIRMED`), including boarding nights and the operating room.
- **Rule:** For every resource and every instant, the total quantity of overlapping active reservations is ≤ the resource capacity, where out-of-service periods have capacity 0.
- **Validation:** Atomic check-and-insert under concurrency (NFR-CON-01).
- **On failure:** Reject the reservation with the conflicting window.
- **Related FR:** FR-RES-001, FR-RES-002, FR-RES-003, FR-APT-002, FR-APT-011, FR-APT-017, FR-SUR-007

### BR-SCH-002 — Staff double-assignment
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** StaffAssignments.
- **Rule:** An employee cannot be assigned overlapping items or rostered on overlapping shifts at different branches. Confirmed veterinarian shifts also cannot overlap across organizations employing the same User. The exception for simultaneous service assignments is services flagged `concurrent_allowed` (e.g. boarding care rounds), up to a configured concurrency.
- **Validation:** Overlap check on assignment.
- **On failure:** Reject.
- **Related FR:** FR-STF-004, FR-RES-002, FR-APT-002, FR-APT-011, FR-SUR-007
- **Config:** `concurrent_allowed`, `max_concurrency` per service.

### BR-SCH-003 — Bookable window
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Availability and booking.
- **Rule:** Slots must lie within the branch's opening hours for the service line, within rostered shifts of capable staff, not in closures, at least `min_lead_time` from now, and at most `max_advance` ahead.
- **Validation:** Availability calculation.
- **On failure:** The slot is not offered or is rejected.
- **Related FR:** FR-ORG-004, FR-ORG-005, FR-STF-004, FR-APT-002, FR-MED-007
- **Config:** `min_lead_time` (PROPOSED 2 h online, 0 for staff), `max_advance` (PROPOSED 60 days).

### BR-SCH-004 — Temporary hold expiry
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** `HELD` reservations.
- **Rule:** A hold expires at `hold_until`. Expired holds do not count against capacity, even before the clean-up job runs.
- **Validation:** Capacity checks ignore expired holds.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-005, FR-APT-003, FR-APT-004, FR-RES-003, FR-HTL-003
- **Config:** `hold_duration` (15 min online, four business hours manual; see Q34).

### BR-SCH-005 — Confirmation mode
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** New appointments.
- **Rule:** Per service: `AUTO` (confirmed when created, or when the deposit is paid) or `MANUAL` (staff confirm). Services of domain type `SURGERY` are never bookable directly by owners; owners book a consultation instead.
- **Validation:** At creation.
- **On failure:** Refuse online booking for non-bookable services.
- **Related FR:** FR-ORG-005, FR-SVC-002, FR-APT-003, FR-APT-005

### BR-SCH-006 — Cancellation consequences
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Cancellation of appointments and reservations.
- **Rule:**
  - Owner cancellation before `free_cancel_window`: no fee.
  - Owner cancellation inside the window: default fee of 50% of the deposit, overridable by the booked policy.
  - **Clinic-initiated cancellation: always without fee and with a full deposit refund**, or carry-over at the owner's choice.
- **Validation:** Uses the policy snapshot and the initiator.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-006, FR-APT-006, FR-APT-007, FR-STF-007
- **Config:** `free_cancel_window` (24 h default), fee rule.

### BR-SCH-007 — No-show
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Confirmed appointments without check-in.
- **Rule:** After `no_show_grace`, staff may mark a no-show, which applies the no-show consequence (deposit forfeiture or fee). The system does not mark a no-show automatically without staff confirmation.
- **Validation:** Time is past start + grace.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-006, FR-APT-009, FR-APT-014, FR-RPT-002
- **Config:** `no_show_grace` (15 min default).

### BR-SCH-008 — Prerequisites and sequencing
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Item start and multi-service planning.
- **Rule:** An item with a prerequisite cannot start until the prerequisite item has reached the required outcome (e.g. vaccination needs screening = `ELIGIBLE`). Items flagged "sequential" are planned without overlap for the pet. Items flagged "parallel allowed" may overlap.
- **Validation:** At planning (FR-APT-002) and at start (FR-APT-013).
- **On failure:** Block the start or reorder the plan.
- **Related FR:** FR-SVC-009, FR-APT-002, FR-APT-013

### BR-SCH-009 — A pet cannot be in two places
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Appointments and stays of the same pet.
- **Rule:** Across the entire platform a pet cannot have overlapping confirmed appointments at different branches, nor at the same branch outside one ServiceOrder. Boarding stays allow add-on items at the same branch only.
- **Validation:** Overlap check by pet.
- **On failure:** Reject with the conflict.
- **Related FR:** FR-APT-002

### BR-SCH-010 — Reschedule limits
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Owner reschedules.
- **Rule:** At most `max_reschedules` owner-initiated reschedules per appointment. A reschedule inside the free window is treated as a late cancellation for fee purposes when the policy says so.
- **Validation:** Counter and policy.
- **On failure:** Refuse online and direct to staff.
- **Related FR:** FR-ORG-005, FR-APT-006
- **Config:** `max_reschedules` (2 by default, owner-initiated only).

### BR-SCH-011 — Walk-ins respect capacity
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Walk-in service orders.
- **Rule:** Walk-ins consume the same capacity as bookings. Urgent walk-ins may be prioritised in the queue, which delays others, but they never create resource double-booking. A manager override exists for documented emergencies, and the override is audited.
- **Validation:** Reservation at the start of the item.
- **On failure:** Offer the next slot or a manager override.
- **Related FR:** FR-APT-008, FR-APT-010, FR-RES-003

### BR-SCH-012 — Overruns are surfaced, not auto-resolved
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Items running past their planned end; late arrivals.
- **Rule:** The system flags affected downstream reservations and proposes actions. It never moves or cancels confirmed appointments automatically.
- **Validation:** Not applicable.
- **On failure:** Not applicable.
- **Related FR:** FR-APT-009, FR-APT-013, FR-APT-015

### BR-SCH-013 — No assignment to unavailable staff
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Leave, termination, roster changes.
- **Rule:** Assignments overlapping a staff member's unavailability are flagged "needs reassignment" and must be reassigned or rescheduled before the item can start.
- **Validation:** Item start checks the assignee's availability.
- **On failure:** Block the start.
- **Related FR:** FR-ORG-004, FR-STF-005, FR-STF-007, FR-APT-011

### BR-SCH-014 — Out-of-service resources
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Resource status changes.
- **Rule:** Resources that are `OUT_OF_SERVICE` or `MAINTENANCE` have zero capacity in that period. Existing reservations are flagged for reallocation.
- **Validation:** Capacity calculation.
- **On failure:** Not applicable.
- **Related FR:** FR-RES-004

## Approved backend decisions

### Q34

**Holds.** Default online deposit holds to 15 minutes and manual confirmation to four business hours, configurable at organization or branch. Availability results are valid for ten minutes and must be rechecked at booking. Enforce a platform limit of three active holds per user. Ignore expired holds immediately and sweep every minute.

### Q51

**Cancellation policy defaults.** At least 24 hours before start, owner cancellation refunds the whole deposit. Inside 24 hours the fee is 50% of the deposit. Allow two free timely owner reschedules. Late changes follow the late-cancellation fee. After a 15-minute grace period, staff-confirmed no-show forfeits the deposit. Clinic cancellation refunds or carries over at the owner's choice. Clinic rescheduling is free and does not use the customer quota. Honor the booked policy snapshot.

### Q52

**Repeated no-shows.** Count confirmed no-shows per Customer and organization over a rolling 90 days. Record the first, warn at two, require a deposit from three and manual confirmation from five. Organization thresholds are configurable. Record the reason for any exemption.
