# 11 – State Machines

| Field | Value |
|---|---|
| Document ID | PHSMS-11 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [05 FRs](05-functional-requirements/README.md), [06 Business Rules](06-business-rules/README.md), [09 Workflows](09-business-workflows/README.md) |

## Conventions

| Term | Meaning |
|---|---|
| **State** | A stable condition of an object (UPPER_SNAKE). |
| **Event** | Something that happens (a user command, a system timer, an external callback). |
| **Guard** | A condition that must hold for the transition. |
| **Action / side effect** | What the system does on the transition. |
| **Terminal state** | No outgoing transitions (marked ⏹). |

- Any transition not listed is **invalid** and is rejected by the system.
- Financial, clinical and operational lifecycles are separate (BR-FIN-001). For example, an Invoice has no `CANCELLED_APPOINTMENT` state, and an Appointment has no `PAID` state.
- Rejected design choice: a single "status" field mixing payment and progress (e.g. `PAID_WAITING`). Payment status is derived from Invoice and Payment.

---

## SM-01 Appointment

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT: create (deposit required)
  [*] --> REQUESTED: create (manual confirm)
  [*] --> CONFIRMED: create (auto confirm, no deposit)
  PENDING_PAYMENT --> CONFIRMED: deposit captured [auto]
  PENDING_PAYMENT --> REQUESTED: deposit captured [manual]
  PENDING_PAYMENT --> EXPIRED: hold expired
  PENDING_PAYMENT --> CANCELLED: owner cancels
  REQUESTED --> CONFIRMED: staff confirms
  REQUESTED --> REJECTED: staff rejects / deadline passed
  REQUESTED --> CANCELLED: cancel
  CONFIRMED --> CONFIRMED: reschedule
  CONFIRMED --> CANCELLED: cancel
  CONFIRMED --> CHECKED_IN: check-in
  CONFIRMED --> NO_SHOW: mark no-show
  CHECKED_IN --> [*]
  CANCELLED --> [*]
  REJECTED --> [*]
  EXPIRED --> [*]
  NO_SHOW --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | create | PENDING_PAYMENT / REQUESTED / CONFIRMED | Owner, Caregiver (book scope), Receptionist | All holds succeed; pet active; policy allows | Holds created; policy snapshot; notification | BR-SCH-001, BR-SCH-004, BR-SCH-005, BR-ORG-003 |
| PENDING_PAYMENT | deposit captured | CONFIRMED (auto) / REQUESTED (manual) | Payment Gateway, Cashier | Hold still valid | Holds → CONFIRMED (auto) | BR-FIN-003 |
| PENDING_PAYMENT | hold expired | EXPIRED ⏹ | System Scheduler | now > hold_until | Release holds; a late payment is handled by BR-FIN-008 | BR-SCH-004, BR-FIN-008 |
| REQUESTED | confirm | CONFIRMED | Receptionist | Holds valid | Reservations confirmed; notification | BR-SCH-005 |
| REQUESTED | reject / deadline | REJECTED ⏹ | Receptionist, Scheduler | Reason given | Release; full deposit refund | BR-FIN-007 |
| PENDING_PAYMENT, REQUESTED, CONFIRMED | cancel | CANCELLED ⏹ | Owner, Receptionist, Branch Manager | Not checked in | Release; deposit per policy and initiator | BR-SCH-006, BR-FIN-007 |
| CONFIRMED | reschedule | CONFIRMED | Owner, Receptionist | New holds OK; reschedule limit | Swap reservations; history entry | BR-SCH-010 |
| CONFIRMED | check-in | CHECKED_IN ⏹ | Receptionist | Same date (configurable early) | ServiceOrder created; items converted | BR-SCH-007 |
| CONFIRMED | mark no-show | NO_SHOW ⏹ | Receptionist | now > start + grace | Release; deposit per policy; no-show counter | BR-SCH-007 |

Expired appointments remain terminal. A verified late capture follows Q36 in the design: create a linked booking if capacity is available, otherwise offer alternatives for 24 hours or refund. A capture reported after the payment itself expired is reconciled separately.

## SM-02 AppointmentItem

States: `ACTIVE` → `CONVERTED` ⏹ (at check-in, it becomes a ServiceOrderItem) | `CANCELLED` ⏹ (removed before or at check-in, or the appointment was cancelled). No execution states: execution belongs to SM-04.

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| ACTIVE | check-in (item kept) | CONVERTED ⏹ | Receptionist | Appointment check-in | Create ServiceOrderItem; carry over reservations | BR-SCH-001 |
| ACTIVE | remove item / appointment cancelled | CANCELLED ⏹ | Owner, Receptionist | Appointment not terminal | Release the item's reservations; recompute the estimate | BR-SCH-006 |

## SM-03 ServiceOrder

```mermaid
stateDiagram-v2
  [*] --> OPEN: check-in / walk-in
  OPEN --> IN_PROGRESS: first item started
  IN_PROGRESS --> COMPLETED: all items terminal
  OPEN --> CANCELLED: all items cancelled before start
  COMPLETED --> [*]
  CANCELLED --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | open | OPEN | Receptionist | Customer and pet exist | Queue entries | BR-SCH-011 |
| OPEN | item started | IN_PROGRESS | Staff | – | – | BR-SCH-008 |
| IN_PROGRESS | complete | COMPLETED ⏹ | Receptionist, Cashier | Every item in a terminal state | Ready for invoicing; handover prompt | BR-FIN-001 |
| OPEN | cancel | CANCELLED ⏹ | Receptionist | No item started | Release reservations | BR-SCH-006 |

Payment state is **not** part of the ServiceOrder. A COMPLETED order may have an unpaid invoice.

## SM-04 ServiceOrderItem

```mermaid
stateDiagram-v2
  [*] --> PLANNED
  PLANNED --> WAITING: pet arrived / prerequisites queued
  WAITING --> IN_PROGRESS: start [prereqs ok, approval ok, staff available]
  IN_PROGRESS --> PAUSED: pause
  PAUSED --> IN_PROGRESS: resume
  IN_PROGRESS --> COMPLETED: complete [domain record complete]
  IN_PROGRESS --> ABORTED: abort (reason, outcome)
  PAUSED --> ABORTED: abort
  PLANNED --> CANCELLED: remove
  WAITING --> CANCELLED: remove
  WAITING --> NOT_PERFORMED: clinical decision (e.g. postpone vaccine)
  COMPLETED --> [*]
  ABORTED --> [*]
  CANCELLED --> [*]
  NOT_PERFORMED --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| PLANNED | arrival | WAITING | Receptionist | ServiceOrder OPEN | Queue | – |
| WAITING | start | IN_PROGRESS | Assigned staff | Prerequisites met; owner approval if unplanned and chargeable; assignee available | Actual start time; domain record created | BR-SCH-008, BR-SCH-013, BR-MED-008 |
| IN_PROGRESS | pause / resume | PAUSED / IN_PROGRESS | Assigned staff | Reason for pause | – | – |
| IN_PROGRESS | complete | COMPLETED ⏹ | Assigned staff | Domain record complete (e.g. encounter finalized or explicitly left as draft per policy) | Charge line confirmed; release unused reservation time | BR-MED-003 |
| IN_PROGRESS, PAUSED | abort | ABORTED ⏹ | Assigned staff, Branch Manager | Reason; outcome or percentage | Partial charge per policy; consumed stock stays | BR-GRM-006, BR-INV-007 |
| PLANNED, WAITING | remove | CANCELLED ⏹ | Receptionist, Owner (at check-in) | Not started | Remove the charge; release | BR-SCH-006 |
| WAITING | clinical decision | NOT_PERFORMED ⏹ | Veterinarian | Decision recorded (e.g. POSTPONE) | No charge for the service; follow-up | BR-VAC-002 |

## SM-05 VaccinationPlan and PlannedDose

Ownership transfer preserves the active plan, ends deliveries to former recipients and applies the new owner’s visibility and preferences.

**Plan:** `DRAFT` → `ACTIVE` → `SUPERSEDED` ⏹ (new plan version) | `COMPLETED` ⏹ (all doses satisfied; ongoing boosters create a new plan cycle) | `CLOSED` ⏹ (pet deceased).

**PlannedDose:** `UPCOMING` → `DUE` → `OVERDUE`; any of these → `SATISFIED` ⏹ | `SKIPPED` ⏹ (vet decision with reason). `POSTPONED` is not a state: postponement is an event that changes the due date.

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| Plan DRAFT | approve | ACTIVE | Veterinarian | Protocol APPROVED | Doses generated; reminders scheduled | BR-VAC-003 |
| Plan ACTIVE | change protocol | SUPERSEDED ⏹ | Veterinarian | New plan created | Pending reminders re-planned | BR-VAC-003 |
| Plan ACTIVE | pet deceased | CLOSED ⏹ | System | Pet status | Cancel reminders | BR-MED-007 |
| Dose UPCOMING/DUE/OVERDUE | time passes | DUE / OVERDUE | System Scheduler | Offsets and grace | Reminders | BR-VAC-007 |
| Dose * | matching record | SATISFIED ⏹ | System (on administration or verification) | Record verified or policy-accepted | Next dose dates computed | BR-VAC-004, BR-VAC-007 |
| Dose * | postpone | same state, new due date | Veterinarian | Reason | Reschedule reminders | BR-VAC-007 |
| Dose * | skip | SKIPPED ⏹ | Veterinarian | Reason | – | BR-VAC-003 |

## SM-06 Medical Encounter (Medical Record)

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> FINALIZED: sign
  FINALIZED --> AMENDED: addendum (new version)
  AMENDED --> AMENDED: further addendum
  DRAFT --> VOIDED: void (opened in error, no clinical content)
  VOIDED --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| DRAFT | edit | DRAFT | Attending vet; technician (objective section) | Version matches | Autosave | BR-DAT-006 |
| DRAFT | finalize | FINALIZED | Attending vet | Mandatory fields; valid qualification | Version 1 locked; owner summary published | BR-MED-001, BR-MED-002 |
| FINALIZED / AMENDED | addendum | AMENDED | Veterinarian | Reason given | New version; notify recipients | BR-MED-002, BR-DAT-001 |
| DRAFT | void | VOIDED ⏹ | Attending vet, Branch Manager | No orders or administrations linked | Audit | BR-DAT-002 |

FINALIZED and AMENDED are not terminal for versioning, but their content is immutable per version.

## SM-07 Prescription

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| DRAFT | issue | ISSUED | Veterinarian | ≥ 1 line; qualification | Lock; owner-visible | BR-RX-001 |
| DRAFT | discard | DISCARDED ⏹ | Veterinarian | – | – | – |
| ISSUED | dispense partial | PARTIALLY_DISPENSED | Vet, Technician | Stock available; within validity | Stock issue; charges | BR-RX-002, BR-RX-003, BR-RX-005 |
| ISSUED / PARTIALLY_DISPENSED | dispense remaining | DISPENSED ⏹ | Vet, Technician | Cumulative = prescribed | Same | BR-RX-002 |
| ISSUED / PARTIALLY_DISPENSED | cancel | CANCELLED ⏹ | Veterinarian | Reason | Remaining lines not dispensable | BR-RX-001 |
| ISSUED / PARTIALLY_DISPENSED | replace | REPLACED ⏹ | Veterinarian | New prescription issued | Link to the replacement | BR-RX-001 |
| ISSUED / PARTIALLY_DISPENSED | validity ends | EXPIRED ⏹ | System | now > issue + validity | – | BR-RX-005 |

## SM-08 LabOrder

States: `ORDERED` → `IN_PROGRESS` → `COMPLETED` ⏹ (all items RELEASED or CANCELLED) | `CANCELLED` ⏹.

Item states: `ORDERED` → `SAMPLE_COLLECTED` → `IN_ANALYSIS` → `RESULTED` → `RELEASED` ⏹. Side branches: `AWAITING_RECOLLECTION` (back to SAMPLE_COLLECTED), `CANCELLED` ⏹.

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| Item ORDERED | sample collected | SAMPLE_COLLECTED | Technician | Sample allocated | – | BR-LAB-007 |
| Item SAMPLE_COLLECTED | sample accepted | IN_ANALYSIS | Lab Technician | – | – | – |
| Item SAMPLE_COLLECTED / IN_ANALYSIS | sample rejected / lost | AWAITING_RECOLLECTION | Lab Technician | Reason | Notify the vet | BR-LAB-002 |
| Item IN_ANALYSIS | all values entered | RESULTED | Lab Technician | Complete parameter set | Flags; critical alerts | BR-LAB-004, BR-LAB-006 |
| Item RESULTED | verify & release | RELEASED ⏹ | Verifier | Verifier privilege | Published to the encounter, owner and surgery case | BR-LAB-001 |
| Item not RELEASED | cancel | CANCELLED ⏹ | Veterinarian | Reason | Reverse unbilled charges | BR-INV-007 |
| Order | all items terminal | COMPLETED ⏹ | System | – | – | – |

## SM-09 Laboratory Sample

```mermaid
stateDiagram-v2
  [*] --> COLLECTED
  COLLECTED --> IN_TRANSIT: send to external lab / other room
  COLLECTED --> ACCEPTED: receive at bench
  IN_TRANSIT --> ACCEPTED: received
  COLLECTED --> REJECTED: quality fail
  IN_TRANSIT --> REJECTED: quality fail
  IN_TRANSIT --> LOST: not received in time
  ACCEPTED --> CONSUMED: all allocated tests done
  ACCEPTED --> STORED: kept for re-test
  STORED --> DISPOSED: retention end
  CONSUMED --> DISPOSED
  REJECTED --> DISPOSED
  DISPOSED --> [*]
  LOST --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| COLLECTED / IN_TRANSIT | reject | REJECTED | Lab Technician | Reason mandatory | Items → AWAITING_RECOLLECTION | BR-LAB-002 |
| IN_TRANSIT | report lost | LOST ⏹ | Lab Technician, Vet | Reason | Same as rejection | BR-LAB-002 |
| ACCEPTED | tests done | CONSUMED / STORED | Lab Technician | – | – | – |
| CONSUMED / STORED / REJECTED | dispose | DISPOSED ⏹ | Lab Technician | – | – | – |

## SM-10 Laboratory Result

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | enter | ENTERED | Lab Technician, Vet Tech, Vet | Sample ACCEPTED | Flags with range snapshot | BR-LAB-004 |
| ENTERED | rerun | ENTERED (new attempt) | Lab Technician | Not released | Attempt history | BR-LAB-003 |
| ENTERED | verify | VERIFIED | Verifier | Privilege; self-verification policy | – | BR-LAB-001 |
| VERIFIED | release | RELEASED | Verifier | – | Publish; notify | BR-LAB-001 |
| RELEASED / CORRECTED | correct | CORRECTED (version n+1) | Verifier | Reason | Previous version superseded; notify; reset surgery readiness | BR-LAB-003 |
| ENTERED / VERIFIED | cancel | CANCELLED ⏹ | Veterinarian | Item cancelled | – | – |

## SM-11 GroomingRecord

Execution progress is tracked by SM-04 on the grooming item. The GroomingRecord has its own documentation states.

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | item started | OPEN | Groomer | – | – | – |
| OPEN | assessment saved | ASSESSED | Groomer | Mandatory fields; photos if marks found | Price re-evaluation | BR-GRM-001, BR-PET-007 |
| ASSESSED | item completed / aborted | CLOSED | Groomer | Checklist complete or skipped items have reasons | Owner notified | BR-GRM-006 |
| CLOSED | handover | HANDED_OVER ⏹ | Receptionist, Groomer | Authorised pick-up person | Handover record | BR-GRM-007 |

## SM-12 BoardingReservation

```mermaid
stateDiagram-v2
  [*] --> PENDING_DEPOSIT
  [*] --> CONFIRMED: no deposit required
  PENDING_DEPOSIT --> CONFIRMED: deposit captured
  PENDING_DEPOSIT --> EXPIRED: hold expired
  CONFIRMED --> CONFIRMED: modify dates (capacity ok)
  CONFIRMED --> CANCELLED: cancel
  PENDING_DEPOSIT --> CANCELLED: cancel
  CONFIRMED --> CHECKED_IN: check-in
  CONFIRMED --> NO_SHOW: not arrived by cut-off + grace
  CHECKED_IN --> [*]
  CANCELLED --> [*]
  EXPIRED --> [*]
  NO_SHOW --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | reserve | PENDING_DEPOSIT / CONFIRMED | Owner, Receptionist | Capacity on every night | Per-night holds; quotation | BR-HTL-001, BR-FIN-010 |
| PENDING_DEPOSIT | deposit captured | CONFIRMED | Gateway, Cashier | Hold valid | Holds confirmed | BR-FIN-003 |
| PENDING_DEPOSIT | expiry | EXPIRED ⏹ | Scheduler | – | Release | BR-SCH-004 |
| CONFIRMED | modify dates | CONFIRMED | Owner, Receptionist | Capacity | New quotation version | BR-HTL-007 |
| CONFIRMED | check-in | CHECKED_IN ⏹ | Boarding Staff | Eligibility met or overridden; kennel READY | BoardingStay created | BR-HTL-002, BR-HTL-003 |
| CONFIRMED / PENDING_DEPOSIT | cancel | CANCELLED ⏹ | Owner, Receptionist | – | Release; deposit per policy | BR-FIN-007 |
| CONFIRMED | no arrival | NO_SHOW ⏹ | Receptionist | After cut-off + grace | Release the remaining nights per policy | BR-SCH-007 |

## SM-13 BoardingStay

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | check-in | IN_STAY | Boarding Staff | – | Kennel OCCUPIED; care plan generated | BR-HTL-003, BR-HTL-004 |
| IN_STAY | extend | IN_STAY | Owner, Receptionist | Capacity for the extra nights | Reservation extended | BR-HTL-007 |
| IN_STAY | move kennel | IN_STAY | Boarding Staff | Target READY; capacity | Old kennel NEEDS_CLEANING | BR-HTL-003 |
| IN_STAY | check-out time + grace passed | OVERDUE | Scheduler | – | Escalation; charges continue | BR-HTL-009 |
| IN_STAY / OVERDUE | check-out | CHECKED_OUT ⏹ | Receptionist, Boarding Staff | Belongings reconciled; authorised pick-up | Invoice; kennel NEEDS_CLEANING | BR-HTL-004, BR-GRM-007 |
| IN_STAY / OVERDUE | transfer to medical care elsewhere / pet deceased | ENDED_EARLY ⏹ | Branch Manager, Vet | Reason | Invoice; kennel cleaning (deep if contagious) | BR-HTL-011 |
| OVERDUE | manager disposition | ABANDONED ⏹ | Branch Manager | Legal steps documented | – | BR-HTL-009 |

## SM-14 ResourceReservation

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | hold | HELD | System | Capacity | hold_until set | BR-SCH-001, BR-SCH-004 |
| – | reserve | CONFIRMED | System | Capacity | – | BR-SCH-001 |
| HELD | confirm | CONFIRMED | System | Not expired | – | BR-SCH-004 |
| HELD | expire | EXPIRED ⏹ | Scheduler | now > hold_until | Capacity freed | BR-SCH-004 |
| HELD / CONFIRMED | release | RELEASED ⏹ | System | Source cancelled or moved | Capacity freed | – |
| CONFIRMED | resource out of service | CONFIRMED + flag `NEEDS_REALLOCATION` | System | – | Alert | BR-SCH-014 |
| CONFIRMED | usage starts | IN_USE | System | – | – | – |
| IN_USE | usage ends | COMPLETED ⏹ | System | – | – | – |

## SM-15 Kennel Operational Status

```mermaid
stateDiagram-v2
  [*] --> READY
  READY --> OCCUPIED: assign stay
  OCCUPIED --> NEEDS_CLEANING: check-out / move out
  NEEDS_CLEANING --> CLEANING: start cleaning
  CLEANING --> READY: done [deep disinfection if flagged]
  READY --> OUT_OF_SERVICE: maintenance
  NEEDS_CLEANING --> OUT_OF_SERVICE: maintenance
  OUT_OF_SERVICE --> NEEDS_CLEANING: repaired
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| READY | assign | OCCUPIED | Boarding Staff | Stay check-in or move | – | BR-HTL-003 |
| OCCUPIED | vacate | NEEDS_CLEANING | System | Stay ended or moved | Housekeeping task; contagion flag carried | BR-HTL-011 |
| CLEANING | complete | READY | Boarding Staff | Deep-disinfection step done if flagged | – | BR-HTL-011 |
| READY / NEEDS_CLEANING | maintenance | OUT_OF_SERVICE | Branch Manager | No current occupant | Capacity reduced; reservations flagged | BR-SCH-014 |
| OUT_OF_SERVICE | repaired | NEEDS_CLEANING | Branch Manager | – | – | – |

## SM-16 SurgeryCase

```mermaid
stateDiagram-v2
  [*] --> REQUESTED
  REQUESTED --> UNDER_ASSESSMENT
  UNDER_ASSESSMENT --> APPROVED: surgeon approves plan
  UNDER_ASSESSMENT --> CLOSED: not recommended / referred
  APPROVED --> CONSENTED: quotation accepted + consent valid
  APPROVED --> CLOSED: owner declines quotation
  CONSENTED --> APPROVED: plan changed (consent invalidated)
  CONSENTED --> SCHEDULED: schedule confirmed
  APPROVED --> SCHEDULED: tentative schedule only (flag)
  SCHEDULED --> READY: readiness checklist passed
  READY --> IN_SURGERY: start
  IN_SURGERY --> POST_OP: end of operation
  POST_OP --> IN_RECOVERY
  IN_RECOVERY --> DISCHARGED: discharge approved
  IN_RECOVERY --> TRANSFERRED: transfer/referral
  SCHEDULED --> ON_HOLD: consent withdrawn / postponed
  CONSENTED --> ON_HOLD: consent withdrawn
  ON_HOLD --> APPROVED: resume
  ON_HOLD --> CANCELLED: cancel
  SCHEDULED --> CANCELLED: cancel
  IN_SURGERY --> DECEASED
  POST_OP --> DECEASED
  IN_RECOVERY --> DECEASED
  DISCHARGED --> [*]
  TRANSFERRED --> [*]
  CANCELLED --> [*]
  CLOSED --> [*]
  DECEASED --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| REQUESTED | start assessment | UNDER_ASSESSMENT | Surgeon | – | Pre-op orders allowed | – |
| UNDER_ASSESSMENT | approve | APPROVED | Surgeon (`SURGERY` qualification) | Plan exists | Quotation can be issued | BR-MED-001 |
| UNDER_ASSESSMENT | not recommended / refer | CLOSED ⏹ | Surgeon | Reason | Referral if REFER | – |
| APPROVED | consent + accepted quotation | CONSENTED | Owner, Receptionist | Same plan version | – | BR-SUR-001, BR-FIN-010 |
| APPROVED | owner declines quotation | CLOSED ⏹ | Owner, Receptionist | – | Release tentative reservations | BR-FIN-010 |
| CONSENTED | material plan change | APPROVED | Surgeon | New plan version | Consent INVALIDATED | BR-SUR-003 |
| CONSENTED | confirm schedule | SCHEDULED | Surgeon, Receptionist | BR-SUR-001 satisfied; resources and team reserved | Reminders; stock soft reservation | BR-SUR-001, BR-SUR-008 |
| SCHEDULED | readiness passed | READY | Surgeon, Technician | Checklist; consent valid; results reviewed; deposit rule | – | BR-SUR-002 |
| READY | start | IN_SURGERY | Surgeon | Re-check BR-SUR-002 at start | Anaesthesia record active | BR-SUR-002 |
| IN_SURGERY | end | POST_OP | Surgeon | – | Operation record to sign | BR-SUR-005 |
| POST_OP | recovery starts | IN_RECOVERY | Technician | Recovery resource | Monitoring schedule | BR-SUR-010 |
| IN_RECOVERY | discharge | DISCHARGED ⏹ | Vet / Surgeon | Criteria signed | Summary; reminders; invoice ready | BR-SUR-005 |
| IN_RECOVERY | transfer | TRANSFERRED ⏹ | Vet / Surgeon | Referral created | Referral letter | BR-SUR-005 |
| CONSENTED / SCHEDULED | consent withdrawn / postponed | ON_HOLD | Owner, Surgeon, Receptionist | Not started | Reservations released or kept; deposit per BR-FIN-007 | BR-SUR-004, BR-FIN-007 |
| ON_HOLD | resume | APPROVED | Surgeon | – | Re-consent needed | BR-SUR-003 |
| ON_HOLD / SCHEDULED | cancel | CANCELLED ⏹ | Surgeon, Branch Manager | Not started | Release; deposit per policy | BR-FIN-007, BR-INV-007 |
| IN_SURGERY / POST_OP / IN_RECOVERY | death | DECEASED ⏹ | Surgeon | Event recorded | Pet DECEASED; reminders suppressed; review task | BR-SUR-009 |

Shortcut "APPROVED → SCHEDULED (tentative)": the schedule exists with status TENTATIVE while the case is APPROVED. **READY is unreachable** from a tentative schedule, because BR-SUR-001 must first move the case to CONSENTED and the schedule to CONFIRMED.

## SM-17 Quotation

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| DRAFT | send | SENT | Receptionist, Vet | ≥ 1 line | Notify the owner | BR-FIN-010 |
| SENT | accept | ACCEPTED ⏹ (immutable) | Owner, Caregiver (financial scope), Receptionist (recorded) | Not expired; latest version | Enables consent or deposit | BR-FIN-010 |
| SENT | decline | DECLINED ⏹ | Owner | – | Notify the case owner | BR-FIN-010 |
| SENT | revise | SUPERSEDED ⏹ (new version SENT) | Staff | – | – | BR-FIN-010 |
| SENT | validity ends | EXPIRED ⏹ | Scheduler | – | – | BR-FIN-010 |

## SM-18 Invoice

```mermaid
stateDiagram-v2
  [*] --> DRAFT
  DRAFT --> ISSUED: issue
  DRAFT --> DISCARDED: discard
  ISSUED --> PARTIALLY_PAID: payment < due
  ISSUED --> PAID: payment = due
  PARTIALLY_PAID --> PAID: remaining paid
  ISSUED --> VOIDED: void (no payments)
  PAID --> CREDITED: full credit note
  PARTIALLY_PAID --> CREDITED: full credit note
  PAID --> PARTIALLY_PAID: refund/adjustment increases due
  PAID --> [*]
  VOIDED --> [*]
  CREDITED --> [*]
  DISCARDED --> [*]
```

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| DRAFT | issue | ISSUED | Cashier | Totals computed; unapproved add-ons excluded; variance disclosure done | Lines locked; deposits allocated | BR-FIN-002, BR-SUR-007 |
| ISSUED / PARTIALLY_PAID | payment allocated | PARTIALLY_PAID / PAID | Cashier, Gateway | Allocation ≤ due | Receipt | BR-FIN-004 |
| ISSUED | void | VOIDED ⏹ | Cashier + Branch Manager | No allocations | Charges back to unbilled state | BR-FIN-002 |
| any issued | adjustment (credit/debit) | recomputed status | Cashier, Branch Manager | Reason | Adjustment document | BR-DAT-011 |
| PAID / PARTIALLY_PAID | full credit | CREDITED ⏹ | Branch Manager | Reason | Refund or customer credit | BR-FIN-005 |

`PAID` is terminal for normal flow, but it can return to `PARTIALLY_PAID` if a debit note is added. Invoice states never affect clinical records (BR-FIN-001).

## SM-19 Payment

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | create intent (online) | PENDING | Owner | Amount computed on the server | Redirect | BR-FIN-003 |
| – | record offline | CAPTURED | Cashier | Open cash shift for cash | Allocation | BR-FIN-014 |
| PENDING | verified success callback | CAPTURED | Gateway | Signature, amount, unique transaction ID | Allocation; BR-FIN-008 if late | BR-FIN-003, BR-FIN-008 |
| PENDING | failure / expiry | FAILED ⏹ / EXPIRED ⏹ | Gateway, Scheduler | – | Release dependent holds as per the appointment | – |
| CAPTURED | refunds total = amount | REFUNDED ⏹ | System | – | – | BR-FIN-005 |
| CAPTURED | partial refund | PARTIALLY_REFUNDED | System | – | – | BR-FIN-005 |

## SM-20 Refund

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | request | PENDING_APPROVAL / APPROVED (auto) | Cashier, System (policy-driven) | Amount ≤ refundable | – | BR-FIN-005, BR-FIN-006 |
| PENDING_APPROVAL | approve | APPROVED | Branch Manager / Org Owner | Approver ≠ requester; within the approver's limit | – | BR-SEC-011 |
| PENDING_APPROVAL | reject | REJECTED ⏹ | Approver | Reason | Notify | – |
| APPROVED | execute | PROCESSING | System, Cashier | – | Gateway call or payout record | – |
| PROCESSING | success | COMPLETED ⏹ | Gateway, Cashier | – | Payment status updated; receipt | BR-FIN-005 |
| PROCESSING | failure | FAILED | Gateway | – | Alert; retry allowed → PROCESSING | – |

## SM-21 ConsentForm

| Current State | Event | Next State | Authorized Actor | Guard Condition | Side Effects | Related BR |
|---|---|---|---|---|---|---|
| – | sign | VALID | Owner / caregiver with consent scope; witness | Bound to the current plan and quotation versions | Case → CONSENTED | BR-SUR-001 |
| VALID | plan materially changed | INVALIDATED ⏹ | System | New plan version | Case → APPROVED | BR-SUR-003 |
| VALID | withdraw | WITHDRAWN ⏹ | Owner | Before the surgery start (after the start: recorded event only) | Case → ON_HOLD | BR-SUR-004 |
| VALID | case completed | FULFILLED ⏹ | System | Case terminal | – | – |
