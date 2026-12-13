# 02 – Domain Model, Modules and Dependencies

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-02 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 12 Domain Model](../requirements/12-conceptual-domain-model.md), [SRS 05 Modules](../requirements/05-functional-requirements/README.md), [03 Data Model](03-data-model.md) |

The conceptual model (aggregates, ownership, versioning) is defined in [SRS 12](../requirements/12-conceptual-domain-model.md) and is not repeated. This document maps it onto code modules.

## 1. Module catalogue

Java package root: `vn.phsms` (also the Maven `groupId`; OD-15 resolved 2026-12-10). Each module is a top-level package and owns one database schema.

| Module (package) | Schema | SRS modules / FRs | Owns (aggregates) | Release |
|---|---|---|---|---|
| `shared` | – | – | Value types: `Id`, `Money`, `BusinessDate`, `StateMachine`, `RequestContext`, problem types | R1 |
| `audit` | `audit` | FR-ADM-003 | AuditEvent, AuditSeal | R1 |
| `messaging` | – | EXT-02..04 adapters | Channel adapters (email, SMS, Zalo) behind `MessageChannelPort`; no business state | R1 |
| `identity` | `iam` | AUTH, FR-ADM-004 (grant evaluation) | User, Credential, Session, OtpChallenge, TotpSecret, OAuthIdentity, RoleTemplate, Permission, RoleAssignment, BreakGlassGrant, platform ConsentRecord | R1 |
| `organization` | `org` | ORG | Organization, Branch, BranchPolicy (versions), OpeningHours, Closure, MerchantAccount ref | R1 |
| `files` | `files` | FR-MED-009 (shared) | StoredFile | R1 |
| `staff` | `staff` | STF | Employee, Qualification, Shift, Unavailability, Capability | R1 |
| `resource` | `res` | RES | Resource, ResourceReservation, ResourceStatusPeriod | R1 |
| `catalog` | `catalog` | SVC | Service, BranchServiceOffering, PriceList/Version/Rule, Surcharge, Package, Promotion | R1 (packages R2, promotions R4) |
| `pet` | `pet` | PET | Customer, Pet, PetOwnership, CaregiverDelegation, PetIdentifier, PetAlert, PetMeasurement, OwnerHealthEntry, SharingConsent | R1 |
| `inventory` | `inventory` | INV | InventoryItem, Batch, Warehouse, StockTransaction, StockBalance, StockReservation, Transfer, Count, OpenVial | R1 |
| `billing` | `billing` | PAY | ChargeLine, Quotation, DepositRequirement, Invoice, Payment, Refund, CashShift, CustomerCredit | R1 |
| `booking` | `booking` | APT | Appointment, ServiceOrder, StaffAssignment | R1 |
| `medical` | `medical` | MED | Encounter (+versions), Diagnosis, TreatmentEpisode, Procedure, Referral, Triage, tenant ConsentRecord | R1 |
| `vaccination` | `vaccination` | VAC | VaccineProduct, Protocol, VaccinationPlan, PlannedDose, ScreeningDecision, VaccinationRecord | R1 |
| `prescription` | `rx` | RX | Prescription, Dispense, Administration | R1 |
| `records` | – (read only) | FR-PET-013, FR-MED-012 | Read models over clinical modules (pet timeline, clinical history) | R1 |
| `notification` | `notify` | NOT | Notification, DeliveryAttempt, Template, Preference, StaffAlert, ReminderSchedule | R1 |
| `reporting` | `reporting` | RPT | Report queries, export jobs, SQL views | R1 |
| `platform` | `platform` | ADM (except 003; 004 via `identity` API) | Tenant lifecycle, ReferenceData, DataSubjectRequest, Setting, SecurityEvent, break-glass request workflow | R1 |
| `grooming` | `grooming` | GRM | GroomingRecord, AddOnApproval, Incident | R2 |
| `boarding` | `boarding` | HTL | KennelType, BoardingReservation, BoardingStay, CareTask, CareLog, Belonging | R2 |
| `laboratory` | `lab` | LAB | LabTest catalogue, LabOrder, Sample, LabResult (+versions) | R2 |
| `experience` | `cx` | CX | Review, Complaint, Favourite, Loyalty | R2/R4 |
| `surgery` | `surgery` | SUR | SurgeryCase, SurgicalPlan (versions), Readiness, Anaesthesia/Operation/Recovery/Discharge records, AdverseEvent | R3 |
| `infra` (technical) | `infra` | – | Idempotency records, ShedLock, event publications, async jobs, document sequences | R1 |

Provider adapters live in the module that owns the use: payment and e-invoice in `billing`, Google OIDC in `identity`, maps in `organization`, object storage and malware scan in `files`. Email/SMS/Zalo adapters live in the low-level `messaging` module because both `identity` (OTP) and `notification` send messages (NFR-INT-01).

## 2. Module dependencies

Arrows mean "may call the published API of". The graph is acyclic and checked in CI. Every module may also use `api` (types generated from the contract) and `infra` (jobs pool, scheduler lock); both are technical and depend only on `shared`.

```mermaid
flowchart BT
  shared
  infra --> shared
  audit --> shared
  audit --> infra
  messaging --> shared
  identity --> audit
  identity --> messaging
  files --> audit
  organization --> identity
  organization --> files
  staff --> organization
  staff --> catalog
  resource --> organization
  catalog --> organization
  catalog --> resource
  pet --> organization
  pet --> files
  inventory --> organization
  billing --> catalog
  billing --> pet
  booking --> billing
  booking --> staff
  booking --> inventory
  medical --> booking
  vaccination --> medical
  prescription --> medical
  prescription --> inventory
  laboratory --> medical
  grooming --> booking
  boarding --> booking
  surgery --> laboratory
  surgery --> prescription
  records --> vaccination
  records --> prescription
  records --> laboratory
  records --> surgery
  records --> grooming
  records --> boarding
  notification --> records
  notification --> platform
  notification --> reporting
  reporting --> shared
  platform --> organization
  platform --> pet
  experience --> booking
```

Rules and resolved cycles:

| Rule | Detail |
|---|---|
| Transitive use | A module may use any module reachable along the arrows (e.g. `medical` → `booking` → `billing`, `inventory`). Calls against an arrow are build failures. |
| Dependency inversion | `catalog` must check BR-ORG-002 (qualified staff exists) but `staff` depends on `catalog`. `catalog` declares the port `QualifiedStaffQuery`; `staff` implements it. |
| Events, not calls | `notification`, `reporting` projections and `records` caches react to events. Listening to an event is a type dependency on its producer, so a consumer must sit **above** its producers: `notification` is at the top of the graph and no module depends on it. Producers never listen to their own consumers' events. |
| No upward listening | `billing` does not listen to `booking` events. Deposit outcomes (BR-FIN-007) are applied by `booking` calling `billing.DepositRequirements.applyOutcome(...)` inside the cancel/no-show/complete transaction; invoice drafting for a service order is invoked by `booking` through `billing.Invoices.draftFor(serviceOrderRef, chargeLines)`. |
| Orchestration across downward APIs | Role grants and revocations (FR-AUTH-009/011, FR-STF-008) are orchestrated by `staff` (validates the employee) calling `identity.RoleAssignments`. Organization registration (FR-ORG-001) publishes `OrganizationRegistered`; `staff` handles it **synchronously in the same transaction** to create the owner's Employee and ORG_OWNER grant. Break-glass grants are owned by `identity` (they change authorization); `platform` drives the request/approval workflow through `identity.BreakGlass`. |
| Reporting | `reporting` reads through SQL views in schema `reporting` granted to a read-only role. It has no compile-time dependency on other modules. |
| Atomic cross-module writes | Only through these published APIs, inside the caller's transaction: `inventory.StockIssuer`, `inventory.StockReservations`, `billing.ChargeLines`, `billing.DepositRequirements`, `resource.CapacityService`, `audit.AuditWriter` (NFR-DI-01, BR-DAT-002). |

## 3. Published module APIs (ports)

| Port | Owner | Used by | Purpose | Key rules |
|---|---|---|---|---|
| `AuthorizationService` | identity | all | `require(permission, target)` with tenant, branch, object and field class | BR-SEC-001..004, FR-AUTH-010 |
| `CapacityService` | resource | booking, boarding, surgery | `hold`, `reserve`, `confirm`, `release`, `availability` | BR-SCH-001, BR-SCH-004, NFR-CON-01 |
| `AvailabilityEngine` | booking | booking web, public API | Multi-service slot search | FR-APT-002 |
| `PriceEngine` | catalog | booking, billing, grooming, boarding | Estimate and price snapshot | FR-SVC-008, BR-FIN-012, BR-DAT-003 |
| `StockIssuer` | inventory | medical, vaccination, prescription, grooming, lab, surgery | Issue by source line, FEFO suggestion | BR-INV-001..006 |
| `ChargeLines` | billing | all service modules | Create/approve/void charge lines with provenance | BR-MED-008, BR-FIN-011 |
| `DepositRequirements` | billing | booking, boarding, surgery | Create, satisfy, apply outcome | BR-FIN-007 |
| `PaymentGatewayPort` | billing (SPI) | billing | `createIntent`, `verifyCallback`, `query`, `refund` per provider | EXT-01, NFR-SEC-08 |
| `MessageChannelPort` | messaging (SPI) | identity (OTP), notification | `send(email/sms/zalo)` | EXT-02..04 |
| `Invoices` | billing | booking, boarding, surgery | Draft/refresh an invoice from a subject's open charge lines | FR-PAY-003 |
| `RoleAssignments`, `BreakGlass` | identity | staff, platform | Grant/revoke scoped roles; create/approve/revoke grants | FR-AUTH-009, FR-ADM-004 |
| `ObjectStoragePort` | files (SPI) | files | `put`, `signedGetUrl`, `delete` | EXT-07 |
| `AuditWriter` | audit | all | Append audit event in caller's transaction | BR-DAT-002 |
| `QualifiedStaffQuery` | catalog (implemented by staff) | catalog, medical, surgery | Valid qualification of a person for a service type | BR-ORG-002, BR-MED-001, DEC-18 |

## 4. Domain events

Events are published inside the producer's transaction and delivered after commit via the event publication registry ([07 §5](07-transactions-concurrency.md#5-transactional-outbox)). Payloads carry IDs and minimal non-clinical data (NFR-PRV-06).

| ID | Event | Producer | Main consumers |
|---|---|---|---|
| E-01 | `AppointmentCreated/Confirmed/Rejected/Cancelled/Rescheduled/NoShowMarked/Expired` | booking | notification (FR-NOT-001). Deposit outcome is a synchronous call, not a listener (§2) |
| E-02 | `ServiceOrderCheckedIn`, `ServiceOrderItemStatusChanged`, `ServiceOrderCompleted` | booking | notification (queue updates), experience (review invitation, R2) |
| E-03 | `OverrunDetected` | booking (J19) | notification (staff alert FR-NOT-007) |
| E-04 | `EncounterFinalized`, `EncounterAmended` | medical | records cache, notification (owner summary available) |
| E-05 | `FollowUpScheduled` | medical | notification (reminder FR-NOT-002) |
| E-06 | `VaccineAdministered`, `PlannedDoseStatusChanged` | vaccination | notification (reminders), records |
| E-07 | `PrescriptionIssued` | prescription | records, notification |
| E-08 | `StockBelowThreshold`, `BatchExpiring`, `BatchRecalled` | inventory | notification (FR-INV-011), vaccination (FR-VAC-009 trace) |
| E-09 | `PaymentCaptured`, `PaymentFailed`, `PaymentLateCaptured` | billing | booking (confirm or BR-FIN-008), notification |
| E-10 | `InvoiceIssued`, `RefundCompleted`, `RefundApprovalRequested` | billing | notification (reporting reads views, not events) |
| E-11 | `QuotationSent/Accepted/Declined` | billing | surgery, boarding, notification |
| E-12 | `MembershipRevoked`, `RoleAssignmentChanged` | identity | identity session cache (BR-SEC-006) |
| E-13 | `OrganizationStatusChanged`, `BranchStatusChanged` | organization | booking (BR-ORG-004/005), notification |
| E-14 | `PetDeceased`, `PetOwnershipTransferred` | pet | vaccination (close on death, preserve on ownership transfer), notification (re-evaluate recipients) |
| E-15 | `ResourceOutOfService` | resource | booking (flag `NEEDS_REALLOCATION`, BR-SCH-014) |
| E-16 | `StaffUnavailable` | staff | booking (flag reassignment, BR-SCH-013) |
| E-17 | `LabResultReleased`, `CriticalValueRecorded` (R2) | laboratory | notification (BR-LAB-006), surgery readiness |
| E-18 | `BreakGlassGranted/Expired` | identity | notification to tenant (BR-SEC-005) |
| E-20 | `OrganizationRegistered` | organization | staff (synchronous, same tx: owner Employee + ORG_OWNER) |
| E-21 | `EncounterDraftOverdue` | medical (J23) | notification (author + Branch Manager, BR-MED-003) |
| E-19 | `ReportExportCompleted` | reporting | notification (NFR-PERF-03) |

## 5. Class diagrams (key aggregates)

### 5.1 Identity and access

```mermaid
classDiagram
  class User {
    +UUID id
    +UserStatus status
    +String locale
    +verifyPhone()
    +lock()
  }
  class Session {
    +UUID id
    +UUID userId
    +ContextRef activeContext
    +Instant stepUpAt
    +Instant idleExpiresAt
    +rotate()
    +revoke()
  }
  class RefreshToken {
    +bytes tokenHash
    +UUID familyId
    +boolean used
  }
  class Employee {
    +UUID orgId
    +UUID userId
    +EmployeeStatus status
  }
  class RoleAssignment {
    +String roleCode
    +Scope scope
    +Set~UUID~ branchIds
    +LocalDate validFrom
    +LocalDate validTo
  }
  class RoleTemplate {
    +String code
    +Set~Permission~ permissions
    +boolean privileged
  }
  class AuthorizationService {
    +require(Permission, TargetRef)
    +effectivePermissions(ctx)
  }
  User "1" --> "*" Session
  Session "1" --> "*" RefreshToken
  User "1" --> "*" Employee
  Employee "1" --> "*" RoleAssignment
  RoleAssignment "*" --> "1" RoleTemplate
  AuthorizationService ..> RoleAssignment
```

### 5.2 Booking, execution and capacity

```mermaid
classDiagram
  class Appointment {
    +AppointmentStatus status
    +PolicySnapshot policy
    +int rescheduleCount
    +Instant holdUntil
    +confirm()
    +cancel(Initiator)
    +reschedule(Plan)
    +checkIn() ServiceOrder
  }
  class AppointmentItem {
    +UUID offeringId
    +Interval planned
    +ItemStatus status
  }
  class ServiceOrder {
    +OrderStatus status
    +Origin origin
    +int queuePriority
    +complete()
  }
  class ServiceOrderItem {
    +ItemExecStatus status
    +Source source
    +start()
    +complete()
    +abort(Reason)
  }
  class StaffAssignment {
    +UUID employeeId
    +AssignmentRole role
    +Interval period
  }
  class ResourceReservation {
    +ReservationStatus status
    +Interval period
    +int quantity
    +Instant holdUntil
    +SourceRef source
  }
  class CapacityService {
    +hold(List~Request~)
    +confirm(ids)
    +release(ids)
    +availability(query)
  }
  Appointment "1" *-- "1..*" AppointmentItem
  Appointment "0..1" --> "0..1" ServiceOrder
  ServiceOrder "1" *-- "1..*" ServiceOrderItem
  ServiceOrderItem "1" *-- "*" StaffAssignment
  AppointmentItem ..> ResourceReservation : planned
  ServiceOrderItem ..> ResourceReservation : actual
  CapacityService ..> ResourceReservation
```

### 5.3 Clinical act with stock and charge (atomic)

```mermaid
classDiagram
  class Encounter {
    +EncounterStatus status
    +int currentVersion
    +finalize(vet)
    +addendum(reason)
  }
  class EncounterVersion {
    +int versionNo
    +SoapContent content
    +UUID signedBy
    +String amendReason
  }
  class Procedure {
    +UUID performerId
    +List~Consumable~ consumables
  }
  class StockIssuer {
    +issue(SourceLineRef, itemId, qty, batchId?) StockTransaction
  }
  class ChargeLines {
    +create(SourceLineRef, priceSnapshot, approval) ChargeLine
  }
  class StockTransaction {
    +SourceLineRef source
    +MovementType type
    +long qtyBase
  }
  class ChargeLine {
    +SourceLineRef source
    +long unitPriceVnd
    +ChargeStatus status
  }
  Encounter "1" *-- "1..*" EncounterVersion
  Encounter "1" *-- "*" Procedure
  Procedure ..> StockIssuer : same tx
  Procedure ..> ChargeLines : same tx
  StockIssuer --> StockTransaction
  ChargeLines --> ChargeLine
```

### 5.4 Billing

```mermaid
classDiagram
  class Invoice {
    +InvoiceStatus status
    +String number
    +long totalVnd
    +long allocatedVnd
    +issue()
    +void()
    +recomputeStatus()
  }
  class InvoiceLine {
    +SourceLineRef source
    +PriceSnapshot snapshot
    +long amountVnd
  }
  class InvoiceAdjustment {
    +AdjustmentType type
    +long amountVnd
    +String reason
  }
  class Payment {
    +PaymentStatus status
    +PaymentPurpose purpose
    +Method method
    +long amountVnd
    +String gatewayTxnId
  }
  class PaymentAllocation {
    +long amountVnd
    +TargetRef target
  }
  class Refund {
    +RefundStatus status
    +long amountVnd
    +UUID requestedBy
    +UUID approvedBy
  }
  class DepositRequirement {
    +long amountVnd
    +Instant deadline
    +DepositStatus status
  }
  Invoice "1" *-- "1..*" InvoiceLine
  Invoice "1" *-- "*" InvoiceAdjustment
  Payment "1" *-- "*" PaymentAllocation
  PaymentAllocation "*" --> "0..1" Invoice
  PaymentAllocation "*" --> "0..1" DepositRequirement
  Payment "1" *-- "*" Refund
```

## Approved backend decisions

### Q09

**Rich Domain Model.** Aggregates own invariants and state transitions. For example Appointment.cancel checks the current state. The use case authorizes, loads the aggregate, invokes the transition and persists it inside a transaction.

### Q12

**Data ownership.** The owner module performs writes, including cleanup of its tables. Other modules consume published commands, queries, events or published read-only views for reports. Booking checks eligibility through Pet's API.

### Q13

**Architecture governance.** Document module boundaries for agents. Verify them through Modulith, ArchUnit, database privileges, OpenAPI validation, PostgreSQL integration tests and CI.
