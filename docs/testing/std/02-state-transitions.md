# STD 02 – State Transition Tests (R1)

State machines are defined in [SRS 11](../../requirements/11-state-machines.md); the SDS maps each to one aggregate ([SDS 05 §4](../../design/05-business-logic.md)). Each row tests the **allowed transition, its guard and side effects**. Forbidden transitions are tested by the generated matrix in §2.

## 1. Allowed transitions and guards

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-ST-001 | SM-01, FR-APT-003, BR-FIN-007 | P1 | L4 | Service `AUTO` with deposit policy | Create as `owner1` | POST /appointments | `PENDING_PAYMENT`; holds `HELD` with `hold_until` = now + `hold_duration`; deposit requirement created; policy snapshot stored |
| TC-ST-002 | SM-01, FR-APT-004 | P1 | L5 | TC-ST-001 state | Verified success callback before `hold_until` | Webhook | Appointment `CONFIRMED`; reservations `CONFIRMED`; deposit `SATISFIED`; notification queued |
| TC-ST-003 | SM-01 | P1 | L5 | Service `MANUAL` with deposit | Deposit captured | Webhook | `REQUESTED` (not CONFIRMED); holds kept until manual-confirm deadline |
| TC-ST-004 | SM-01, FR-APT-005 | P1 | L4 | `REQUESTED` | Confirm as `rec1` | POST /confirm | `CONFIRMED`; reservations `CONFIRMED`; owner notified |
| TC-ST-005 | SM-01, FR-APT-005 | P1 | L4 | `REQUESTED` with deposit | Reject without reason; with reason | POST /appointments/{id}/reject | No reason `400`; with reason `REJECTED`, holds released, full deposit refund auto-approved |
| TC-ST-006 | SM-01, J06 | P1 | L2 | `REQUESTED` past manual-confirm deadline | Run J06 | Run job | `REJECTED` + refund; second run no change |
| TC-ST-007 | SM-01, FR-APT-006 | P1 | L4 | `CONFIRMED` 09:00 | Reschedule to 11:00 (capacity free) | POST /reschedule with `If-Match` | Still `CONFIRMED`; old reservations `RELEASED`, new `CONFIRMED` in one transaction; history entry; `reschedule_count`+1 |
| TC-ST-008 | SM-01, FR-APT-006 | P1 | L4 | `CONFIRMED` | Reschedule to a full slot | POST | `409 CAPACITY_UNAVAILABLE`; original reservations untouched |
| TC-ST-009 | SM-01, FR-APT-009 | P1 | L4 | `CONFIRMED` today | Check-in | POST /check-in | `CHECKED_IN`; ServiceOrder `OPEN`; items `CONVERTED` (SM-02) → ServiceOrderItems `PLANNED`; reservations carried over |
| TC-ST-010 | SM-01 | P1 | L4 | `CONFIRMED` for tomorrow, early check-in not allowed; second fixture: confirmed today at 09:00 checked in 23:59 and 00:00 next day (branch TZ) | Check-in | POST /check-in | Tomorrow → `409 INVALID_STATE_TRANSITION` (guard same business date); 23:59 OK; 00:00 next day → `409` (date in branch time zone, BR-DAT-008) |
| TC-ST-011 | SM-01, BR-SCH-004, J01 | P1 | L2 | `PENDING_PAYMENT`, `hold_until` passed | Run J01 | Run job | `EXPIRED`, holds `EXPIRED`; capacity freed; double run no change |
| TC-ST-012 | SM-01, FR-APT-007 | P1 | L4 | `PENDING_PAYMENT` | Owner cancels | POST /cancel | `CANCELLED`; holds released; pending intent cancelled at provider stub |
| TC-ST-013 | SM-02, FR-APT-012 | P2 | L4 | Appointment with 2 items | Remove one item before check-in | POST item remove | Item `CANCELLED`; its reservations released; estimate recomputed |
| TC-ST-020 | SM-03, FR-APT-008 | P1 | L4 | – | Walk-in | POST /service-orders | `OPEN`; queue entry |
| TC-ST-021 | SM-03 | P1 | L4 | `OPEN` with item `WAITING` | Start item | POST /service-order-items/{id}/start | Item `IN_PROGRESS`; order `IN_PROGRESS` |
| TC-ST-022 | SM-03, FR-APT-016 | P1 | L4 | One item `COMPLETED`, one `IN_PROGRESS` | Complete order; then finish item, complete order | Calls | First `409 INVALID_STATE_TRANSITION`; then `COMPLETED` |
| TC-ST-023 | SM-03 | P2 | L4 | `OPEN`, no item started | Cancel | POST cancel | `CANCELLED`; reservations released |
| TC-ST-024 | SM-03, BR-FIN-001 | P1 | L4 | Order `COMPLETED`, invoice unpaid | Read | GET | `COMPLETED` regardless of payment state |
| TC-ST-030 | SM-04, FR-APT-013 | P1 | L4 | Item `PLANNED` | arrival → start → pause (no reason) → pause (reason) → resume → complete | Calls | `WAITING`, `IN_PROGRESS`, `400`, `PAUSED`, `IN_PROGRESS`, `COMPLETED`; actual start/end recorded; charge line confirmed |
| TC-ST-031 | SM-04 | P1 | L4 | Item `IN_PROGRESS`, stock consumed | Abort with reason and outcome | POST abort | `ABORTED`; partial charge per policy; consumed stock **not** returned (BR-INV-007) |
| TC-ST-032 | SM-04, BR-MED-003 | P1 | L4 | Exam item, encounter `DRAFT`, policy "must finalize" | Complete item | POST complete | `422 RULE_VIOLATION` until encounter finalized (or policy allows draft) |
| TC-ST-033 | SM-04 | P2 | L4 | Item `IN_PROGRESS` | Remove | POST remove | `409 INVALID_STATE_TRANSITION` (only PLANNED/WAITING) |
| TC-ST-040 | SM-05, FR-VAC-003 | P1 | L4 | Approved protocol | Create plan; approve | Calls | `DRAFT` → `ACTIVE`; doses generated with due dates; reminders scheduled |
| TC-ST-041 | SM-05 | P1 | L2 | Dose `DUE` | Administration recorded | Record | Dose `SATISFIED`; next dose due computed from interval |
| TC-ST-042 | SM-05 | P2 | L4 | Dose `OVERDUE` | Skip with reason (vet) | POST skip | `SKIPPED`; as `tech1` → `403` |
| TC-ST-043 | SM-05 | P2 | L4 | Plan `ACTIVE` | Change protocol | POST new plan | Old `SUPERSEDED`; pending reminders re-planned (none duplicated) |
| TC-ST-044 | SM-05, BR-MED-007 | P1 | L2 | Plan `ACTIVE` | Pet changes platform owner, then a separate fixture dies | Event E-14 | Transfer preserves the plan and ends old recipient access. Death closes the plan and cancels reminders |
| TC-ST-050 | SM-06, FR-MED-002 | P1 | L4 | Item started | Open encounter; autosave twice | PUT draft with `If-Match` | `DRAFT`; versions increment; stale `If-Match` → `412 VERSION_STALE` |
| TC-ST-051 | SM-06, FR-MED-010 | P1 | L4 | Draft missing mandatory fields | Finalize | POST finalize | `400 VALIDATION_FAILED` listing fields; complete → `FINALIZED`, v1 locked, owner summary visible |
| TC-ST-052 | SM-06 | P2 | L4 | `DRAFT` with linked administration | Void | POST void | `409 INVALID_STATE_TRANSITION`; without links → `VOIDED`, audited |
| TC-ST-060 | SM-07, FR-RX-003 | P1 | L4 | Rx `DRAFT` with 0 lines | Issue | POST issue | `422 RULE_VIOLATION`; with ≥ 1 line → `ISSUED`, owner-visible |
| TC-ST-061 | SM-07, FR-RX-004 | P1 | L4 | `ISSUED` qty 10 | Dispense 6, then 4 | POST dispenses | `PARTIALLY_DISPENSED`, then `DISPENSED` |
| TC-ST-062 | SM-07 | P1 | L4 | `PARTIALLY_DISPENSED` | Cancel with reason; dispense | Calls | `CANCELLED`; dispense `409 INVALID_STATE_TRANSITION` |
| TC-ST-063 | SM-07, J07 | P2 | L2 | `ISSUED` past validity | Run J07 | Run job | `EXPIRED` |
| TC-ST-070 | SM-14, BR-SCH-004 | P1 | L2 | `HELD` | Confirm after expiry | Domain call | Refused; reservation `EXPIRED` after J01 |
| TC-ST-071 | SM-14 | P2 | L2 | `CONFIRMED` | Usage start, end | Item start/complete | `IN_USE` → `COMPLETED`; unused time released on early completion |
| TC-ST-080 | SM-17, FR-PAY-001 | P2 | L4 | Quotation `DRAFT` no lines | Send | POST send | `422 RULE_VIOLATION`; with line → `SENT`, owner notified |
| TC-ST-081 | SM-17, J07 | P2 | L2 | `SENT` past validity | Run J07 | Run | `EXPIRED` |
| TC-ST-090 | SM-18, FR-PAY-003 | P1 | L4 | Completed order with lines | Draft invoice; issue | Calls | `DRAFT` → `ISSUED`; lines locked; deposit allocated; unapproved add-ons excluded |
| TC-ST-091 | SM-18 | P1 | L4 | `ISSUED` due 500,000 | Pay 200,000, then 300,000 | POST /payments | `PARTIALLY_PAID` → `PAID`; receipts issued (FR-PAY-014) |
| TC-ST-092 | SM-18, FR-PAY-011 | P1 | L4 | `ISSUED` with an allocation | Void | POST void | `409 INVALID_STATE_TRANSITION` (has allocations); without allocations, `cash1` + `bm1` → `VOIDED` |
| TC-ST-093 | SM-18 | P2 | L4 | `PAID` | Debit note +100,000 | POST adjustment | `PARTIALLY_PAID`; full credit note → `CREDITED` with refund or credit |
| TC-ST-100 | SM-19, FR-PAY-006 | P1 | L4 | Issued invoice | Create intent with client-supplied amount | POST /payment-intents | Amount ignored, computed on server; `PENDING` |
| TC-ST-101 | SM-19 | P1 | L5 | `PENDING` | Failure callback | Webhook | `FAILED`; dependent holds remain until their own expiry |
| TC-ST-102 | SM-19, FR-PAY-010 | P1 | L4 | `CAPTURED` 300,000 | Refund 100,000; then 200,000 | Refund flow | `PARTIALLY_REFUNDED` → `REFUNDED` |
| TC-ST-110 | SM-20, FR-PAY-010 | P1 | L4 | Refund needs BM approval | Approve (`bm1`), execute, gateway success | Calls | `PENDING_APPROVAL` → `APPROVED` → `PROCESSING` → `COMPLETED` |
| TC-ST-111 | SM-20 | P1 | L4 | `PROCESSING` | Gateway failure; retry | Calls | `FAILED`, alert; retry → `PROCESSING` → `COMPLETED`; captured−refunded never negative |
| TC-ST-112 | SM-20 | P2 | L4 | `PENDING_APPROVAL` | Reject with reason | POST reject | `REJECTED`; requester notified |

## 2. Forbidden-transition matrix (generated)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-ST-200 | SM-01..07, SM-14, SM-17..20 | P1 | L1 | For each machine, the transition table from SRS 11 is loaded as test data | Every (state, event) pair **not** in the table | Apply the event to an aggregate in that state | `INVALID_STATE_TRANSITION`; state and version unchanged; no event published |
| TC-ST-201 | Same | P1 | L4 | One representative terminal state per machine (e.g. appointment `CANCELLED`, invoice `VOIDED`, Rx `DISPENSED`) | Each command endpoint of that aggregate | Call | `409 INVALID_STATE_TRANSITION` with `currentState` in the problem body |
| TC-ST-202 | SRS 11 conventions | P2 | L1 | Enum values in code and DB `CHECK` | Compare | Test | Code enum = DB check list = SRS state names = OpenAPI enum (no extra values, e.g. no `RESOLVED` diagnosis) |

## 3. R2/R3 machines

SM-08..13, SM-15, SM-16 and SM-21 are tested through their FR ACs only until their release design (STP G-01).
