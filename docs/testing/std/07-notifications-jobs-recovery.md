# STD 07 – Notifications, Scheduler Jobs and Failure Recovery

Basis: [SDS 08](../../design/08-notifications-jobs.md), [SDS 07 §5](../../design/07-transactions-concurrency.md#5-transactional-outbox). Job tests call the job with an injected clock; no sleeps.

## 1. Notifications (FR-NOT)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NJ-001 | FR-NOT-001 | P1 | L2 | Owner prefers Zalo then SMS | `AppointmentConfirmed` | Commit event; run J11 | One notification, channel per preference, template in owner locale, provider stub called once; in-app entry created |
| TC-NJ-002 | FR-NOT-004, BR-DAT-010 | P1 | L2 | Owner opted out of SMS | Same | Run | SMS not used; fallback per preference; transactional still delivered in-app |
| TC-NJ-003 | FR-NOT-005 | P2 | L2 | Provider stub returns 500 twice then 200 | Dispatch | Run J11 ×3 | Attempts 1–2 `FAILED` with backoff; attempt 3 `SENT`; attempts logged; no duplicate send |
| TC-NJ-004 | FR-NOT-005 | P2 | L2 | Provider permanently fails (max attempts) | Dispatch | Run until max | `FAILED` final; staff alert; fallback channel used if configured |
| TC-NJ-005 | FR-NOT-006 | P1 | L4 | 3 unread in-app | GET /me/notifications; mark read | Calls | Paged list, unread count; mark read idempotent |
| TC-NJ-006 | FR-NOT-007 | P1 | L2 | Low stock, overrun, unassigned item | Events | Run | Staff alerts to the right branch roles only |
| TC-NJ-008 | FR-NOT-003 | P3 | L4 | Template v1 used; v2 published | Send | Dispatch | v2 used for new sends; sent notifications keep v1 reference; placeholders validated at publish |
| TC-NJ-009 | NFR-PERF-05 | P2 | L6 | Staging | 500 events | Measure | p95 event→provider call ≤ 2 min |

## 2. Scheduler jobs

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NJ-010 | NFR-REL-03 (all jobs) | P1 | L2 | Table-driven over J01–J19, J22, J23 with fixtures | Run each job twice at same clock | Run | Second run: no state change, no duplicate notification/event |
| TC-NJ-011 | NFR-REL-03, ShedLock | P1 | L2 | Two app instances | Trigger same job simultaneously | Run | One executes (ShedLock); result as single run |
| TC-NJ-012 | NFR-REL-03 | P1 | L2 | Batch of 500 rows | Kill job after 200 rows (exception) | Run; rerun | Processed rows committed per batch; rerun completes the rest; no duplicates (`SKIP LOCKED`) |
| TC-NJ-013 | J01, BR-SCH-004 | P1 | L2 | Holds expiring at T | Run at T−1 s and T+1 s | Run | Only past-due holds expire |
| TC-NJ-014 | J04, FR-NOT-002, BR-VAC-007 | P1 | L2 | Dose due D; offsets 7 d and 1 d | Advance clock to D−7, D−1 in branch TZ | Run J05/J04 | Two reminders, each once, at branch local time; none after dose `SATISFIED` |
| TC-NJ-015 | J05, BR-DAT-008 | P1 | L2 | Branch TZ +07:00 | Run at 00:30 local (17:30Z previous day) | Run | Status computed for the **local** business date |
| TC-NJ-016 | J08, FR-INV-011 | P2 | L2 | Item below reorder level; batch expiring in configured days | Run | Run | One alert per item/batch per day |
| TC-NJ-017 | J09, NFR-DI-03 | P1 | L2 | Seeded anomaly: ledger ≠ balance; allocation > invoice; `PENDING` payment 25 h | Run | Run | Each anomaly reported once; ops alert |
| TC-NJ-018 | J15, BR-SEC-005 | P1 | L2 | Grant expired | Run | Run | Grant ended; tenant notified |
| TC-NJ-019 | J16, BR-PET-003 | P2 | L2 | Expired delegation and invitation | Run | Run | `EXPIRED`; access gone |
| TC-NJ-020 | J22, BR-ORG-002 | P1 | L2 | Qualification expires today | Run | Run | Expiry alert; gated acts by that vet → `QUALIFICATION_REQUIRED` |
| TC-NJ-022 | J13 | P3 | L2 | Old idempotency, OTP, refresh tokens, delivery attempts | Run | Run | Purged per retention; recent rows kept |
| TC-NJ-023 | NFR-OBS-02 | P2 | L2 | Job lag > threshold | Stall J11 | Metric | `job_lag_seconds` exceeds threshold; alert rule fires |

## 3. Outbox and failure recovery

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NJ-030 | NFR-REL-02 | P1 | L2 | Event committed; listener throws | Commit | Inspect registry | Publication incomplete; J12 resubmits after 2 min; listener succeeds once |
| TC-NJ-031 | NFR-REL-02 | P1 | L2 | Event committed | Kill app before listener runs; restart | Restart | Incomplete publication resubmitted on start/J12; processed once (listeners idempotent by event ID) |
| TC-NJ-032 | NFR-AVL-03 | P1 | L4 | Gateway, SMS and email stubs down | Desk booking, encounter save, offline cash payment, online pay | Calls | First three succeed; online pay `503 PROVIDER_UNAVAILABLE`; messages queued and sent after recovery |
| TC-NJ-033 | NFR-INT-01, BR-FIN-015 | P3 | L2 | E-invoice adapter disabled (NEED VALIDATION) | Issue invoice | Issue | Internal invoice issued; no provider call; adapter port mock verifies contract only |
| TC-NJ-034 | Webhook resilience | P1 | L4 | DB unavailable during callback | Callback | Webhook | `5xx` to gateway (so it retries); on retry processed once |
| TC-NJ-035 | NFR-REL-01 | P1 | L6 | Staging | Restart app container during load (k6) | Chaos | No duplicated payments/stock; in-flight requests either committed or retried by key |
| TC-NJ-036 | DB failover/restart | P2 | L6 | Staging | Restart PostgreSQL | Chaos | App recovers connections within 60 s; health `DOWN` then `UP`; no data loss of committed tx |
