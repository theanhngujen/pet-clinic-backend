# 05 – Business Logic, Validation and Error Handling

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-05 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 06 Business Rules](../requirements/06-business-rules/README.md), [SRS 09 Workflows](../requirements/09-business-workflows/README.md), [SRS 11 State Machines](../requirements/11-state-machines.md), [07 Concurrency](07-transactions-concurrency.md) |

Business rules, workflows and state machines are defined in the SRS. This document defines **how** the backend executes them.

## 1. Command pipeline

Every state-changing request follows the same pipeline. Steps 4–9 run in one database transaction.

```mermaid
flowchart LR
  A["1 Filter chain:<br/>request ID, rate limit,<br/>JWT, context"] --> B["2 Bean validation<br/>(syntax)"]
  B --> C["3 Idempotency<br/>lookup"]
  C --> D["4 Begin tx;<br/>SET LOCAL app.org_id"]
  D --> E["5 Load aggregate<br/>(lock if needed)"]
  E --> F["6 Authorize<br/>(permission + object + field)"]
  F --> G["7 Domain guard +<br/>state transition"]
  G --> H["8 Persist + audit +<br/>publish events"]
  H --> I["9 Store idempotent<br/>response; commit"]
  I --> J["10 After commit:<br/>event delivery"]
```

- Authorization happens **after** loading the target, because object-level checks need its `org_id`, `branch_id` and owner (BR-SEC-001, BR-SEC-012). A failure returns `404` for cross-tenant targets and `403` for in-tenant targets the caller may know about.
- External provider calls never run inside steps 4–9 ([07 §2](07-transactions-concurrency.md#2-transaction-boundaries)).

## 2. Application service conventions

| Convention | Rule |
|---|---|
| One use case = one method | `AppointmentCommands.cancel(CancelAppointment cmd)`; named after the SRS event |
| Command objects | Immutable records with validated fields and the `RequestContext` |
| Aggregates | Encapsulate invariants and transitions; never expose setters for `status` |
| Policies | Tenant policies are read from the **snapshot** stored on the record, not from current config (BR-ORG-003) |
| Clock | All time comes from an injected `Clock`; business dates use the branch `ZoneId` (BR-DAT-008) |
| Queries | Separate read services; may use SQL projections; always tenant-filtered |
| Tests | Each MUST rule has ≥ 1 test tagged with its BR ID (`@Tag("BR-SCH-001")`), reported in CI (NFR-MNT-03) |

## 3. Validation layers

| Layer | What | Failure |
|---|---|---|
| Contract | Types, formats, required fields, enum values, sizes (from OpenAPI) | 400 `VALIDATION_FAILED` with `errors[]` |
| Bean validation | Cross-field syntax (e.g. `dateTo ≥ dateFrom`), phone format, max list sizes | 400 |
| Reference checks | Referenced IDs exist and are visible in the caller's scope | 404 / 422 `REFERENCE_INVALID` |
| Domain guards | State transition allowed; SM guard conditions; business rules | 409 `INVALID_STATE_TRANSITION` / 422 `RULE_VIOLATION` with `ruleId` |
| Concurrency | `If-Match` version; capacity under lock; uniqueness constraints | 412 / 409 |
| Mass assignment | Only allow-listed fields are mapped from DTOs; server-owned fields (`status`, `orgId`, amounts, prices) are never accepted from clients | THR-05, NFR-SEC-08 |

Server-computed values that clients may never supply: prices and totals (BR-DAT-003), payment amounts (NFR-SEC-08), statuses, tenant and actor IDs, version numbers, document numbers.

## 4. State machine implementation

A shared `StateMachine<S, E>` type holds a declarative transition table: `(from, event) → to, guard, requiredPermission`. Each aggregate declares its table from the SRS table; any pair not declared is rejected (SRS 11 conventions). Transitions append a history row where the SRS asks for history.

| SM | Aggregate (module) | Status column | Timer-driven events (job) |
|---|---|---|---|
| SM-01 Appointment | `booking.appointment` | `status` | hold expired (J01), manual-confirm deadline (J06) |
| SM-02 AppointmentItem | `booking.appointment_item` | `status` | – |
| SM-03 ServiceOrder | `booking.service_order` | `status` | – |
| SM-04 ServiceOrderItem | `booking.service_order_item` | `status` | – |
| SM-05 VaccinationPlan / PlannedDose | `vaccination.*` | `status` | time passes (J05) |
| SM-06 Encounter | `medical.encounter` | `status` | – |
| SM-07 Prescription | `rx.prescription` | `status` | validity ends (J07) |
| SM-08..10 Lab order, sample, result | `lab.*` (R2) | `status` | – |
| SM-11 GroomingRecord | `grooming.grooming_record` (R2) | `status` | – |
| SM-12 / SM-13 Boarding | `boarding.*` (R2) | `status` | hold expired (J01), overdue pick-up (J21) |
| SM-14 ResourceReservation | `res.resource_reservation` | `status` | expire (J01) |
| SM-15 Kennel | `res.resource` (`KENNEL`) (R2) | `status` + housekeeping | – |
| SM-16 SurgeryCase | `surgery.surgery_case` (R3) | `status` | – |
| SM-17 Quotation | `billing.quotation` | `status` | validity ends (J07) |
| SM-18 Invoice | `billing.invoice` | `status` (recomputed from allocations and adjustments) | – |
| SM-19 Payment | `billing.payment` | `status` | expiry and polling (J02, J03) |
| SM-20 Refund | `billing.refund` | `status` | – |
| SM-21 Consent | `medical.consent_record` | `status` | – |

Cross-aggregate transitions (e.g. `PaymentCaptured` → Appointment `CONFIRMED`) are applied by event handlers in a new transaction with their own guards. If the guard fails (hold expired), the compensating rule runs (BR-FIN-008).

## 5. Key algorithms

### 5.1 Availability (FR-APT-002, NFR-PERF-01)

1. Load the branch offerings, durations by pet size/species, buffers, prerequisites and sequencing flags (BR-SCH-008).
2. Build the candidate window: opening hours ∩ not closed ∩ `[now + min_lead_time, now + max_advance]` (BR-SCH-003), in the branch time zone.
3. For each service, intersect rostered shifts of capable employees (FR-STF-006) minus unavailability and existing assignments (BR-SCH-002, BR-SCH-013).
4. For each required resource type, compute free capacity from active reservations; expired holds are ignored even before cleanup (BR-SCH-004).
5. Search start times on a 5-minute grid (configurable) with a bounded depth-first search over the service order, respecting sequential/parallel flags and the pet's other appointments (BR-SCH-009).
6. Return up to N candidates per day with item-level plans, estimate and deposit, each wrapped in a signed `planToken` (HMAC, 10 min) so the client cannot alter the plan.

Performance: one SQL round trip per data set (offerings, shifts, assignments, reservations) for the date range; computation in memory. No locks are taken. Correctness is re-checked under lock at creation.

### 5.2 Booking and holds (FR-APT-003/004)

- Verify the `planToken`, then call `CapacityService.hold(requests)`: lock the needed resource rows and employee rows in sorted ID order, re-check capacity and overlap, insert `HELD` reservations with `hold_until = now + policy.hold_minutes` ([07 §3](07-transactions-concurrency.md#3-concurrency-control)).
- Initial status from the policy snapshot: deposit required → `PENDING_PAYMENT` with a `DepositRequirement`; manual confirmation → `REQUESTED`; else `CONFIRMED` with reservations confirmed (SM-01, BR-SCH-005).
- Surgery offerings are never bookable in owner context (DEC-14).

### 5.3 Pricing and snapshots (FR-SVC-008, BR-FIN-012, BR-DAT-003)

- `PriceEngine.price(offering, pet, at)` selects the branch price list (falling back to the org default), the version effective at `at`, applies the model (fixed, weight tier with the latest valid weight per BR-PET-007, size tier, per night) and surcharges.
- Estimates store the version IDs used. At check-in the price is recomputed at the service time; if the total or any line increases by more than the policy threshold (default 10%), the response carries `PRICE_VARIANCE` that must be acknowledged, unless the branch honours the booking estimate.
- A charge line copies unit price, basis, version, discount and tax category. Rounding: integer VND, half-up, per line; invoice totals are sums of rounded lines (NFR-DI-02).

### 5.4 Deposit outcome (BR-FIN-007, BR-SCH-006)

| Trigger | Initiator | Within free window | Outcome |
|---|---|---|---|
| Cancel | Owner | Yes | Refund (auto-approved) |
| Cancel | Owner | No | Default fee 50% of deposit, per snapshot |
| Cancel / reject / postpone | Clinic | Any | Full refund or carry-over (owner's choice) |
| No-show (staff-confirmed) | – | – | Default 100% forfeiture per snapshot |
| Completion | – | – | Allocate to the invoice. On partial service, refund or carry the surplus by customer choice (Q29). |

Refunds created by policy are `APPROVED` automatically up to the deposit amount (BR-FIN-006).

### 5.5 Stock issue (BR-INV-001..006, NFR-DI-01)

`StockIssuer.issue(sourceLine, item, qty, unit, batch?)` within the caller's transaction:

1. Claim the command idempotency key and lock the source record. If the same request has already succeeded, return its recorded result before selecting lots or changing balances. Reject a reused key with different input.
2. Convert to base units (BR-INV-006). Allocate available, unexpired stock in FEFO order, splitting the quantity across lots if necessary. Require a reason for a permitted FEFO override (BR-INV-004, BR-INV-005). Each allocation has its own stable source line ID.
3. Lock affected balances in deterministic warehouse, item and batch order. Recheck eligibility and quantity under lock. If any allocation fails, roll back the entire command (BR-INV-001).
4. For each batch line, insert the ISSUE with its unique source key and decrement its balance in the same transaction as the source record and associated charge. A duplicate cannot commit a second deduction. Persist the command result with the transaction (BR-INV-002).

### 5.6 Vaccination due status (BR-VAC-007)

`status = SATISFIED` if a verified (or policy-accepted) matching record exists; else `OVERDUE` if `today > due_on + grace_days`; `DUE` if `today ≥ due_on − due_window_days`; else `UPCOMING`. `today` is the branch-local date. J05 recomputes daily per branch and schedules reminders through `reminder_schedule`.

### 5.7 Encounter finalize and addendum (BR-MED-001..003, DEC-10)

- Finalize: check the attending vet holds a valid qualification (`QualifiedStaffQuery`), mandatory sections present, `If-Match` matches; copy the draft into `encounter_version` v1, clear the draft, publish `EncounterFinalized`.
- Addendum: new `encounter_version` (n+1) with reason; status `AMENDED`; earlier versions stay readable; recipients of shared records are notified (E-04).

### 5.8 Refund approval routing (BR-FIN-006, BR-SEC-011)

`amount ≤ deposit and policy-driven` → auto-approve. Otherwise: ≤ `refund_threshold_branch` → approved without a manager (requester recorded); > `refund_threshold_branch` and ≤ `refund_threshold_org` → Branch Manager; > `refund_threshold_org` → Organization Owner. The approver must differ from the requester (DB check) and must not be the customer (BR-SEC-009).

### 5.9 Late payment and intent expiry (BR-FIN-008, SRS 08 §5 P4–P5)

The SRS has two gaps here (readiness issues SRS-G1 and SRS-G2): SM-01 makes `EXPIRED` terminal while BR-FIN-008 asks to "re-hold and confirm", and SM-19 makes payment `EXPIRED` terminal while a gateway can still report success later. The design closes both **without new transitions**:

| Case | Handling |
|---|---|
| Intent past `intent_expires_at` (J03) | Query the gateway first. Paid → apply as a normal capture. Not paid → cancel the intent at the provider where supported, then `PENDING → EXPIRED`. Unknown (provider down) → stay `PENDING`, retry. |
| Capture while the appointment is already `EXPIRED` | Payment `CAPTURED` normally; the allocation goes to customer credit. `booking` then tries to re-hold the **same slot** as a **new appointment** linked by `rebooked_from_id` (the expired one stays terminal). Free → new appointment `CONFIRMED`, credit allocated to its deposit requirement. Taken → owner is offered alternatives for up to 24 hours (immediate refund on request); no choice → auto refund (policy-driven, auto-approved). Never over capacity. |
| Success callback for a payment already `EXPIRED` (provider confirmed unpaid, then paid anyway) | Not applied to the expired row. Stored as `gateway_event.outcome = ORPHAN_CAPTURE`, a platform alert and a reconciliation item; staff refund or record it manually. Expected to be very rare because of the query-before-expire rule. |

Column added: `booking.appointment.rebooked_from_id` (nullable, self-reference).

### 5.10 Explicit enforcement of other R1 rules

| Rule | Enforcement |
|---|---|
| BR-FIN-001 | Billing never calls clinical/booking write APIs; voids, credits and refunds touch only `billing` tables. No clinical guard reads payment status, except a policy-configured deposit gate. |
| BR-SCH-011 | Walk-ins (`POST /service-orders`) reserve through the same `CapacityService` as bookings; urgency only changes `queue_priority`. A manager emergency override (`emergencyOverrideReason`) is the only over-capacity path and is audited. |
| BR-INV-003 | `StockIssuer` is only called from administration/dispense/procedure/consumption commands; booking and quotation code paths create `stock_reservation` only. |
| BR-INV-007 | Cancel, abort, refund and invoice void never write `stock_transaction`; only `POST /stock-returns` (and R2 `/dispenses/{id}/returns`) creates `RETURN`. |
| BR-MED-003 | Job J23 raises `EncounterDraftOverdue` for drafts older than the org's `finalize_within`; `POST /employees/{id}/offboard` returns 422 `RULE_VIOLATION` while the employee still owns drafts. |
| BR-VAC-004 | Dose satisfaction and boarding prerequisite checks accept `UNVERIFIED` records only when the org policy flag for that purpose is on; owner-entered records are returned in a separate list. |
| BR-VAC-006 | Batch `recall` (FR-INV-012) sets `RECALLED` (blocks issue in every warehouse of the org), and in the same transaction creates one `follow_up` per affected pet from `vaccination_record.batch_id`; each follow-up closes only with a vet decision. |
| BR-RX-004 (SHOULD, NEED VALIDATION) | `rx_only` items: charge lines of source `RETAIL` are rejected; issue is allowed only from an issued prescription line of the same organization. |

R2/R3 rules (LAB, SUR, GRM, HTL) are enforced inside their module aggregates; their detailed design is due before those releases (see readiness report).

## 6. Sequence diagrams

### 6.1 Book with deposit and online payment (FR-APT-003, FR-PAY-006/007, BR-FIN-008)

```mermaid
sequenceDiagram
  autonumber
  participant FE as Owner portal
  participant API as booking/billing
  participant DB as PostgreSQL
  participant GW as Payment gateway
  FE->>API: POST /me/availability-queries
  API-->>FE: candidates + planToken
  FE->>API: POST /me/appointments (Idempotency-Key, planToken)
  API->>DB: lock resources, re-check, insert HELD reservations, appointment PENDING_PAYMENT, deposit requirement
  API-->>FE: 201 appointment (holdUntil)
  FE->>API: POST /me/payment-intents (deposit requirement)
  API->>DB: insert payment PENDING (server amount)
  API->>GW: create intent (outside tx)
  API-->>FE: redirectUrl
  FE->>GW: user pays
  GW->>API: POST /webhooks/payments/{provider}/{key}
  API->>DB: store gateway_event, verify signature, amount, currency, dedupe txn ID
  API->>DB: payment CAPTURED + allocation, publish PaymentCaptured (one tx)
  API-->>GW: ack
  API->>DB: [after commit] appointment CONFIRMED if hold valid, else re-hold or refund (BR-FIN-008)
  FE->>API: GET /payment-intents/{id} (poll)
  API-->>FE: CAPTURED
```

### 6.2 Check-in to service order (FR-APT-009)

```mermaid
sequenceDiagram
  autonumber
  participant RC as Receptionist console
  participant BK as booking
  participant CAT as catalog.PriceEngine
  participant BL as billing.ChargeLines
  participant DB as PostgreSQL
  RC->>BK: POST /appointments/{id}/check-in (Idempotency-Key)
  BK->>DB: lock appointment, guard CONFIRMED and same day
  BK->>CAT: price items at service time
  alt variance > threshold and not acknowledged
    BK-->>RC: 422 PRICE_VARIANCE_ACK_REQUIRED (BR-FIN-012)
  else ok
    BK->>DB: create service_order OPEN + items PLANNED→WAITING, items CONVERTED
    BK->>BL: create charge lines (snapshots)
    BK->>DB: audit + ServiceOrderCheckedIn event
    BK-->>RC: 201 service order
  end
```

### 6.3 Vaccine administration (FR-VAC-005, NFR-DI-01)

```mermaid
sequenceDiagram
  autonumber
  participant VET as Clinical workspace
  participant VAC as vaccination
  participant INV as inventory.StockIssuer
  participant BL as billing.ChargeLines
  participant DB as PostgreSQL
  VET->>VAC: POST /service-order-items/{id}/vaccinations (Idempotency-Key)
  VAC->>DB: begin tx, load item, screening decision
  VAC->>VAC: guard ELIGIBLE same visit (BR-VAC-002), batch valid (BR-VAC-001)
  VAC->>INV: issue(source=VACCINATION_RECORD line, batch)
  INV->>DB: conditional balance update + ledger insert (unique source key)
  VAC->>BL: create charge line (same source key)
  VAC->>DB: insert vaccination_record, planned dose SATISFIED, audit, VaccineAdministered
  DB-->>VAC: commit (all or nothing)
  VAC-->>VET: 201 record + next due dates
```

### 6.4 Refund with approval (FR-PAY-010)

```mermaid
sequenceDiagram
  autonumber
  participant CS as Cashier
  participant MG as Branch Manager
  participant BL as billing
  participant GW as Payment gateway
  CS->>BL: POST /refunds (Idempotency-Key)
  BL->>BL: refundable = captured − refunded (BR-FIN-005), route approval
  BL-->>CS: 201 PENDING_APPROVAL
  MG->>BL: POST /refunds/{id}/approve (step-up)
  BL->>BL: approver ≠ requester (BR-SEC-011)
  BL-->>MG: APPROVED
  BL->>GW: refund(idempotency key) [async worker, outside tx]
  GW-->>BL: result / later callback
  BL->>BL: COMPLETED, payment PARTIALLY_REFUNDED/REFUNDED, RefundCompleted
```

Authentication sequences are in [06 §2](06-security.md#2-authentication).

## 7. Error handling

### 7.1 Exception mapping

| Exception (shared kernel) | HTTP | Logged as |
|---|---|---|
| `ValidationException` | 400 | INFO |
| `UnauthenticatedException` | 401 | INFO (security event on repeated failure) |
| `ForbiddenException` / `StepUpRequiredException` | 403 | WARN + audit |
| `NotFoundException` (incl. cross-tenant) | 404 | INFO; cross-tenant → security event (BR-SEC-001) |
| `ConflictException` (state, capacity, duplicate) | 409 | INFO |
| `StaleVersionException` / `VersionRequiredException` | 412 / 428 | INFO |
| `RuleViolationException(ruleId)` | 422 | INFO |
| `RateLimitedException` | 429 | WARN |
| `ProviderUnavailableException` | 503 | WARN + metric |
| Anything else | 500 `INTERNAL_ERROR` (no details) | ERROR with stack trace and request ID |

A global `@RestControllerAdvice` renders problem details; `title`/`detail` come from message bundles in `vi-VN` and `en-US` (NFR-LOC-01).

### 7.2 Error code catalogue (stable)

| Code | HTTP | Rule / requirement |
|---|---|---|
| `VALIDATION_FAILED` | 400 | Contract |
| `METHOD_NOT_ALLOWED`, `NOT_ACCEPTABLE`, `PAYLOAD_TOO_LARGE`, `UNSUPPORTED_MEDIA_TYPE` | 405, 406, 413, 415 | SDS 04 conventions (framework-level; added PHS-02) |
| `TOKEN_EXPIRED`, `TOKEN_INVALID`, `SESSION_REVOKED` | 401 | NFR-SEC-12, BR-SEC-006 |
| `INVALID_CREDENTIALS`, `ACCOUNT_LOCKED` | 401 | FR-AUTH-003 |
| `OTP_INVALID`, `OTP_EXPIRED`, `OTP_ATTEMPTS_EXCEEDED` | 422 | NFR-SEC-06 |
| `FORBIDDEN` | 403 | BR-SEC-002..004 |
| `STEP_UP_REQUIRED`, `TWO_FACTOR_ENROLMENT_REQUIRED` | 403 | BR-SEC-010 |
| `TENANT_SUSPENDED_READ_ONLY` | 403 | BR-ORG-005 |
| `NOT_FOUND` | 404 | BR-SEC-001 |
| `INVALID_STATE_TRANSITION` | 409 | SRS 11 |
| `CAPACITY_UNAVAILABLE` | 409 | BR-SCH-001, BR-HTL-001 |
| `STAFF_UNAVAILABLE` | 409 | BR-SCH-002, BR-SCH-013 |
| `PET_SCHEDULE_CONFLICT` | 409 | BR-SCH-009 |
| `HOLD_EXPIRED` | 409 | BR-SCH-004 |
| `DUPLICATE` (verified phone, microchip, gateway txn) | 409 | BR-DAT-012, BR-PET-004 |
| `IDEMPOTENCY_IN_PROGRESS` | 409 | BR-DAT-007 |
| `VERSION_STALE` / `VERSION_REQUIRED` | 412 / 428 | BR-DAT-006 |
| `IDEMPOTENCY_KEY_REUSED` | 422 | BR-DAT-007 |
| `RULE_VIOLATION` (generic, with `ruleId`) | 422 | Any BR |
| `OUTSIDE_BOOKABLE_WINDOW` | 422 | BR-SCH-003 |
| `RESCHEDULE_LIMIT_REACHED` | 422 | BR-SCH-010 |
| `PREREQUISITE_NOT_MET` | 422 | BR-SCH-008, BR-VAC-002 |
| `QUALIFICATION_REQUIRED` | 422 | BR-MED-001, BR-ORG-002 |
| `RECORD_IMMUTABLE` | 422 | BR-DAT-001, BR-RX-001, BR-FIN-002 |
| `ALLERGY_ACK_REQUIRED` | 422 | BR-MED-006 |
| `OWNER_APPROVAL_REQUIRED` | 422 | BR-MED-008, BR-GRM-002 |
| `PRICE_VARIANCE_ACK_REQUIRED` | 422 | BR-FIN-012 |
| `STOCK_INSUFFICIENT`, `BATCH_NOT_ISSUABLE`, `FEFO_OVERRIDE_REASON_REQUIRED` | 422 | BR-INV-001, BR-INV-005, BR-INV-004 |
| `DISPENSE_EXCEEDS_PRESCRIBED`, `PRESCRIPTION_EXPIRED` | 422 | BR-RX-002, BR-RX-005 |
| `ALLOCATION_EXCEEDS_DUE`, `REFUND_EXCEEDS_CAPTURED` | 422 | BR-FIN-004, BR-FIN-005 |
| `SAME_PERSON_APPROVAL`, `CONFLICT_OF_INTEREST` | 422 | BR-SEC-011, BR-SEC-009 |
| `DISCOUNT_LIMIT_EXCEEDED` | 422 | BR-FIN-016 |
| `QUOTATION_EXPIRED` | 422 | BR-FIN-010 |
| `CASH_SHIFT_REQUIRED` | 422 | BR-FIN-014 |
| `PET_DECEASED` | 422 | BR-MED-007 |
| `FILE_TYPE_NOT_ALLOWED`, `FILE_TOO_LARGE`, `FILE_INFECTED` | 422 | NFR-SEC-07 |
| `RATE_LIMITED` | 429 | NFR-SEC-06 |
| `PROVIDER_UNAVAILABLE` | 503 | NFR-AVL-03 |

New codes are additive; existing codes never change meaning (contract stability, ADR-018).

## Approved backend decisions

### Q36

**Online payment and late capture.** R1 includes cash, confirmed bank transfer and one online gateway through PaymentGatewayPort. For a verified late capture, recheck the same slot. If free, confirm a new linked appointment. Otherwise offer alternatives for up to 24 hours, refund on request or automatically at expiry. A success reported against an already EXPIRED payment goes to reconciliation and staff alert.
