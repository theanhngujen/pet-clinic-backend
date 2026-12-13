# 07 – Transactions, Concurrency and Idempotency

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-07 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 07 §7, §12, §13](../requirements/07-non-functional-requirements.md), [03 Data Model](03-data-model.md), [05 Business Logic](05-business-logic.md) |

## 1. Principles

1. **One command, one local transaction.** PostgreSQL `READ COMMITTED` + explicit row locks where an invariant spans rows. No distributed transactions.
2. **Invariants that must never break are protected by the database** (unique keys, checks, exclusion constraints) or by a row lock taken before the check.
3. **External calls are outside transactions.** Domain state is committed first; provider calls are driven by the outbox or a job and are retried (NFR-AVL-03, [SRS 08 §4](../requirements/08-external-interface-requirements.md#4-integration-principles)).
4. **Every retryable command is idempotent** (BR-DAT-007, NFR-REL-01).

## 2. Transaction boundaries

| Use case | In one transaction | After commit (async) | Requirement |
|---|---|---|---|
| Create appointment | Resource/employee locks, reservations `HELD`, appointment, items, deposit requirement, history, audit, event | Notification | BR-SCH-001, BR-SCH-004 |
| Check-in | Appointment → `CHECKED_IN`, service order + items, reservations → `CONFIRMED`/`IN_USE`, charge lines, audit | Queue update, notification | SM-01, SM-03 |
| Vaccination / procedure / dispense / surgical consumption | Source record + stock issue (ledger + balance) + charge line + audit | Reminders, records cache | NFR-DI-01 |
| Encounter finalize | Version row, status, audit | Owner notification | BR-MED-002 |
| Offline payment | Payment `CAPTURED`, allocations, invoice status, cash-shift link, receipt number, audit | Receipt notification | BR-FIN-004, BR-FIN-014 |
| Gateway callback | `gateway_event`, payment `CAPTURED`, allocation, deposit requirement `SATISFIED`, audit, `PaymentCaptured` | Appointment confirmation (own tx), notification | SRS 08 §5 P3 |
| Online payment intent | Payment `PENDING` with server amount and expiry | Gateway call creates the provider intent; failure → `FAILED` | NFR-SEC-08 |
| Refund execution | Refund `PROCESSING` | Gateway refund; result in a new tx | BR-FIN-005 |
| Issue invoice | Lock invoice; lines frozen; number from `document_sequence`; deposit allocations; audit | Notification | BR-FIN-002 |

Cross-module atomic writes use the published ports listed in [02 §2](02-domain-modules.md#2-module-dependencies), joined to the caller's transaction (`Propagation.MANDATORY`).

## 3. Concurrency control

### 3.1 Lock catalogue

| Invariant | Mechanism | Lock order |
|---|---|---|
| Resource capacity never exceeded (BR-SCH-001, BR-HTL-001, NFR-CON-01) | `SELECT … FROM res.resource WHERE id = ANY(:ids) ORDER BY id FOR UPDATE`, then compute the maximum overlapping quantity of active reservations (`HELD` with `hold_until > now()`, `CONFIRMED`, `IN_USE`) for the interval; insert if `max + qty ≤ capacity` | Resources by ID, before employees |
| Staff not double-assigned (BR-SCH-002) | Lock `staff.employee` rows (`FOR UPDATE`), check overlapping `staff_assignment` (except `concurrent_allowed` up to the configured concurrency) | Also serialize confirmed vet shifts by platform User across memberships. After resources, by stable identity |
| Pet not in two places (BR-SCH-009) | Serialize on the global pet identity and check the purpose-limited busy intervals across all organizations during create/reschedule/check-in | After employees |
| Stock non-negative (BR-INV-001) | Conditional `UPDATE stock_balance … WHERE on_hand_base >= :q` (row lock implicit) + `CHECK` | Balance rows by (warehouse, batch) |
| Exactly-once stock movement (BR-INV-002) | Unique `uq_stock_source`; on conflict return existing row | – |
| Cumulative dispense ≤ prescribed (BR-RX-002) | Lock `prescription_item` rows, sum dispenses, insert | Items by ID, before stock |
| Invoice allocation ≤ due (BR-FIN-004, NFR-CON-03) | `SELECT … FROM billing.invoice … FOR UPDATE`; recompute; `CHECK (allocated_vnd <= adjusted_total_vnd)` | Invoices by ID, after payment |
| Voucher usage limit (BR-FIN-016, R4) | `UPDATE voucher SET usage_count = usage_count + 1 WHERE id = :id AND usage_count < usage_limit` | – |
| Refund ≤ captured (BR-FIN-005) | Lock `payment` row; `CHECK (refunded_vnd <= amount_vnd)` | Payment before refund |
| One gateway txn → one payment (BR-FIN-003) | Unique `uq_gateway_txn`; callback handler locks the payment by `intent_ref` | – |
| Document numbering | `UPDATE infra.document_sequence SET next_value = next_value + 1 … RETURNING` | Last in the tx (short hold) |
| Editable records (BR-DAT-006, NFR-CON-02) | Optimistic: `version` column; `UPDATE … WHERE id = :id AND version = :ifMatch` → 0 rows = `412` | – |

Deadlock avoidance: locks are always taken in the order resources → employees → pet → prescription items → stock balances → payment → invoices → sequence, each set sorted by ID. Transactions are short (no I/O to providers). A detected deadlock (`40P01`) is retried once transparently for idempotent commands.

### 3.2 Capacity check (pseudo-SQL)

```sql
-- inside the transaction, after locking the resource row
SELECT coalesce(max(concurrent), 0) AS peak FROM (
  SELECT p.t, sum(p.q) OVER (ORDER BY p.t, p.q) AS concurrent   -- ends (-q) sort before starts at the same instant
  FROM res.resource_reservation r
  CROSS JOIN LATERAL (VALUES (greatest(lower(r.period), lower(:requested)),  r.quantity),
                             (least(upper(r.period),    upper(:requested)), -r.quantity)) AS p(t, q)
  WHERE r.resource_id = :resourceId
    AND r.period && :requested
    AND (r.status IN ('CONFIRMED','IN_USE') OR (r.status = 'HELD' AND r.hold_until > now()))
) s;
-- accept if peak + :qty <= capacity (0 during OUT_OF_SERVICE / MAINTENANCE periods, BR-SCH-014)
```

For capacity-1 resources this reduces to an existence check. Verified by the NFR-CON-01 test: 50 parallel requests for one unit → exactly one success.

### 3.3 Hot-spot considerations

Locks are per resource row, so contention is limited to the same room/kennel pool at the same branch. Expected volume (≈ 30 appointments per branch per day, ASM-06) makes contention negligible. Availability search takes no locks.

## 4. Idempotency

### 4.1 Commands requiring `Idempotency-Key`

Appointment create/reschedule/cancel/no-show/check-in, walk-in, item add, resource reservation, vaccination and parasite-prevention records, procedures, dispenses, administrations, returns, goods receipts, stock consumption/transfer/write-off, payments, payment intents, allocations, refunds, invoice issue, encounter addenda, boarding reservation/check-in/extension/check-out, surgery schedule and consumptions (BR-DAT-007).

### 4.2 Mechanism

| Step | Behaviour |
|---|---|
| Scope | `(caller, active context, key)` – keys are not shared across users |
| First request | Insert `idempotency_record (IN_PROGRESS, request_hash)` in its own short transaction (unique key) |
| Execution | Business transaction runs; on success it updates the record to `COMPLETED` with status code, body and resource ref **in the same transaction** |
| Replay, same hash | Reauthorize in the current context, then return the stored response (same status and body) with header `Idempotent-Replayed: true` |
| Replay, different hash | `422 IDEMPOTENCY_KEY_REUSED` |
| Concurrent duplicate | `409 IDEMPOTENCY_IN_PROGRESS` with `Retry-After: 1` |
| Business failure | After rollback, release or recover the attempt so an authorized caller can retry |
| Expiry | 24 h; purged by J13 |
| Natural keys | Independently, DB unique keys (`uq_stock_source`, `uq_charge_source`, `uq_gateway_txn`, `uq_notification`) guarantee exactly-once effects even if a key is missing or expired |

### 4.3 Idempotency record states

```mermaid
stateDiagram-v2
  [*] --> IN_PROGRESS: first request (unique insert)
  IN_PROGRESS --> COMPLETED: business tx commits (same tx)
  IN_PROGRESS --> [*]: business tx fails (record removed)
  COMPLETED --> COMPLETED: replay returns stored response
  COMPLETED --> [*]: expires (J13)
```

## 5. Transactional outbox

Domain events are stored in the same transaction as the change by the Spring Modulith event publication registry (table `infra.event_publication`), then delivered to `@ApplicationModuleListener` handlers after commit (ADR-007, NFR-REL-02).

| Concern | Design |
|---|---|
| No lost events | Event row commits with the domain change; incomplete publications are resubmitted on restart and by job J12 every 5 min |
| No ghost events | Events of rolled-back transactions are never stored |
| At-least-once delivery | Every handler is idempotent: it uses a natural unique key (e.g. `notification (event_id, recipient, channel)`) or checks the target state guard |
| Ordering | Not guaranteed across aggregates; handlers re-read current state and rely on guards |
| Handler failure | Publication stays incomplete; retried with back-off; after 10 attempts an ops alert fires (NFR-OBS-02 "job lag") |
| Retention | Completed publications deleted after 7 days |

```mermaid
stateDiagram-v2
  [*] --> PUBLISHED: stored in producer tx
  PUBLISHED --> COMPLETED: handler tx commits
  PUBLISHED --> PUBLISHED: handler failed → resubmit (J12, back-off)
  PUBLISHED --> STUCK: attempts >= 10 → ops alert
  STUCK --> PUBLISHED: manual resubmit
  COMPLETED --> [*]: purge after 7 days
```

## 6. Consistency checks (NFR-DI-03)

Job J09 runs daily per tenant and reports anomalies as platform alerts:

- `stock_balance.on_hand_base` = sum of `stock_transaction.qty_base` per (warehouse, batch);
- invoice `allocated_vnd` = sum of allocations; charge lines in `INVOICED` have an invoice line;
- payments `PENDING` older than N hours; captured payments without allocation or credit;
- reservations `HELD` past `hold_until` not yet expired (job lag);
- audit chain continuity (J10 seals).

## Approved backend decisions

### Q11

**Atomic work and events.** Post the vaccination record, stock issue, charge, audit and event publication in one transaction. Schedule reminders and deliver notifications after commit with retry.

### Q32

**Concurrency.** Use PostgreSQL READ COMMITTED. Lock contended bookings, resources and payment allocations, use conditional updates for stock and version checks for editable drafts, profiles and service configuration. Of 50 requests for one ordinary slot, exactly one succeeds.

### Q33

**Cross-tenant schedules.** Prevent overlapping confirmed appointments for the same global Pet and overlapping confirmed work shifts for a veterinarian across employers. Serialize against a platform-wide identity and a narrowly scoped busy-interval store. Return only the conflict to an authorized booking or rostering caller.

### Q35

**Idempotent commands.** Persist a caller- and context-scoped key, request hash and completed result for 24 hours. Reauthorize before replay. Same payload returns the original result, changed payload returns 422, an active attempt returns 409 with Retry-After. A rolled-back attempt can retry. Recover abandoned attempts only after checking transaction outcome and durable business keys.

### Q37

**Outbox.** Use the PostgreSQL Spring Modulith publication registry. Consumers tolerate at-least-once delivery. Retry failed publications with exponential backoff. After ten failed attempts alert operations for manual replay. Retain completed publications for seven days.
