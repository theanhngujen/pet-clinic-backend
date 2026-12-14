# 08 – Notifications, Scheduling and Background Jobs

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-08 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS NOT FRs](../requirements/05-functional-requirements/notification-communication.md), [SRS 08 §6](../requirements/08-external-interface-requirements.md#6-notification-integration--detailed-requirements), [07 §5 Outbox](07-transactions-concurrency.md#5-transactional-outbox) |

## 1. Notification pipeline

```mermaid
flowchart LR
  EV["Domain event (outbox)"] --> PL["NotificationPlanner<br/>(per event code)"]
  RS["reminder_schedule<br/>(J04)"] --> PL
  PL -->|"resolve recipients,<br/>channels (N1), template"| NQ[("notify.notification<br/>QUEUED")]
  NQ --> DP["Dispatcher (J11)<br/>SKIP LOCKED batches"]
  DP --> AD{"Channel adapter"}
  AD --> INAPP["IN_APP (DB only)"]
  AD --> EM["Email provider"]
  AD --> SMS["SMS provider"]
  AD --> ZL["Zalo ZNS (R2)"]
  EM & SMS & ZL --> WH["Delivery webhooks"] --> DA[("delivery_attempt")]
  DP -->|"final failure on critical"| FB["Fallback channel (N2)<br/>then staff 'call owner' alert"]
```

| Step | Design | Requirement |
|---|---|---|
| Trigger | Outbox event or due `reminder_schedule` row | FR-NOT-001, FR-NOT-002 |
| Idempotent fan-out | Unique `(event_id, recipient_user_id, channel)` | BR-DAT-007 |
| Channel selection | recipient preference ∩ channels allowed for the category ∩ channels the org configured; DEC-12: R1 = in-app + email, SMS only for critical categories | N1, DEC-12 |
| Consent | Marketing requires a valid `MARKETING` consent for the org and channel; withdrawal stops immediately | FR-NOT-004, BR-DAT-010 |
| Quiet hours | Reminders and marketing deferred to the end of quiet hours (recipient's, else branch's); critical messages ignore quiet hours | N4 |
| Content | Versioned templates per event, channel and locale; variables are non-clinical (pet name, branch, time, deep link); CI lint rejects clinical placeholders | N3, NFR-PRV-06 |
| Tenant status | Suspended organizations: only service-critical messages (BR-ORG-005); deceased pets: reminders cancelled (BR-MED-007) | – |
| Timeliness | Dispatcher runs every 10 s; p95 event → provider ≤ 2 min | NFR-PERF-05 |
| Provider down | Messages stay `QUEUED` with back-off; core operations unaffected | NFR-AVL-03 |
| Retention | `delivery_attempt` purged after 90 days (J13) | N5 |
| In-app | `IN_APP` notifications are rows read by `GET /me/notifications` (polling) | FR-NOT-006, ADR-011 |
| Staff alerts | Stored in `staff_alert` with acknowledgement; delivered in-app to the branch roles listed per alert type | FR-NOT-007 |

### 1.1 Event → notification matrix (R1)

| Event | Recipient | Category | Critical |
|---|---|---|---|
| Appointment created / confirmed / rescheduled | Owner (booker) | BOOKING | No |
| Appointment rejected / cancelled by clinic / expired | Owner | BOOKING | **Yes** |
| Appointment reminder (T-24 h, T-2 h, PROPOSED) | Owner | REMINDER | No |
| Deposit due / payment captured / refund completed | Owner | PAYMENT | No |
| Encounter finalized (summary available) | Owner (if org enables) | RECORDS | No |
| Vaccine dose due / overdue, follow-up due | Owner | REMINDER | No |
| Batch recall affecting the pet | Owner | SAFETY | **Yes** |
| Refund approval requested, overrun, low stock, expiry, reassignment needed, critical lab value (R2) | Staff roles | ALERT | Per type |
| Break-glass granted | Organization Owner | SECURITY | **Yes** |

### 1.2 Notification states

```mermaid
stateDiagram-v2
  [*] --> QUEUED: planned
  QUEUED --> SENT: provider accepted
  QUEUED --> QUEUED: transient error (back-off 1, 5, 15, 60 min)
  QUEUED --> FAILED: attempts ≥ 5 or permanent error
  QUEUED --> CANCELLED: subject cancelled / consent withdrawn / pet deceased
  SENT --> DELIVERED: delivery webhook
  SENT --> FAILED: bounce / undeliverable
  FAILED --> [*]: critical → fallback notification created, then staff call-list alert
  DELIVERED --> [*]
  CANCELLED --> [*]
```

## 2. Scheduler design

| Concern | Design | Requirement |
|---|---|---|
| Engine | Spring `@Scheduled` with ShedLock (JDBC) → one active runner per job across instances | ADR-008 |
| Idempotency | Every job selects by state guard (`… WHERE status = 'HELD' AND hold_until < now()`), processes in batches of ≤ 500 with `FOR UPDATE SKIP LOCKED`, commits per batch | NFR-REL-03 |
| Branch-local schedules | Daily jobs run hourly and process only branches whose local time passed the target and that have no `job_run_marker (job, branch, local_date)` yet | BR-DAT-008, NFR-REL-03 |
| Resume after failure | Per-batch commits + markers mean a restarted job continues where it stopped | NFR-REL-03 |
| Tenant context | Jobs use the `phsms_jobs` role and set `app.org_id` per tenant batch | [06 §4](06-security.md#4-tenant-isolation) |
| Observability | Metrics per job: last success, duration, processed count, lag; alert when lag > 2× interval | NFR-OBS-02 |
| Free-tier note | Requires an always-on process; PaaS free tiers that sleep are unsuitable for production jobs ([09 §3](09-nfr-deployment-ops.md#3-deployment)) | ADR-014 |

## 3. Job catalogue

| ID | Job | Schedule | Action | Requirement |
|---|---|---|---|---|
| J01 | Hold expiry | 1 min | `HELD` reservations past `hold_until` → `EXPIRED`; appointments `PENDING_PAYMENT` → `EXPIRED`; boarding `PENDING_DEPOSIT` → `EXPIRED` | BR-SCH-004, SM-01, SM-12, SM-14 |
| J02 | Payment status polling | 5 min | `PENDING` payments with no callback after 15 min → query the gateway | SRS 08 §5 P4 |
| J03 | Payment intent expiry | 5 min | Query the gateway before expiring; unpaid → `EXPIRED`, paid → capture, unknown → retry ([05 §5.9](05-business-logic.md#59-late-payment-and-intent-expiry-br-fin-008-srs-08-5-p4p5)) | SM-19, BR-FIN-008 |
| J04 | Reminder dispatch | 1 min | Due `reminder_schedule` rows → notifications | FR-NOT-002 |
| J05 | Vaccination due status | Daily 00:30 branch time | Recompute `planned_dose` status; (re)schedule reminders | FR-VAC-007, BR-VAC-007 |
| J06 | Manual-confirm deadline | 5 min | `REQUESTED` past the policy deadline → `REJECTED` + refund | SM-01, BR-FIN-007 |
| J07 | Document expiry | Hourly | Quotations → `EXPIRED`; prescriptions past validity → `EXPIRED` | SM-17, SM-07 |
| J08 | Stock alerts | Daily 06:00 branch time | Low stock, near-expiry, expired batches → staff alerts | FR-INV-011 |
| J09 | Integrity check | Daily 02:00 | [07 §6](07-transactions-concurrency.md#6-consistency-checks-nfr-di-03) | NFR-DI-03 |
| J10 | Audit sealing | 1 min | Hash-chain new audit rows; daily head export | NFR-AUD-01 |
| J11 | Notification dispatcher | 10 s | Send due `QUEUED` notifications | NFR-PERF-05 |
| J12 | Outbox resubmission | 5 min | Resubmit incomplete event publications older than 2 min | NFR-REL-02 |
| J13 | Technical purge | Daily 03:00 | Each owner module purges its own tables (Q12): identity drops OTP challenges, second-factor login challenges and refresh tokens > 1 day past expiry (their session row is kept for audit) through `iam.purge_expired`; later slices add idempotency records > 24 h, delivery attempts > 90 days, completed publications > 7 days, expired export files | N5 |
| J14 | Report export worker | 30 s | Run queued `report_export` jobs; store file; notify | NFR-PERF-03, FR-RPT-007 |
| J15 | Break-glass expiry | 1 min | End expired grants; notify tenant | BR-SEC-005 |
| J16 | Delegation and invitation expiry | Hourly | Caregiver delegations, ownership transfers, invitations → `EXPIRED` | BR-PET-003 |
| J17 | DSR deadline tracker | Daily | Alert platform staff on approaching deadlines | NFR-PRV-03 |
| J18 | No-show candidates | 5 min | Surface `CONFIRMED` appointments past start + grace to reception (no automatic status change) | BR-SCH-007 |
| J19 | Overrun detection | 1 min | Items in progress past planned end → `OverrunDetected`, flag downstream reservations | FR-APT-015, BR-SCH-012 |
| J20 | Settlement import (R2) | Daily | Import gateway settlement; match by transaction ID | FR-PAY-013 |
| J21 | Boarding overdue pick-up (R2) | Hourly | Escalation steps per boarding policy | FR-HTL-013, BR-HTL-009 |
| J22 | Qualification expiry | Daily | Expiring qualifications → alerts; expired ones block the gated clinical acts and service enablement | BR-ORG-002, BR-MED-001 |
| J23 | Overdue encounter drafts | Hourly | Drafts older than `finalize_within` → `EncounterDraftOverdue` alert to author and Branch Manager | BR-MED-003 |

## 4. Other asynchronous work

| Work | Mechanism | Requirement |
|---|---|---|
| Gateway intent creation and refunds | Event handler after commit; retries with back-off; idempotency key per call | P1, P6 |
| Malware scan | Event `FileUploaded` → ClamAV scan → status update | NFR-SEC-07 |
| PDF generation (booklet, receipts, reports) | Synchronous for single documents (< 1 s); async export for bulk | UI-06 |
| Live status for UIs | Polling with ETag at ≤ 5 s (no WebSocket/SSE in R1) | NFR-PERF-04, ADR-011 |

## Approved backend decisions

### Q39

**Job execution.** Run Spring scheduled jobs with ShedLock in PostgreSQL in the pilot application. Make batches idempotent and drain eligible backlog after restart. Sweep holds each minute, poll gateways and recover outbox work every five minutes, dispatch notifications every ten seconds. Check vaccine due dates, stock expiry, balances and integrity daily. A worker profile can split execution later.
