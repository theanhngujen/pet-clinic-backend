# Service Workflows (WF-01, WF-02, WF-14)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-SVC |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [APT FRs](../05-functional-requirements/appointment-service-order.md), [Scheduling Rules](../06-business-rules/scheduling-business-rules.md), [SM-01..SM-04](../11-state-machines.md) |

## WF-01 Overall service journey

```mermaid
flowchart TD
  A[Owner discovers branch / staff takes call] --> B{Booked or walk-in?}
  B -- Booked --> C[WF-02 Multi-service booking]
  B -- Walk-in --> W[Register walk-in FR-APT-008]
  C --> D[Reminder FR-NOT-002]
  D --> E{Arrives?}
  E -- No --> NS[No-show FR-APT-014]
  E -- Yes --> F[Check-in FR-APT-009 -> ServiceOrder OPEN]
  W --> F
  F --> G[Queue FR-APT-010]
  G --> H[Perform items: MED / VAC / GRM / LAB ...]
  H --> I{Unplanned need?}
  I -- Yes --> J[Add item + owner approval FR-APT-012]
  J --> H
  I -- No --> K[All items terminal -> ServiceOrder COMPLETED FR-APT-016]
  K --> L[Invoice FR-PAY-003]
  L --> M[Payment FR-PAY-005 / FR-PAY-006]
  K --> N[Handover FR-GRM-008 / summary]
  M --> O[Receipt FR-PAY-014]
  N --> P[Follow-up / reminders FR-MED-007, FR-VAC-007]
```

- **Main flow:** book → remind → check in → queue → perform → complete → invoice → pay → hand over.
- **Alternative flows:**
  - Walk-in skips booking.
  - Payment may happen before or after handover (BR-FIN-001).
  - Boarding uses WF-07 and surgery uses WF-09; both reuse the ServiceOrder for execution and billing.
- **Exceptions:** no-show; overrun (WF-14); staff absence (WF-14); a pet that is not eligible for a booked service (WF-04).

## WF-02 Multi-service booking

```mermaid
sequenceDiagram
  actor O as Owner/Receptionist
  participant S as PHSMS
  participant R as Reservations
  participant G as Payment Gateway
  O->>S: select branch, pet, services, date
  S->>S: compute plan (hours, roster, capability, resources, sequencing) FR-APT-002
  S-->>O: candidate slots
  O->>S: choose slot
  S->>R: hold all reservations atomically FR-APT-004
  alt any hold fails
    R-->>S: conflict
    S-->>O: refreshed availability (nothing created)
  else holds OK
    S->>S: create Appointment + Items, snapshot policies FR-APT-003
    alt deposit required
      S-->>O: pay deposit within hold time
      O->>G: pay
      G-->>S: callback (idempotent) FR-PAY-007
      S->>R: confirm holds
    else manual confirmation
      S-->>O: REQUESTED, wait for staff FR-APT-005
    else auto
      S->>R: confirm
    end
    S-->>O: confirmation FR-NOT-001
  end
```

- **Main flow:** select → plan → hold → create → deposit/confirm → notify.
- **Alternative flows:**
  - Manual confirmation (staff confirms or rejects).
  - Staff books by phone (no online payment; the deposit is recorded offline).
  - Group booking (FR-APT-017).
- **Exception flows:**

| Exception | Handling | Ref |
|---|---|---|
| Two users take the last slot | Only one hold succeeds | BR-SCH-001, NFR-CON-01 |
| The hold expires before payment | Appointment EXPIRED; holds released | BR-SCH-004 |
| Payment succeeds after expiry | Re-hold or alternatives or automatic refund | BR-FIN-008 |
| Duplicate callback | Ignored | BR-FIN-003 |
| A service needs a prerequisite (vaccine after screening) | The planner orders items; the start is blocked without the prerequisite | BR-SCH-008 |
| The pet already has an overlapping appointment | Rejected | BR-SCH-009 |

## WF-14 Cross-module incident handling

```mermaid
flowchart TD
  X[Incident detected] --> T{Type}
  T -- Staff unavailable --> S1[Assignments flagged FR-STF-005] --> S2[Reassign or reschedule FR-STF-007] --> S3[Notify owners]
  T -- Equipment/room out of service --> R1[Reservations flagged FR-RES-004] --> R2[Reallocate or reschedule] --> S3
  T -- Item overrun / late arrival --> O1[Downstream conflicts listed FR-APT-015] --> O2[Staff choose delay / reassign / reschedule]
  T -- Pet health concern in grooming/boarding --> H1[Pause item / log incident FR-GRM-006, FR-HTL-008] --> H2[Notify owner] --> H3{Approval or emergency consent?}
  H3 -- Yes --> H4[Add vet exam item FR-APT-012]
  H3 -- No --> H5[Wait / refer FR-MED-008]
  T -- Stock shortage at use --> K1[Issue refused BR-INV-001] --> K2[Postpone item or substitute product by vet decision]
  T -- Branch closure --> C1[Wind-down list FR-ORG-009] --> C2[Transfer / cancel+refund]
```

Principle: the system **surfaces** incidents with options and never resolves confirmed commitments automatically (BR-SCH-012).
