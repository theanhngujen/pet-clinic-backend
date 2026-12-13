# STD 06 – Transactions, Concurrency and Idempotency (TS-04)

Basis: [SDS 07](../../design/07-transactions-concurrency.md), [SDS 05 §5.9](../../design/05-business-logic.md). Parallel tests start N threads behind a barrier against the real database and are repeated ×20 in the `concurrency` suite ([STD §4](../STD.md#4-regression-suites)).

## 1. Concurrency

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-CON-001 | NFR-CON-01, BR-SCH-001, SC-21, THR-09 | P1 | L2, L6 (staging nightly) | Resource capacity 1, one free slot | 50 parallel booking requests for that slot (different owners and pets) | Fire together | Exactly 1 success; 49 × `409 CAPACITY_UNAVAILABLE`; no deadlock error surfaces to clients; reservation count = 1 |
| TC-CON-002 | NFR-CON-01 | P1 | L2 | Capacity 3 | 20 parallel requests | Fire | Exactly 3 successes; peak overlap ≤ 3 |
| TC-CON-003 | BR-SCH-001, lock order | P1 | L2 | Two services needing resources R1 and R2 | 20 requests needing (R1,R2) and 20 needing (R2,R1) | Fire | No deadlock (global lock order); capacity respected |
| TC-CON-004 | BR-SCH-002 | P1 | L2 | One vet, one slot | 10 parallel assignments of the vet to overlapping items | Fire | Exactly 1 succeeds |
| TC-CON-005 | BR-SCH-009 | P1 | L2 | One pet | 10 parallel bookings for the pet at overlapping times in A1 and A2 | Fire | Exactly 1 succeeds |
| TC-CON-006 | BR-SCH-004 | P1 | L2 | Hold at `hold_until` = T | J01 expiry and deposit capture at T−ε in parallel | Race | Either confirmed (capture won) or expired + late-payment path (TC-CON-030); never confirmed **and** capacity double-used |
| TC-CON-010 | BR-INV-001, NFR-DI-01 | P1 | L2 | Batch on-hand 5 | 10 parallel issues of 1 (different source lines) | Fire | Exactly 5 succeed; on-hand 0; 5 × `STOCK_INSUFFICIENT` |
| TC-CON-011 | BR-INV-002, BR-RX-003 | P1 | L2 | Dispense line L | 10 parallel submissions of the same dispense (same source line) | Fire | One stock transaction, one charge line; others return the original result (idempotent) |
| TC-CON-012 | NFR-CON-03, BR-FIN-004 | P1 | L2 | Invoice due 500,000 | 10 parallel payments of 100,000 | Fire | Allocations total exactly 500,000; extra payments become customer credit/change; invoice `PAID` |
| TC-CON-013 | NFR-CON-03, BR-FIN-016 | P2 | L2 | Voucher usage limit 1 | 10 parallel applications | Fire | Exactly 1 applied |
| TC-CON-014 | BR-FIN-005 | P1 | L2 | Payment 300,000 | 5 parallel refunds of 100,000 | Fire | Total refunded ≤ 300,000; ≥ 2 rejected with `REFUND_EXCEEDS_CAPTURED` |
| TC-CON-015 | BR-DAT-006, NFR-CON-02, THR-10 | P1 | L4 | Encounter draft v3 | Two users save with `If-Match: "3"` simultaneously | Fire | One `200` (v4), one `412 VERSION_STALE` |
| TC-CON-016 | BR-SCH-010 | P2 | L2 | `reschedule_count` = 1, limit 2 | 5 parallel reschedules | Fire | Exactly 1 succeeds; count = 2 |
| TC-CON-017 | BR-VAC-005 | P2 | L2 | Multi-dose vial with 1 dose left | 3 parallel draws | Fire | Exactly 1 succeeds |

## 2. Atomicity and rollback

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-CON-020 | NFR-DI-01 | P1 | L2 | Vaccination administration (record + stock issue + charge line + audit + event) | Inject failure at each step in turn | Run ×5 (one per failure point) | Nothing persisted in any table; no event publication row; retry with same key succeeds once |
| TC-CON-021 | NFR-REL-02 | P1 | L2 | Command publishes event E | Roll back after publish | Run | No `event_publication` row; no notification |
| TC-CON-022 | BR-FIN-007, ADR (sync deposit outcome) | P1 | L2 | Cancel with deposit | Failure inside `DepositRequirements.applyOutcome` | Cancel | Appointment stays `CONFIRMED`; holds unchanged; no refund |
| TC-CON-023 | FR-APT-009 | P1 | L2 | Check-in creates ServiceOrder + items + reservations transfer | Fail on 2nd item | Check-in | Appointment still `CONFIRMED`; no ServiceOrder |
| TC-CON-024 | FR-APT-006 | P1 | L2 | Reschedule | Fail after releasing old reservations | Reschedule | Old reservations still `CONFIRMED` (single transaction) |
| TC-CON-025 | BR-VAC-006 | P2 | L2 | Recall with 3 affected pets | Fail on 3rd follow-up | Recall | Batch not `RECALLED`; no follow-ups (all or nothing) |

## 3. Payments and the late-payment workaround (Q36, OD-16 resolved)

Q36 approves SDS 05 §5.9. These are release acceptance cases for the online gateway.

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-CON-030 | BR-FIN-008, SC-24 | P1 | L5 | Appointment `EXPIRED`, slot still free | Verified success callback | Webhook | Payment `CAPTURED`; new appointment `CONFIRMED` with `rebooked_from_id`; deposit allocated from credit; expired appointment stays `EXPIRED` |
| TC-CON-031 | BR-FIN-008 | P1 | L5 | Appointment `EXPIRED`, slot taken | Callback; owner chooses none within `late_payment_offer_minutes` | Webhook; advance clock 24 h | Alternatives offered; then auto refund (approved, policy-driven); never over capacity |
| TC-CON-032 | BR-FIN-008, J03 | P1 | L2 | Intent `PENDING` past expiry; gateway stub says PAID / UNPAID / timeout | Run J03 | Job ×3 fixtures | PAID → captured; UNPAID → `EXPIRED`; timeout → stays `PENDING`, retried next run |
| TC-CON-033 | SM-19 residual | P2 | L4 | Payment `EXPIRED` after gateway confirmed unpaid | Success callback | Webhook | Not applied; `ORPHAN_CAPTURE` reconciliation item and alert; `200` to gateway |
| TC-CON-034 | J02, SRS 08 P4 | P1 | L2 | `PENDING` 16 min, no callback | Run J02 | Job | Gateway queried; status applied exactly once even if the callback arrives later |

## 4. Idempotency (BR-DAT-007, NFR-REL-01)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-CON-040 | BR-DAT-007, THR-11 | P1 | L4 | Idem command (each command in SDS 07 §4 list, table-driven) | Same key + same body twice | Calls | 2nd returns the stored status and body with header `Idempotent-Replayed: true`; one effect in DB |
| TC-CON-041 | BR-DAT-007 | P1 | L4 | Same | Same key, different body | Call | `422 IDEMPOTENCY_KEY_REUSED` |
| TC-CON-042 | BR-DAT-007 | P1 | L2 | First request still running (blocked in stub) | Same key in parallel | Fire | `409 IDEMPOTENCY_IN_PROGRESS` with `Retry-After` |
| TC-CON-043 | BR-DAT-007 | P2 | L4 | Same key used by user U1 | U2 sends same key | Call | Treated as a different key scope (per user/tenant); no data leak of U1's response |
| TC-CON-044 | NFR-REL-01 | P1 | L5 | Client timeout simulated (response dropped by proxy) | Retry with same key | Call | Effect once; retried response = original |
| TC-CON-045 | BR-DAT-007 | P2 | L2 | First request failed with `5xx` (rolled back) | Retry same key | Call | Executed again (failures are not cached); rolled-back business attempts can be retried after correction with appropriate request keys |
| TC-CON-046 | J13 | P3 | L2 | Key older than 24 h | Run J13; reuse key | Job, call | Record purged; reuse executes as new, but natural unique keys (`uq_stock_source`, `uq_charge_source`, `uq_gateway_txn`) still prevent a second effect for the same source line |
| TC-CON-050 | BR-FIN-003, SC-25, THR-11 | P1 | L4 | Intent `PENDING` | Same verified success callback ×5, including 2 concurrent | Webhook | One payment `CAPTURED`, one allocation, one notification; all acknowledged `200` |
| TC-CON-051 | BR-FIN-003 | P1 | L4 | `CAPTURED` | Failure callback after success | Webhook | Ignored; stays `CAPTURED`; logged |
| TC-CON-052 | BR-FIN-003, DB unique | P1 | L2 | – | Same gateway transaction ID for two different intents | Webhook | Second rejected (`409 DUPLICATE` internally), security event |

## Approved backend acceptance cases

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-CON-053 | BR-SCH-002, BR-SCH-009 | P1 | L2 | One vet User employed by two organizations, one global pet | Race overlapping confirmed shifts and, separately, appointments | Commit each pair concurrently | One succeeds per pair. Caller sees conflict without other organization, service or person details. |
| TC-CON-054 | BR-INV-002, FR-RX-004 | P1 | L2 | One dispense of 10 units, lots A=4 and B=6 | Submit then repeat after response loss | Inspect posting and totals | One dispense header, two lines of 4 and 6, one stock issue per line. Total charged quantity 10. |
| TC-CON-055 | BR-FIN-004, FR-PAY-009 | P1 | L2 | Invoices of 500,000 and 300,000 for same branch and Customer | Allocate one 800,000 payment, repeat, then try other branch/customer | Post | Both settled once. Reject allocations to mismatched organization, branch or customer. |
