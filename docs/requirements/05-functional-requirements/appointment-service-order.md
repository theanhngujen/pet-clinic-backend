# FR – Appointment & Service Order (APT)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-APT |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Scheduling Rules](../06-business-rules/scheduling-business-rules.md), [Service Workflow](../09-business-workflows/service-workflow.md), [11 State Machines](../11-state-machines.md), [12 Domain Model](../12-conceptual-domain-model.md) |

## Model summary (DEC-04)

| Object | Responsibility | Kept? |
|---|---|---|
| **Appointment** | The customer-facing booking intent: one pet, one branch, a planned time window, policy snapshot. Lifecycle: requested → confirmed → checked-in / cancelled / no-show. | KEEP |
| **AppointmentItem** | One requested service with its planned slot, staff preference and planned reservations. Needed because a multi-service booking schedules each service separately. | KEEP (no independent state machine beyond `ACTIVE`/`CANCELLED`/`CONVERTED`) |
| **ServiceOrder** ("Visit") | Operational and financial container for the work actually done for one pet at one branch on one visit. Created at check-in or for a walk-in. The invoice is generated from it. | KEEP |
| **ServiceOrderItem** | One service actually performed (or started). Links to its domain record: Encounter, VaccinationRecord, GroomingRecord, LabOrder, SurgeryCase, BoardingStay. Holds the staff assignment and progress state. | KEEP |
| **ServiceTask** | A separate task entity under an item | **REJECTED for MVP** (DEC-16). Staff assignment is an association (StaffAssignment) on the item. Multi-step work is described by the domain record (e.g. grooming checklist). |
| **ResourceReservation** | Generic capacity hold for an interval, referenced by an AppointmentItem, ServiceOrderItem, SurgeryCase or BoardingReservation | KEEP |
| **BoardingReservation** | Date-range booking of kennel-type capacity. Its own lifecycle (see HTL). | KEEP (HTL) |
| **SurgeryCase** | Clinical case. Its scheduling uses a ResourceReservation. It is never bookable directly online. | KEEP (SUR) |

Different services keep different lifecycles: appointment-based (exam, vaccination, grooming), date-range (boarding) and case-based (surgery). They meet in the ServiceOrder for execution and billing.

---

### FR-APT-001 — Search branches and services
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Guest, Pet Owner (primary); Map Service (secondary)
- **Trigger:** User searches.
- **Preconditions:** –
- **Inputs:** Location or area, service group or service, date, species.
- **Behavior:** The system shall return verified, active branches offering matching online-bookable services, ordered by distance or next availability.
- **Outputs → Post:** Result list.
- **Business Rules:** BR-ORG-001
- **Dependencies:** FR-ORG-010
- **AC:**
  - AC1: Given a branch that is `TEMPORARILY_CLOSED` on the searched date, Then it is shown as closed and offers no slots.

### FR-APT-002 — Query availability for a set of services
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Booking flow.
- **Preconditions:** Branch offerings configured.
- **Inputs:** Branch, pet, services, preferred date(s), optional staff preference.
- **Behavior:** The system shall compute candidate start times for the whole service set. It respects opening hours, rosters, staff capability, resource requirements, buffers, service sequencing and parallel rules, and existing holds and reservations.
- **Outputs → Post:** Candidate slots with the item-level plan.
- **Business Rules:** BR-SCH-001, BR-SCH-002, BR-SCH-003, BR-SCH-008, BR-SCH-009
- **Dependencies:** FR-STF-004, FR-STF-006, FR-RES-002, FR-SVC-009
- **AC:**
  - AC1: Given exam (20 min) and grooming (60 min) that may run sequentially only, When availability is queried, Then each candidate includes a feasible exam slot followed by a grooming slot with no overlap for the pet.
  - AC2: Given no staff capable of a service on that date, Then no slot is returned for the set and the reason is shown.

### FR-APT-003 — Create multi-service appointment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Authorized Caregiver, Receptionist (primary)
- **Trigger:** User selects a candidate slot.
- **Preconditions:** Pet accessible to the actor; services eligible for the pet.
- **Inputs:** Selected plan, notes, contact channel.
- **Behavior:** The system shall create one Appointment for the pet with one AppointmentItem per service, place temporary holds on all required resources and staff (FR-APT-004), snapshot the booking, cancellation and deposit policy versions, and compute the price estimate and deposit requirement. If any hold fails, it creates nothing and refreshes availability.
- **Outputs → Post:** Appointment `PENDING_PAYMENT` (deposit required), `REQUESTED` (manual confirmation) or `CONFIRMED` (auto-confirm).
- **Business Rules:** BR-SCH-004, BR-SCH-005, BR-ORG-003, BR-FIN-007
- **Dependencies:** FR-APT-002, FR-APT-004, FR-SVC-008
- **AC:**
  - AC1: Given 3 services where the third slot is taken while booking, When submitting, Then no appointment or hold is created and the user sees refreshed options.
  - AC2: Given a branch with auto-confirm and no deposit, When booked, Then the appointment is `CONFIRMED` and a confirmation is sent.

### FR-APT-004 — Hold slots temporarily
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** System Scheduler (primary)
- **Trigger:** Appointment created pending payment or confirmation.
- **Preconditions:** –
- **Inputs:** Hold duration from policy.
- **Behavior:** The system shall keep reservations in `HELD` state until the expiry time. At expiry, if the appointment is still `PENDING_PAYMENT`, it shall release the holds and set the appointment to `EXPIRED`. Manual-confirmation holds use the confirmation deadline in the policy.
- **Outputs → Post:** Holds released at expiry.
- **Business Rules:** BR-SCH-004, BR-FIN-008
- **Dependencies:** FR-RES-003
- **AC:**
  - AC1: Given a 15-minute hold, When no payment arrives within 15 minutes, Then the appointment is `EXPIRED` and the slot is offered to others.

### FR-APT-005 — Confirm or reject appointment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Receptionist (primary); Pet Owner (secondary)
- **Trigger:** Appointment `REQUESTED`.
- **Preconditions:** Holds still valid.
- **Inputs:** Decision, reason (if rejected), optional alternative time.
- **Behavior:** The system shall confirm the appointment and convert its holds to confirmed reservations, or reject it with a reason, release the holds and refund any deposit in full.
- **Outputs → Post:** `CONFIRMED`/`REJECTED`; owner notified.
- **Business Rules:** BR-SCH-005, BR-FIN-007
- **Dependencies:** FR-NOT-001, FR-PAY-010
- **AC:**
  - AC1: Given a rejected appointment with a paid deposit, Then a full refund is created automatically in `PENDING_APPROVAL` or `APPROVED` per policy.

### FR-APT-006 — Reschedule appointment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Change request.
- **Preconditions:** Appointment `CONFIRMED` or `REQUESTED`; within reschedule limits.
- **Inputs:** New plan.
- **Behavior:** The system shall hold the new reservations first and release the old ones only after the new holds succeed. It keeps the same Appointment, records the change history, and carries the deposit over. Late reschedules are treated according to the cancellation policy.
- **Outputs → Post:** Appointment re-planned.
- **Business Rules:** BR-SCH-010, BR-SCH-006
- **Dependencies:** FR-APT-002
- **AC:**
  - AC1: Given the new slot becomes unavailable during reschedule, Then the original booking remains intact.

### FR-APT-007 — Cancel appointment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist, Branch Manager (primary)
- **Trigger:** Cancellation request, or a clinic-initiated cause (closure, staff absence, pet deceased).
- **Preconditions:** Appointment not `CHECKED_IN` or terminal.
- **Inputs:** Initiator (owner/clinic), reason.
- **Behavior:** The system shall cancel the appointment, release its reservations, and apply the snapshotted cancellation policy to any deposit. Owner-initiated cancellations within the free window and all clinic-initiated cancellations lead to a full refund. Late owner cancellations lead to forfeiture or a fee per policy.
- **Outputs → Post:** `CANCELLED`; financial outcome recorded.
- **Business Rules:** BR-SCH-006, BR-FIN-007
- **Dependencies:** FR-PAY-010
- **AC:**
  - AC1: Given a clinic-initiated cancellation 1 hour before start, Then the deposit is fully refundable regardless of the window.

### FR-APT-008 — Register walk-in visit
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist (primary)
- **Trigger:** A customer arrives without an appointment.
- **Preconditions:** Customer and pet exist (FR-PET-002).
- **Inputs:** Requested services, urgency flag (`ROUTINE`/`URGENT`).
- **Behavior:** The system shall create a ServiceOrder directly (no Appointment), reserve the capacity for immediate or next-available service, and add the pet to the queue. `URGENT` places the pet at the top of the veterinary queue. The time is not reserved ahead; the case is flagged for triage by a vet.
- **Outputs → Post:** ServiceOrder `OPEN`; queue entry.
- **Business Rules:** BR-SCH-011
- **Dependencies:** FR-APT-010
- **AC:**
  - AC1: Given no capacity for a walk-in grooming today, Then the receptionist is offered the next available slot as an appointment instead.

### FR-APT-009 — Check in and open service order
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist (primary); Pet Owner (secondary)
- **Trigger:** Pet arrives.
- **Preconditions:** Appointment `CONFIRMED` on the same date (earlier check-in allowed per policy).
- **Inputs:** Arrival time, confirmation of pet details and weight (if needed), changes to the requested services.
- **Behavior:** The system shall set the appointment to `CHECKED_IN`, create a ServiceOrder with one ServiceOrderItem per active AppointmentItem (items can be removed or added at this point), carry the reservations over, and put the pet in the queue. Late arrivals beyond the grace period require staff confirmation and may be re-planned.
- **Outputs → Post:** ServiceOrder `OPEN`; appointment `CHECKED_IN`.
- **Business Rules:** BR-SCH-007, BR-SCH-012
- **Dependencies:** FR-APT-010
- **AC:**
  - AC1: Given 3 items booked and the owner drops grooming at check-in, Then the ServiceOrder has 2 items, the grooming reservation is released, and the AppointmentItem shows `CANCELLED` with reason "declined at check-in".

### FR-APT-010 — Manage visit queue
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist, Veterinarian, Groomer (primary)
- **Trigger:** Check-in, walk-in, item completion.
- **Preconditions:** ServiceOrder `OPEN`.
- **Inputs:** Queue per service line; priority; staff selection.
- **Behavior:** The system shall show waiting, in-service and done pets per service line. Order is by priority (urgent first), then appointment time, then arrival. Staff can call the next pet, which starts the item (FR-APT-013).
- **Outputs → Post:** Queue state.
- **Business Rules:** BR-SCH-011
- **Dependencies:** FR-APT-009
- **AC:**
  - AC1: Given an urgent walk-in, Then it appears above routine appointments in the vet queue and the reorder is audited.

### FR-APT-011 — Assign staff and resources to items
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Receptionist, Branch Manager (primary)
- **Trigger:** Booking, check-in, reassignment.
- **Preconditions:** Item exists.
- **Inputs:** Employee(s) with assignment role (performer, assistant), resource(s).
- **Behavior:** The system shall assign only capable, rostered and available staff and available resources, and reject overlapping assignments unless the service allows concurrency.
- **Outputs → Post:** StaffAssignment; reservation updated.
- **Business Rules:** BR-SCH-001, BR-SCH-002, BR-SCH-013
- **Dependencies:** FR-STF-006, FR-RES-003
- **AC:**
  - AC1: Given a groomer already performing another grooming in the same interval, When assigned, Then the assignment is rejected unless "concurrent allowed" is set for the service.

### FR-APT-012 — Add, change or remove items during a visit
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Veterinarian, Groomer, Receptionist (primary); Pet Owner (secondary, approval)
- **Trigger:** An unplanned need (e.g. lab test ordered, nail trim added, vaccination postponed).
- **Preconditions:** ServiceOrder `OPEN` or `IN_PROGRESS`.
- **Inputs:** Item, reason, price estimate, owner approval evidence (in-app, or verbal recorded by staff).
- **Behavior:** The system shall add the item with the source "unplanned" and require owner approval when the item adds a charge, unless the service is covered by an accepted quotation or emergency rules. Items not yet started can be removed with a reason. Started items are ended via FR-APT-013.
- **Outputs → Post:** Item list updated; approvals recorded.
- **Business Rules:** BR-MED-008, BR-GRM-002, BR-FIN-011
- **Dependencies:** FR-SVC-008
- **AC:**
  - AC1: Given an added chargeable item without approval, When the item is started, Then the system blocks the start until approval is recorded (or the staff selects a configured emergency override, which is audited).

### FR-APT-013 — Track item progress
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Performing staff (primary); Pet Owner (secondary, sees status)
- **Trigger:** Staff action.
- **Preconditions:** Item `PLANNED`/`WAITING`.
- **Inputs:** Event (start, pause with reason, resume, complete, abort with reason and completion percentage or outcome).
- **Behavior:** The system shall move the item through its state machine ([SM-04](../11-state-machines.md#sm-04-serviceorderitem)). It checks prerequisites at start, requires the linked domain record to be complete at completion, and records actual times.
- **Outputs → Post:** Item state; owner-visible progress.
- **Business Rules:** BR-SCH-008, BR-SCH-012
- **Dependencies:** FR-SVC-009
- **AC:**
  - AC1: Given a vaccination item whose screening outcome is "postpone", When staff try to start vaccination, Then the start is refused.
  - AC2: Given a grooming item aborted at 50% for non-cooperation, Then the charge rule for partial service is applied (BR-GRM-006).

### FR-APT-014 — Mark no-show
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Receptionist (primary); System Scheduler (secondary, suggestion)
- **Trigger:** Grace period passed without check-in.
- **Preconditions:** Appointment `CONFIRMED`.
- **Inputs:** –
- **Behavior:** The system shall propose no-show after the grace period and, when staff confirm it, set `NO_SHOW`, release reservations, apply the no-show policy to the deposit, and update the customer's no-show count.
- **Outputs → Post:** `NO_SHOW`.
- **Business Rules:** BR-SCH-007, BR-FIN-007
- **Dependencies:** FR-PAY-010
- **AC:**
  - AC1: Given a no-show, Then the slot is released immediately for walk-ins.

### FR-APT-015 — Handle overrun and delay
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Receptionist (primary); System Scheduler (secondary)
- **Trigger:** An item runs beyond its planned end, or a pet arrives late.
- **Preconditions:** Downstream reservations exist.
- **Inputs:** Expected new end time.
- **Behavior:** The system shall detect downstream items and appointments affected by the overrun and alert reception with options (reassign, delay with notification, reschedule). It never moves confirmed appointments automatically.
- **Outputs → Post:** Conflict list; notifications on staff action.
- **Business Rules:** BR-SCH-012
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given a 30-minute overrun conflicting with 2 next appointments of the same vet, Then reception sees both with suggested alternatives.

### FR-APT-016 — Complete and close service order
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Receptionist, Cashier (primary)
- **Trigger:** All items in a terminal state.
- **Preconditions:** No item `IN_PROGRESS`/`PAUSED`.
- **Inputs:** –
- **Behavior:** The system shall set the ServiceOrder to `COMPLETED`, which makes it ready for invoicing (FR-PAY-003), and prompt for handover. Financial settlement is tracked separately; a completed order can be unpaid.
- **Outputs → Post:** ServiceOrder `COMPLETED`.
- **Business Rules:** BR-FIN-001
- **Dependencies:** FR-PAY-003
- **AC:**
  - AC1: Given one item `PAUSED`, When completing the order, Then completion is refused with the item listed.

### FR-APT-017 — Group booking for several pets
- **Priority:** COULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** An owner books for 2+ pets.
- **Preconditions:** –
- **Inputs:** Pets and services.
- **Behavior:** The system shall create one Appointment per pet, linked as a group, and book them atomically: all or none.
- **Outputs → Post:** Linked appointments.
- **Business Rules:** BR-SCH-001
- **Dependencies:** FR-APT-003
- **AC:**
  - AC1: Given one pet's slot fails, Then no appointment in the group is created.

### FR-APT-018 — Staff day schedule
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** All branch staff (primary)
- **Trigger:** Staff opens schedule.
- **Preconditions:** –
- **Inputs:** Date, staff.
- **Behavior:** The system shall show each staff member's assigned items, the pets' alerts, and the queue position.
- **Outputs → Post:** Schedule view.
- **Business Rules:** BR-SEC-002
- **Dependencies:** FR-APT-011
- **AC:**
  - AC1: Given a pet with an allergy alert, Then the alert icon appears in the schedule entry.

## Approved backend decisions

### Q22

**Booked and performed work.** Check-in creates at most one ServiceOrder per Appointment. Retain the original AppointmentItems and their outcomes. Walk-ins open a ServiceOrder directly. Added work is UNPLANNED and a postponed service is NOT_PERFORMED.

### Q55

**Interrupted service.** Record ABORTED, cause, actual interval, measurable completion percentage and approved charge. Configure fees by service and reason. Default to the performed portion plus consumed materials where measurable. Preserve stock use when billing waives or reduces fees.
