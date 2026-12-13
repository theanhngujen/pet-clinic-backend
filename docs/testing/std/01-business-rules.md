# STD 01 – Business Rule Tests (R1)

Conventions: [STD §1](../STD.md#1-conventions). Every R1 MUST rule has ≥ 1 test here or in a referenced file (NFR-MNT-03); see [10-traceability](10-traceability.md#2-business-rules). Rules covered mainly by another file are listed in §11.

## 1. Scheduling (BR-SCH)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-001 | BR-SCH-001, FR-RES-003 | P1 | L2 | Resource R (capacity 1) free 09:00–10:00 | Reserve 09:00–09:20 twice for different pets | 1. Reserve. 2. Reserve again overlapping | 1st `CONFIRMED`; 2nd `409 CAPACITY_UNAVAILABLE`; capacity sum ≤ 1 |
| TC-BR-002 | BR-SCH-001 | P1 | L2 | R capacity 2, one reservation 09:00–09:30 | Reserve 09:15–09:45 | Reserve | Succeeds (peak = 2) |
| TC-BR-003 | BR-SCH-001 | P1 | L2 | R capacity 1, reservation 09:00–09:20 | Reserve 09:20–09:40 (touching) | Reserve | Succeeds: intervals are `[)`, touching is not overlap |
| TC-BR-004 | BR-SCH-001, BR-SCH-014 | P1 | L2 | R has `OUT_OF_SERVICE` period 10:00–12:00 | Reserve 11:00–11:20 | Reserve | `409 CAPACITY_UNAVAILABLE` (capacity 0) |
| TC-BR-005 | BR-SCH-002 | P1 | L2 | `vet1` assigned item 09:00–09:20 at A1 | Assign `vet1` to another item 09:10–09:30 (service not `concurrent_allowed`) | Assign | `409 STAFF_UNAVAILABLE` |
| TC-BR-006 | BR-SCH-002 | P2 | L2 | Service `concurrent_allowed`, `max_concurrency`=2; staff has 2 overlapping items | Assign a 3rd overlapping item | Assign 2nd then 3rd | 2nd OK; 3rd `409 STAFF_UNAVAILABLE` |
| TC-BR-007 | BR-SCH-002, FR-STF-004 | P2 | L2 | `vet1` shift 08:00–12:00 at A1 | Create shift 11:00–15:00 at A2 | Create shift | `409 STAFF_UNAVAILABLE` |
| TC-BR-008 | BR-SCH-003 | P1 | L1 | `min_lead_time` V=2 h online; now 08:00 | Availability for 09:59, 10:00, 10:01 | Query as owner | 09:59 excluded; 10:00 and 10:01 included (≥ V) |
| TC-BR-009 | BR-SCH-003 | P1 | L1 | Same, staff channel (V=0) | Slot now+0 | Query as `rec1` | Included |
| TC-BR-010 | BR-SCH-003 | P1 | L1 | `max_advance` V=60 days | Dates D+59, D+60, D+61 | Query | D+59, D+60 included; D+61 → `422 OUTSIDE_BOOKABLE_WINDOW` on create |
| TC-BR-011 | BR-SCH-003, FR-ORG-004 | P1 | L1 | Closure on D+3; opening 08:00–17:00 | Slots on D+3 and 16:50 (20-min exam) | Query | No D+3 slots; 16:50 excluded (ends after close); 16:40 included |
| TC-BR-012 | BR-SCH-004 | P1 | L2 | Hold `HELD` until T; J01 **not** run | At T+1 s another user books the same capacity | Book | Succeeds: expired hold is ignored by the capacity check before clean-up |
| TC-BR-013 | BR-SCH-004 | P1 | L2 | Hold until T | Confirm at T−1 s and at T+1 s (two fixtures) | Capture deposit | T−1 s → `CONFIRMED`; T+1 s → `409 HOLD_EXPIRED` (handled by §5.9 late payment, TC-CON-030) |
| TC-BR-014 | BR-SCH-005 | P1 | L4 | Service `AUTO`, no deposit | Create appointment | POST /appointments | Status `CONFIRMED`; reservations `CONFIRMED` |
| TC-BR-015 | BR-SCH-005 | P1 | L4 | Service `MANUAL`, no deposit | Create | POST /appointments | `REQUESTED`; reservations `HELD` until manual-confirm deadline |
| TC-BR-016 | BR-SCH-005 | P1 | L4 | Service with domain type `SURGERY` | Owner books it | POST /appointments as `owner1` | `422 RULE_VIOLATION` `ruleId=BR-SCH-005`; staff may still book a consultation |
| TC-BR-017 | BR-SCH-006, BR-FIN-007 | P1 | L1 | Deposit 200,000; `free_cancel_window` V=24 h | Owner cancels at start−24 h−1 min, start−24 h, start−23 h 59 min | Cancel | Outside window (≥ V before start) → full refund; inside (< V) → forfeit/fee per policy snapshot |
| TC-BR-018 | BR-SCH-006, BR-FIN-007 | P1 | L2 | Confirmed with deposit, inside window | Clinic cancels (`initiator=CLINIC`) | POST /appointments/{id}/cancel as `rec1` | No fee; refund auto-approved for full deposit (or carry-over if chosen) |
| TC-BR-019 | BR-SCH-007 | P1 | L4 | Confirmed, start 09:00, `no_show_grace` V=15 min | Mark no-show at 09:14, 09:15, 09:16 | POST /no-show | 09:14 and 09:15 → `409 INVALID_STATE_TRANSITION` (guard is now > start + grace); 09:16 → `NO_SHOW`, deposit forfeited per policy, no-show counter +1 |
| TC-BR-020 | BR-SCH-007 | P1 | L2 | Confirmed past start + grace | Run J18 | Run job | Appointment still `CONFIRMED`; listed as no-show candidate only |
| TC-BR-021 | BR-SCH-008 | P1 | L2 | Vaccination item requires screening `ELIGIBLE` | Start vaccination item before screening | POST /service-order-items/{id}/start | `422 PREREQUISITE_NOT_MET` |
| TC-BR-022 | BR-SCH-008 | P2 | L1 | Exam + grooming, grooming `sequential` | Availability | Query | Every candidate has no overlap between the two items for the pet |
| TC-BR-023 | BR-SCH-009 | P1 | L2 | Pet P confirmed at A1 09:00–09:20 | Book P at A2 09:10 | Create | `409 PET_SCHEDULE_CONFLICT` |
| TC-BR-024 | BR-SCH-009 | P2 | L2 | Same | Book P at A1 09:10 as a **separate** appointment | Create | `409 PET_SCHEDULE_CONFLICT` (only allowed inside one ServiceOrder) |
| TC-BR-025 | BR-SCH-010 | P1 | L4 | `max_reschedules` V=2 | Owner reschedules 3 times | POST /reschedule ×3 | 1st, 2nd OK; 3rd `422 RESCHEDULE_LIMIT_REACHED`; staff reschedule not counted |
| TC-BR-026 | BR-SCH-010 | P2 | L1 | Policy "reschedule inside window = late cancel" | Owner reschedules inside window | Reschedule | Fee/forfeit applied per snapshot; history entry |
| TC-BR-027 | BR-SCH-011 | P1 | L4 | R capacity 1 fully reserved 10:00–10:20 | Urgent walk-in needing R at 10:00 | POST /service-orders | `409 CAPACITY_UNAVAILABLE`; queue priority does not bypass capacity |
| TC-BR-028 | BR-SCH-011 | P2 | L4 | Same | Walk-in with `emergencyOverrideReason` as `bm1` | POST /service-orders | Created over capacity; audit entry with reason; as `rec1` → `403 FORBIDDEN` |
| TC-BR-029 | BR-SCH-012, FR-APT-015 | P2 | L2 | Item in progress past planned end; next appointment uses the same vet | Run J19 | Run job | `OverrunDetected`; downstream reservation flagged; no appointment moved or cancelled |
| TC-BR-030 | BR-SCH-013, FR-STF-005 | P1 | L2 | `vet1` assigned item 14:00 | Record leave 13:00–17:00 | POST unavailability | Assignment flagged `needs_reassignment` (listed by `GET /staff-assignments?needsReassignment=true`); start → `409 STAFF_UNAVAILABLE` until reassigned; nothing auto-cancelled |
| TC-BR-031 | BR-SCH-014, FR-RES-004 | P1 | L2 | Confirmed reservation on R tomorrow | Set R `OUT_OF_SERVICE` tomorrow | PATCH status | Reservation stays `CONFIRMED` + `NEEDS_REALLOCATION`; alert raised; new holds refused |

## 2. Organization and policy (BR-ORG)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-040 | BR-ORG-001, FR-APT-001 | P1 | L4 | Org D `PENDING_VERIFICATION`; Org A `ACTIVE` with one branch `TEMPORARILY_CLOSED` | Public search | GET /public/branches | Org D absent; closed branch shown closed with no slots |
| TC-BR-041 | BR-ORG-002, FR-SVC-002 | P1 | L2 | Clinical group not verified | Enable vaccination at A1 | Enable offering | `422 QUALIFICATION_REQUIRED` |
| TC-BR-042 | BR-ORG-002 | P1 | L2 | Verified group; only vet's qualification expired yesterday | Enable vaccination | Enable | `422 QUALIFICATION_REQUIRED`; with a valid one → OK |
| TC-BR-043 | BR-ORG-003, BR-DAT-003 | P1 | L2 | Appointment booked under policy v1 | Publish policy v2 (shorter free window); cancel | Cancel | Outcome computed from v1 snapshot |
| TC-BR-044 | BR-ORG-004, FR-ORG-009 | P1 | L4 | A2 has a future appointment and a customer credit | Set A2 `CLOSED` | PATCH status | `422 RULE_VIOLATION` listing open items; after resolving → `CLOSED` |
| TC-BR-045 | BR-ORG-005 | P1 | L4 | Org C `SUSPENDED` | Staff: GET pet; POST appointment; POST charge. Owner: GET receipts | Call | Reads OK; writes `403 TENANT_SUSPENDED_READ_ONLY`; owner reads OK |
| TC-BR-046 | BR-ORG-005 | P2 | L2 | Org C has reminders queued and a clinic cancellation notice | Run J04/J11 | Run jobs | Reminders suppressed; cancellation sent |

## 3. Pets and customers (BR-PET)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-050 | BR-PET-001 | P1 | L2 | Pet with owner U1 | Attempt to set a second current owner | Direct domain call | Rejected; exactly one current ownership; periods don't overlap |
| TC-BR-051 | BR-PET-002, FR-PET-008 | P2 | L4 | Pet with caregiver C; transfer to U2 | U2 accepts | Accept transfer | U1 and C lose access (next request `404`/`403`); U2 sees history scope chosen by U1 |
| TC-BR-052 | BR-PET-002 | P2 | L4 | Pet has open boarding stay (fixture) | Initiate transfer | POST transfer | `422 RULE_VIOLATION` `BR-PET-002` |
| TC-BR-053 | BR-PET-003, BR-SEC-008 | P2 | L4 | Caregiver C with scope `book` only, expires D+7 | C views records; C books; C creates delegation; at D+8 C books | Calls | View `403`; book OK; delegate `403`; after expiry `403` |
| TC-BR-054 | BR-PET-004, FR-PET-006 | P1 | L4 | Active pet with chip `704000000000001` in Org B | Org A registers same chip | POST identifier | `409 DUPLICATE`; resolution case opened; response reveals no owner data of the other pet |
| TC-BR-055 | BR-PET-004 | P2 | L2 | Pet with chip is deceased (inactive) | Register same chip on new pet | POST | Allowed (uniqueness among **active** pets) |
| TC-BR-056 | BR-PET-006 | P1 | L4 | Customer "Nguyễn Văn An" in Org A only | Org B staff searches "nguyen van an" | GET /customers?q= | Empty result |
| TC-BR-057 | BR-PET-007, FR-SVC-008 | P1 | L1 | Weight-based price; `weight_validity_days` V=30 | Last staff weight at D−29, D−30, D−31; owner-entered weight at D−1 | Estimate | D−29/D−30 → single price; D−31 → range; owner weight ignored |

## 4. Medical, vaccination and prescription (BR-MED, BR-VAC, BR-RX)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-060 | BR-MED-001, FR-MED-010 | P1 | L4 | `tech1` (no vet role) | Finalize encounter | POST /encounters/{id}/finalize | `403 FORBIDDEN` |
| TC-BR-061 | BR-MED-001 | P1 | L4 | `vet1` qualification expired | Finalize; record vaccination; issue Rx | Calls | Each `422 QUALIFICATION_REQUIRED` |
| TC-BR-062 | BR-MED-001 | P1 | L4 | `vet1` is vet in Org A, receptionist in Org B | In Org B context, finalize an Org B encounter | Call | `403 FORBIDDEN` (role per active context, BR-SEC-003) |
| TC-BR-063 | BR-MED-002, BR-DAT-001 | P1 | L4 | Finalized encounter v1 | PUT draft; POST addendum without reason; with reason | Calls | Draft edit `422 RECORD_IMMUTABLE`; no reason `400 VALIDATION_FAILED`; with reason → v2, status `AMENDED`, v1 still readable |
| TC-BR-064 | BR-MED-003 | P2 | L2 | Draft created at T, `finalize_within` V=24 h | Run J23 at T+23 h 59 m and T+24 h 1 m | Run job | First run: no alert; second: one alert to author and Branch Manager; re-run: no duplicate |
| TC-BR-065 | BR-MED-003, FR-STF-008 | P2 | L4 | `vet1` owns a draft | Offboard `vet1` | POST /employees/{id}/offboard | `422 RULE_VIOLATION` until the draft is reassigned |
| TC-BR-066 | BR-MED-004 | P1 | L4 | Draft encounter | Diagnosis status `RESOLVED` | PUT draft | `400 VALIDATION_FAILED`; `PROVISIONAL`/`CONFIRMED`/`RULED_OUT` accepted |
| TC-BR-067 | BR-MED-004 | P2 | L2 | Enc1 finalized with D `PROVISIONAL` in episode E | Enc2 records D `CONFIRMED` | Finalize Enc2 | Enc1 diagnosis unchanged; episode shows `CONFIRMED` |
| TC-BR-068 | BR-MED-005 | P2 | L3 | – | Code scan | ArchUnit: no application service creates diagnosis/dose/eligibility without an authenticated clinician actor | Rule passes; every such record has `created_by` = vet user |
| TC-BR-069 | BR-MED-006, FR-RX-002 | P1 | L4 | Pet allergy to substance group "penicillins" | Add amoxicillin line; issue without ack; ack with reason | Calls | Warning returned; issue `422 ALLERGY_ACK_REQUIRED`; after ack OK, override reason audited |
| TC-BR-070 | BR-MED-007, FR-PET-009 | P1 | L2 | Pet has future appointment, active plan, reminders | Record death | POST | Future appointment `CANCELLED` (initiator CLINIC, full refund), plan `CLOSED`, reminders cancelled, new booking `422 PET_DECEASED` |
| TC-BR-071 | BR-MED-008, FR-APT-012 | P1 | L4 | Visit with accepted estimate; add unplanned chargeable item | Start it without approval; with owner approval; with vet emergency reason | Calls | `422 OWNER_APPROVAL_REQUIRED`; approval → start OK; emergency reason → start OK and audited |
| TC-BR-072 | BR-VAC-001, BR-INV-005 | P1 | L4 | Batches: B3 expired, B4 quarantined, B5 in other branch | Record vaccination with each | POST /vaccinations | Each `422 BATCH_NOT_ISSUABLE` |
| TC-BR-073 | BR-VAC-001 | P1 | L1 | Batch expires on D | Administer on D, D+1 | Validate | D accepted (unexpired on the administration date); D+1 rejected |
| TC-BR-074 | BR-VAC-002 | P1 | L4 | Screening `ELIGIBLE` recorded in **another** ServiceOrder | Administer | POST | `422 PREREQUISITE_NOT_MET`; with same-visit `ELIGIBLE` → OK |
| TC-BR-075 | BR-VAC-002, SM-04 | P1 | L4 | Screening decisions `POSTPONE` (new date), `DECLINE_BY_OWNER`, `NOT_INDICATED` (FR-VAC-004) | Decide | POST /service-order-items/{id}/screening-decision | Item → `NOT_PERFORMED`; no vaccine charge; stock reservation released; `POSTPONE` moves the due date and offers a follow-up; `DECLINE_BY_OWNER` records informed refusal; decision signed by the vet and immutable |
| TC-BR-076 | BR-VAC-003 | P1 | L4 | Protocol `DRAFT` | Create plan from it | POST plan | `422 RULE_VIOLATION`; after vet approval → plan references the protocol version |
| TC-BR-077 | BR-VAC-004 | P1 | L2 | Owner-entered record (`UNVERIFIED`) matches dose 1; policy flag off/on | Recompute | J05 | Off: dose not `SATISFIED`, record listed separately. On: `SATISFIED` |
| TC-BR-078 | BR-VAC-005, FR-VAC-012 | P2 | L2 | Vial opened at T, window V=8 h | Draw dose at T+8 h−1 min and T+8 h+1 min | Record | First OK; second `422 BATCH_NOT_ISSUABLE`; remaining doses written off at window end |
| TC-BR-079 | BR-VAC-006, FR-VAC-009 | P1 | L4 | Batch B1 used for 3 pets in A1 and A2 | Recall B1 | POST /inventory-batches/{id}/recall | B1 `RECALLED` in all warehouses of Org A; 3 follow-ups; each closes only with a vet decision |
| TC-BR-080 | BR-VAC-007 | P1 | L1 | Due D, reminder offset 7, grace 3 | Status at D−8, D−7, D, D+3, D+4 | Compute | `UPCOMING`, `DUE`, `DUE`, `DUE`, `OVERDUE` |
| TC-BR-081 | BR-VAC-007 | P2 | L4 | Dose due D | Postpone without reason; with reason to D+14 | Calls | `400`; then due D+14, reminders rescheduled, history kept |
| TC-BR-082 | BR-VAC-008 | P2 | L4 | Rabies record missing batch | Record | POST | `400 VALIDATION_FAILED` (product, batch, date, facility, vet mandatory); booklet export includes all fields |
| TC-BR-083 | BR-RX-001 | P1 | L4 | Issued prescription | PATCH line | PATCH /prescriptions/{id} | `422 RECORD_IMMUTABLE`; replace → new Rx linked, old `REPLACED` |
| TC-BR-084 | BR-RX-002 | P1 | L4 | Line prescribed 10 tablets; 6 dispensed | Dispense 4; 5 | POST /dispenses | 4 → `DISPENSED`; 5 → `422 DISPENSE_EXCEEDS_PRESCRIBED` |
| TC-BR-085 | BR-RX-002, BR-INV-006 | P2 | L1 | Prescribed 1 box (= 20 tablets) | Dispense 20 tablets then 1 tablet | Validate | Comparison in base units; 21st tablet rejected |
| TC-BR-086 | BR-RX-004 | P2 | L4 | Item `rx_only` | Retail charge line without Rx; dispense against Rx of Org B | Calls | Both `422 RULE_VIOLATION` `BR-RX-004` |
| TC-BR-087 | BR-RX-005 | P1 | L1 | Issued at T, `rx_validity_days` V=7 | Dispense at T+7 d−1 s, T+7 d+1 s | Validate | First OK; second `422 PRESCRIPTION_EXPIRED` |

## 5. Inventory (BR-INV)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-090 | BR-INV-001 | P1 | L2 | Batch on-hand 2 | Issue 2; issue 1 | Issue | 2 → on-hand 0; 1 → `422 STOCK_INSUFFICIENT`; never negative |
| TC-BR-091 | BR-INV-001 | P2 | L2 | On-hand 2, reserved 2 | Reserve 1 more | Reserve | Allowed with warning (available −1); issue of 3 refused |
| TC-BR-092 | BR-INV-003 | P1 | L2 | Booking with vaccination planned | Create appointment, quotation, encounter order | Inspect ledger | No `stock_transaction`; at most `stock_reservation` |
| TC-BR-093 | BR-INV-004, FR-INV-010 | P1 | L4 | B1 exp D+30, B2 exp D+90 | Request suggestion; issue B2 without reason; with reason | Calls | Suggest B1; B2 no reason `422 FEFO_OVERRIDE_REASON_REQUIRED`; with reason OK |
| TC-BR-094 | BR-INV-006, FR-INV-004 | P2 | L1 | Item allows no fraction; factor box=10 | Receive 1.5 boxes; 1 box | Validate | 1.5 → `400`; 1 box stored as 10 base units with factor version |
| TC-BR-095 | BR-INV-007 | P1 | L4 | Vaccine administered, invoice voided, appointment cancelled | Inspect stock | – | On-hand unchanged; only POST /stock-returns creates `RETURN` |
| TC-BR-096 | BR-INV-008, BR-SEC-011, FR-INV-008 | P2 | L4 | Count variance value > threshold, counted by `inv1` | `inv1` approves; `bm1` approves | Calls | `422 SAME_PERSON_APPROVAL`; `bm1` → posted adjustment |
| TC-BR-097 | BR-INV-009, FR-INV-007 | P2 | L4 | Transfer 10 from W1 to W2, shipped | Check availability; receive 9 | Calls | 10 unavailable at both; on receipt W2 +9, variance 1 recorded |
| TC-BR-099 | FR-INV-015, BR-INV-007, BR-INV-002 | P1 | L4 | Dispense of 10 tablets; 4 returned unopened | Return 4; return 7 more; repeat same return (same key) | POST /stock-returns | First → `RETURN` +4 to the original batch, linked to the source line; 7 → `422 RULE_VIOLATION` (exceeds issued − returned); repeat → idempotent replay; expired/recalled batch return → quarantined, not available |

## 6. Finance (BR-FIN)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-100 | BR-FIN-001 | P1 | L4 | Completed visit with unpaid invoice | Finalize encounter; view record; void invoice | Calls | Clinical actions unaffected by payment status; void changes no clinical record |
| TC-BR-101 | BR-FIN-002 | P1 | L4 | Issued invoice | Change line price | PATCH | `422 RECORD_IMMUTABLE`; adjustment document (credit/debit note) is the only path |
| TC-BR-102 | BR-FIN-002, SM-18 | P1 | L2 | Issued invoice, no payments | Void; re-draft for the same service order | Calls | Charges back to `OPEN`; new invoice line references the same charge line (no unique violation) |
| TC-BR-103 | BR-FIN-004 | P1 | L4 | Invoice due 500,000 | Allocate 300,000 then 300,000 | POST /payments | 2nd: allocate 200,000, excess 100,000 → change (cash) or customer credit; never `> due` |
| TC-BR-104 | BR-FIN-004 | P1 | L4 | Same | Explicit allocation 600,000 | POST | `422 ALLOCATION_EXCEEDS_DUE` |
| TC-BR-105 | BR-FIN-005 | P1 | L4 | Payment 300,000 captured, 100,000 refunded | Refund 200,000; 200,001 | POST /refunds | First OK → `REFUNDED`; second `422 REFUND_EXCEEDS_CAPTURED` |
| TC-BR-106 | BR-FIN-006 | P1 | L1 | Thresholds branch 1,000,000, org 5,000,000 | Refund 1,000,000; 1,000,001; 5,000,001; policy-driven deposit refund 2,000,000 | Route | 1,000,000 (not above branch threshold) → `APPROVED` without manager; 1,000,001 and 5,000,000 → Branch Manager; 5,000,001 → Org Owner; policy-driven → auto-approved (SM-20, SDS 05 §5.8) |
| TC-BR-107 | BR-FIN-006, BR-SEC-011 | P1 | L4 | Refund requested by `bm1` | `bm1` approves | POST approve | `422 SAME_PERSON_APPROVAL` |
| TC-BR-108 | BR-FIN-007 | P1 | L1 | Decision table: initiator {OWNER, CLINIC} × window {in, out} × event {cancel, reject, no-show, complete, clinical postpone} | All combinations | Evaluate | Matches BR-FIN-007 table; completion allocates deposit to invoice |
| TC-BR-109 | BR-FIN-009 | P2 | L2 | Org A and Org B merchant accounts | Payment intent for Org A invoice | Create intent | Uses Org A merchant credentials only |
| TC-BR-110 | BR-FIN-010, FR-PAY-002 | P1 | L4 | Quotation v1 sent, v2 revision sent | Accept v1; accept expired v2 (clock past validity); accept v2 valid | Calls | v1 `409 INVALID_STATE_TRANSITION` (`SUPERSEDED`); expired `422 QUOTATION_EXPIRED`; v2 `ACCEPTED` and immutable |
| TC-BR-111 | BR-FIN-011, BR-MED-008 | P1 | L4 | Accepted quotation total 2,000,000 | Add charges beyond it without approval | Issue invoice | Unapproved lines excluded from issue / blocked per policy |
| TC-BR-112 | BR-FIN-012 | P1 | L4 | Estimate 300,000 at booking; price v2 450,000 at service; threshold 10% | Check-in without ack; with ack | POST /check-in | `422 PRICE_VARIANCE_ACK_REQUIRED`; with ack line = 450,000. Branch `AT_BOOKING` → 300,000 |
| TC-BR-113 | BR-FIN-014, FR-PAY-012 | P1 | L4 | No open shift for `cash1` | Record cash payment | POST /payments | `422 CASH_SHIFT_REQUIRED` |
| TC-BR-114 | BR-FIN-014 | P2 | L4 | Closed shift with discrepancy −20,000 | Edit closed shift; record cash into it | Calls | `422 RECORD_IMMUTABLE`; discrepancy stored, not editable |
| TC-BR-118 | FR-PAY-012, BR-FIN-014 | P1 | L4 | Shift opened with float 500,000; cash payments 1,200,000; cash refund 100,000 | Close with counted 1,600,000; with 1,580,000 | POST /cash-shifts/{id}/close | Expected cash = 1,600,000; first closes with 0 discrepancy; second closes with −20,000 discrepancy and reason required; close twice → `409 INVALID_STATE_TRANSITION` |
| TC-BR-119 | FR-PAY-008, BR-FIN-007 | P1 | L4 | Clinic cancels appointment with 200,000 deposit; owner chooses carry-over | Cancel with `depositOutcome=CARRY_OVER`; book again | Calls | No refund; customer credit 200,000 usable on the new booking deposit; credit never auto-expires silently |
| TC-BR-115 | BR-FIN-016, FR-PAY-004 | P1 | L4 | `rec1` max discount 10% | Apply 10%; 10.01% | Calls | 10% OK; above → `422 DISCOUNT_LIMIT_EXCEEDED` until manager approves |
| TC-BR-116 | BR-FIN-016 | P1 | L1 | Line 50,000; voucher 80,000 | Apply | Compute | Line floors at 0; excess voucher not converted to cash |
| TC-BR-117 | NFR-DI-02 | P1 | L1 | 3 lines 33,333 VND, 10% discount | Compute totals | Compute | Integer VND; documented rounding; Σlines = total exactly |

## 7. Data, security-related and audit rules (BR-DAT, BR-SEC)

Security rules are tested in [05-security](05-security.md). Data rules:

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-120 | BR-DAT-002, NFR-AUD-01 | P1 | L2 | – | Finalize encounter with a fault injected after the audit insert | Run | Both rolled back together; with success both committed (same transaction) |
| TC-BR-121 | BR-DAT-003 | P1 | L2 | Charge line at 300,000 (price v1) | Publish v2 600,000 | Re-read line | 300,000, `price_version_id`=v1 |
| TC-BR-122 | BR-DAT-004 | P2 | L4 | Owner-entered vaccination | Staff and owner views | GET | `source=OWNER`, `verification=UNVERIFIED`; never rendered as verified |
| TC-BR-123 | BR-DAT-005 | P2 | L4 | Service referenced by an appointment | Delete; deactivate | Calls | No delete endpoint (`405`); deactivate OK; existing references still resolve |
| TC-BR-124 | BR-DAT-008 | P1 | L1 | Branch TZ Asia/Ho_Chi_Minh | Dose due "2027-01-01"; instant 2026-12-31T17:30Z | Compute | Business date = 2027-01-01 local; API returns UTC instants with `Z` |
| TC-BR-125 | BR-DAT-009 | P3 | L2 | DSR erase for customer with invoices (retention placeholder) | Execute erase | Run | Identifiers anonymised; invoice and clinical content retained (B-05) |
| TC-BR-126 | BR-DAT-010, FR-NOT-004 | P1 | L2 | Owner without marketing opt-in | Marketing campaign event | Dispatch | Not sent; transactional messages still sent; consent version recorded |
| TC-BR-127 | BR-DAT-011 | P1 | L2 | Issued invoice, captured payment | UPDATE amounts as app role | SQL | Rejected; correction only via credit note / refund rows |
| TC-BR-128 | BR-DAT-012, FR-AUTH-002 | P1 | L4 | Phone verified by U1 | U2 verifies same phone | Confirm OTP | `409 DUPLICATE`; no automatic merge |
| TC-BR-129 | BR-DAT-012, FR-PET-012 | P2 | L4 | Walk-in customer with phone X; U1 verifies X | Link | Flow | Customer linked to U1 only after verification (SC-37) |

## 8. Rules covered in other files

| Rule | Covered by |
|---|---|
| BR-SEC-001..012 | TC-SEC ([05](05-security.md)) |
| BR-DAT-006, BR-DAT-007, BR-INV-002, BR-RX-003, BR-FIN-003, BR-FIN-008, NFR-CON-* | TC-CON ([06](06-transactions-concurrency.md)) |
| BR-FIN-013 (packages), BR-FIN-015 (e-invoice) | R2 / NEED VALIDATION: AT only; e-invoice adapter stub test TC-NJ-033 |
| BR-LAB, BR-SUR, BR-GRM, BR-HTL | Not designed (STP G-01) |

## Approved backend acceptance cases

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-BR-130 | BR-SCH-006, FR-APT-007 | P1 | L4 | Deposit 200,000 VND, default cancellation policy | Owner cancels at 24 h and at 23 h 59 min on separate bookings | Cancel | Refund 200,000 and 100,000 respectively, using original policy versions |
| TC-BR-131 | BR-SCH-007, FR-APT-014 | P1 | L4 | One customer with confirmed no-shows in two organizations | Reach 2, 3 and 5 in Org A during 90 days | Book | Warn, require deposit, then require staff confirmation. Org B count is independent. Log any exemption. |
| TC-BR-132 | BR-FIN-012, FR-SVC-004 | P1 | L4 | One 100,000 VND service and one 300,000 VND service | Change first price to 120,000 | Check in | 5% total increase, 20% line increase: require acknowledgement. Accepted valid quote retains its prices. |
| TC-BR-133 | BR-FIN-007, FR-PAY-008 | P1 | L4 | 200,000 deposit, 150,000 completed exam, vaccine postponed | Complete and select refund or carry-over | Allocate | 150,000 settles invoice. Exactly 50,000 refunded or carried. Retry preserves totals. |
| TC-BR-134 | BR-INV-009, FR-INV-007 | P1 | L2 | Ship 100, receive 98 | Resolve missing two by later receipt or authorized loss | Reconcile per lot | Destination initially gains 98. Final destination gains 100 or 98 respectively. Source remains debited 100. |
| TC-BR-135 | FR-PAY-016, BR-SEC-011 | P1 | L4 | Unpaid invoice and credit terms disabled | Enable approved terms, post payment then authorized write-off | Rebuild balances | Initial terms denied. Later due date and approvals recorded. Rebuilt balance matches ledger with no duplicate entry. |
| TC-BR-136 | FR-PET-002, BR-DAT-012 | P1 | L4 | Two Customer files share a phone | Verify phone then try to claim | Inspect owner timeline | Only independently confirmed file links. No unrelated pet history is returned. |
| TC-BR-137 | FR-ORG-009, BR-ORG-004 | P1 | L4 | Closing organization with ongoing visit and unresolved deposit | Attempt closure before and after reconciliation | Read as owner | Reject premature closure. After resolution staff access ends and published records remain owner-visible within retention. |
| TC-BR-138 | FR-INV-010, BR-INV-005 | P1 | L2 | Same batch held in two warehouses | Cross warning dates, deplete first warehouse, then recall the batch | Issue at both sites | Expiry alerts at 90/60/30/7 days. Depletion local to warehouse. Recall blocks issue in both and traces past use. |
| TC-BR-139 | FR-STF-001, FR-STF-008 | P1 | L4 | Vet leaves and returns to same organization | Open new employment period and issue new branch grant | Access old and new scopes | Same employee ID and historical signatures. Old grants remain ended. Only fresh scope is authorized. |
