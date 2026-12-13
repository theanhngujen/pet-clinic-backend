# 12 – Conceptual Domain Model

| Field | Value |
|---|---|
| Document ID | PHSMS-12 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [13 Data Dictionary](13-data-dictionary.md), [11 State Machines](11-state-machines.md), [17 Security & Privacy §2](17-security-and-privacy.md#2-multi-tenancy-model-dec-01) |

This is a **conceptual** model. It has no tables, keys or data types, and no physical ERD (per the brief). Cardinalities are business cardinalities.

## 1. Review of the candidate entity list

| Candidate | Decision | Reason |
|---|---|---|
| User, Role, Permission | KEEP | Identity and RBAC |
| – (missing) **Membership / Employee** | KEEP Employee as the membership of a User in an Organization | Needed for multi-organization staff |
| – (missing) **RoleAssignment** | ADD | Role + scope (organization or branches) + validity dates |
| Organization, Branch | KEEP | Tenant and sub-scope |
| – (missing) **BranchPolicy** (versioned) | ADD | Booking, cancellation, deposit and boarding policies with snapshots |
| Qualification | KEEP | With validity dates |
| WorkShift | KEEP (rename to **Shift**) + ADD **Unavailability** | Leave and sudden absence |
| Customer | KEEP (organization-scoped client file) | Distinct from User |
| Pet | KEEP (platform-level identity) | DEC-02 |
| PetOwnership | KEEP | Ownership history |
| PetCaregiver | RENAME to **CaregiverDelegation** | Scoped, revocable |
| Allergy | GENERALISE to **PetAlert** (allergy, behaviour, medical alert) | One mechanism |
| PetMeasurement | KEEP | Weight history |
| – (missing) **PetIdentifier** | ADD | Microchip and others |
| Service, ServiceCategory | KEEP | ServiceCategory is reference data |
| – (missing) **BranchServiceOffering** | ADD | Branch-specific duration, eligibility, online flag |
| ServicePrice | RENAME to **PriceList / PriceVersion / PriceRule** | Pricing models and versioning |
| ServicePackage | KEEP + ADD **PackageEntitlement** | Prepaid consumption |
| Appointment, AppointmentItem | KEEP | DEC-04 |
| ServiceOrder, ServiceOrderItem | KEEP | DEC-04 |
| – (implicit) **StaffAssignment** | ADD (association) | Replaces ServiceTask (DEC-16) |
| Resource, ResourceReservation | KEEP | Generic capacity |
| MedicalEncounter, MedicalRecord | **MERGE** into **Encounter** with **EncounterVersion** | A "medical record" is the versioned content of an encounter. Two entities would duplicate it (RRI-03). The pet's longitudinal record is a *view*. |
| Diagnosis, TreatmentEpisode | KEEP | – |
| – (missing) **Procedure** | ADD | In-clinic treatments with consumables |
| VaccinationProtocol, VaccinationPlan, VaccinationRecord | KEEP + ADD **PlannedDose**, **VaccineProduct**, **ScreeningDecision** | Per-disease due dates; eligibility |
| Prescription, PrescriptionItem, MedicationDispense | KEEP + ADD **MedicationAdministration** | In-clinic doses |
| GroomingRecord | KEEP + ADD **AddOnApproval**, **Incident** (shared) | Approvals and incidents reused in boarding |
| BoardingReservation, BoardingStay, Kennel, DailyCareLog | KEEP. Kennel is a Resource subtype. ADD **KennelType**, **BelongingItem**, **CarePlanTask** | – |
| LabOrder, LabOrderItem, Sample, LabResult | KEEP + ADD **SampleAllocation** (M:N), **LabTest/Parameter/ReferenceRange** (catalogue), **LabResultVersion** | One sample serves many tests |
| SurgeryCase, SurgicalPlan, ConsentForm, SurgicalTeam, AnesthesiaRecord, OperationRecord, RecoveryLog, DischargeRecord | KEEP. SurgicalTeam = StaffAssignments with a team role (no separate entity). ADD **ReadinessChecklist**, **IntraOpChangeEvent**, **AdverseEvent** | – |
| InventoryItem, InventoryBatch, StockTransaction, Warehouse | KEEP + ADD **UnitConversion**, **StockReservation**, **Supplier**, **OpenVial** | – |
| Quotation, Invoice, InvoiceItem, Payment, PaymentAllocation, Refund | KEEP + ADD **QuotationVersion**, **InvoiceAdjustment**, **CashShift** | – |
| Deposit | **REMOVE as an entity** → a Payment with purpose DEPOSIT plus a **DepositRequirement** | DEC-09: avoids two money containers |
| Notification | KEEP + ADD **NotificationTemplate**, **NotificationPreference**, **DeliveryAttempt** | – |
| AuditLog | KEEP | – |
| DataSharingConsent | KEEP. GENERALISE consents: **ConsentRecord** (type: privacy, marketing, sharing, photo, surgical, emergency care, euthanasia) | One consent mechanism; the surgical consent keeps specific bindings |
| – (missing) **BreakGlassGrant**, **DataSubjectRequest**, **Review**, **Complaint**, **Referral**, **Alert** | ADD | From the FRs |

## 2. Domain overview

```mermaid
classDiagram
  direction LR
  class User
  class Organization
  class Branch
  class Employee
  class RoleAssignment
  class Customer
  class Pet
  class PetOwnership
  class CaregiverDelegation
  User "1" -- "0..*" Employee : works as
  Organization "1" -- "1..*" Branch
  Organization "1" -- "0..*" Employee
  Employee "1" -- "1..*" EmploymentPeriod
  Employee "1" -- "0..*" RoleAssignment
  RoleAssignment "0..*" -- "0..*" Branch : scoped to
  Organization "1" -- "0..*" Customer
  Customer "0..*" -- "0..1" User : linked when verified
  %% Each ownership period references exactly one of User and Customer.
  Pet "1" -- "1..*" PetOwnership : history
  PetOwnership "0..*" -- "0..1" User : account owner
  PetOwnership "0..*" -- "0..1" Customer : unclaimed walk-in owner
  Pet "1" -- "0..*" CaregiverDelegation
  CaregiverDelegation "0..*" -- "1" User : caregiver
  Customer "0..*" -- "0..*" Pet : org relationship
```

## 3. Booking and execution

```mermaid
classDiagram
  direction LR
  class Appointment
  class AppointmentItem
  class ServiceOrder
  class ServiceOrderItem
  class StaffAssignment
  class Resource
  class ResourceReservation
  class BranchServiceOffering
  Appointment "1" -- "1..*" AppointmentItem
  Appointment "0..1" -- "0..1" ServiceOrder : checked-in as
  AppointmentItem "0..1" -- "0..1" ServiceOrderItem : converted to
  ServiceOrder "1" -- "1..*" ServiceOrderItem
  ServiceOrderItem "1" -- "0..*" StaffAssignment
  ServiceOrderItem "*" -- "1" BranchServiceOffering
  ResourceReservation "*" -- "1" Resource
  AppointmentItem "1" -- "0..*" ResourceReservation : planned
  ServiceOrderItem "1" -- "0..*" ResourceReservation : actual
  class Encounter
  class VaccinationRecord
  class GroomingRecord
  class LabOrder
  class SurgeryCase
  class BoardingStay
  ServiceOrderItem "1" -- "0..1" Encounter
  ServiceOrderItem "1" -- "0..1" VaccinationRecord
  ServiceOrderItem "1" -- "0..1" GroomingRecord
  ServiceOrderItem "1" -- "0..1" LabOrder
  ServiceOrderItem "0..*" -- "0..1" SurgeryCase
  ServiceOrder "1" -- "0..1" BoardingStay
```

## 4. Clinical

```mermaid
classDiagram
  direction LR
  class Encounter
  class EncounterVersion
  class Diagnosis
  class TreatmentEpisode
  class Procedure
  class Prescription
  class PrescriptionItem
  class MedicationDispense
  class MedicationAdministration
  class LabOrder
  class LabOrderItem
  class Sample
  class SampleAllocation
  class LabResult
  class LabResultVersion
  class SurgeryCase
  class SurgicalPlan
  class ConsentRecord
  class AnesthesiaRecord
  class OperationRecord
  class RecoveryLog
  class DischargeRecord
  Encounter "1" -- "1..*" EncounterVersion
  Encounter "1" -- "0..*" Diagnosis
  TreatmentEpisode "0..*" -- "0..*" Encounter
  Encounter "1" -- "0..*" Procedure
  Encounter "1" -- "0..*" Prescription
  Prescription "1" -- "1..*" PrescriptionItem
  PrescriptionItem "1" -- "0..*" MedicationDispenseLine
  MedicationDispense "1" -- "1..*" MedicationDispenseLine
  PrescriptionItem "1" -- "0..*" MedicationAdministration
  Encounter "1" -- "0..*" LabOrder
  LabOrder "1" -- "1..*" LabOrderItem
  Sample "1" -- "1..*" SampleAllocation
  LabOrderItem "1" -- "0..*" SampleAllocation
  LabOrderItem "1" -- "0..1" LabResult
  LabResult "1" -- "1..*" LabResultVersion
  SurgeryCase "1" -- "1..*" SurgicalPlan : versions
  SurgeryCase "1" -- "0..*" ConsentRecord
  ConsentRecord "*" -- "1" SurgicalPlan : bound to version
  SurgeryCase "1" -- "0..1" AnesthesiaRecord
  SurgeryCase "1" -- "0..1" OperationRecord
  SurgeryCase "1" -- "0..1" RecoveryLog
  SurgeryCase "1" -- "0..1" DischargeRecord
  SurgeryCase "1" -- "0..*" LabOrder : pre-op
```

## 5. Inventory and finance

```mermaid
classDiagram
  direction LR
  class InventoryItem
  class UnitConversion
  class InventoryBatch
  class Warehouse
  class StockTransaction
  class StockReservation
  class Quotation
  class QuotationVersion
  class Invoice
  class InvoiceLine
  class InvoiceAdjustment
  class Payment
  class PaymentAllocation
  class Refund
  class DepositRequirement
  InventoryItem "1" -- "1..*" UnitConversion
  InventoryItem "1" -- "0..*" InventoryBatch
  StockTransaction "*" -- "1" InventoryBatch
  StockTransaction "*" -- "1" Warehouse
  StockTransaction "*" -- "1" SourceLine : exactly-once key
  StockReservation "*" -- "1" InventoryItem
  Quotation "1" -- "1..*" QuotationVersion
  Invoice "1" -- "1..*" InvoiceLine
  InvoiceLine "*" -- "0..1" SourceLine : provenance
  Invoice "1" -- "0..*" InvoiceAdjustment
  Payment "1" -- "0..*" PaymentAllocation
  PaymentAllocation "*" -- "0..1" Invoice
  PaymentAllocation "*" -- "0..1" DepositRequirement
  Payment "1" -- "0..*" Refund
  class SourceLine {
    <<abstract>>
    dispense line / administration / procedure consumable / surgery consumable / service item
  }
```

## 6. Aggregate boundaries (conceptual)

| Aggregate root | Contains | Consistency boundary |
|---|---|---|
| Appointment | AppointmentItems, policy snapshot | Created or changed atomically with its reservations |
| ServiceOrder | Items, assignments, charge lines | Item state transitions |
| Encounter | Versions, diagnoses, procedures | Finalize and amend |
| Prescription | Items, dispenses | Cumulative dispense ≤ prescribed |
| LabOrder | Items, results (versions) | Release and correction |
| Sample | Allocations | Shared across items |
| SurgeryCase | Plans, consents, records, readiness | Gate checks |
| BoardingReservation / BoardingStay | Nights, kennel moves, care tasks, belongings | Per-night capacity |
| Resource (per resource) | Reservations | Capacity invariant (BR-SCH-001) |
| InventoryBatch per warehouse | Ledger entries | Non-negative stock (BR-INV-001) |
| Invoice | Lines, adjustments, allocations received | Allocation ≤ total |
| Payment | Allocations, refunds | Refund ≤ captured |
| Pet | Ownership periods, identifiers, alerts, measurements | Single owner |

## 7. Tenant ownership and sharing

| Scope | Entities |
|---|---|
| **Platform (shared)** | User, Pet (identity, primary owner, ownership history, identifiers), CaregiverDelegation, owner-provided health entries, ConsentRecord (privacy, marketing, sharing), reference data, permission catalogue, platform notification templates, BreakGlassGrant, DataSubjectRequest |
| **Organization (tenant)** | Organization, Branch, Employee, RoleAssignment, Qualification, BranchPolicy, Customer, all booking, execution, clinical, inventory and financial entities, tenant templates, Review responses, Complaints, AuditLog entries of the tenant |
| **Shared by consent** | Owner-visible projections of tenant clinical records (read-only), per BR-PET-005 |

**Pet identity decision (DEC-02).** Pet identity lives at the platform level so that the owner has one timeline across clinics. Clinical facts stay tenant-owned.
- Considered alternative: pets copied per organization. It is simpler, but cross-clinic history is impossible and data is duplicated.
- Risk: an unclaimed pet created by a clinic can be duplicated with the owner's own pet profile. Mitigation: claim and merge (FR-PET-002, FR-PET-012).

## 8. History, snapshots, versioning, retention

| Data | Mechanism | Reason |
|---|---|---|
| Encounters, lab results, surgical plans, operation and anaesthesia records, prescriptions | Versioning (immutable versions) | BR-DAT-001 |
| Price, policy, quotation, consent template | Versioned master data + snapshot on documents | BR-DAT-003, BR-ORG-003 |
| Invoice lines, quotation lines, reference ranges used in flags, policy at booking | Snapshot (copied values) | Reproducibility |
| Pet weight, ownership, kennel moves, appointment changes, status transitions | History (append-only events) | Audit, analytics |
| Stock | Ledger (append-only) | BR-INV-010 |
| Audit log | Append-only, tamper-evident | NFR-AUD-01 |
| Retention | Clinical and financial: legal period (OQ-10); audit ≥ related records; notification delivery logs 90 days (PROPOSED); photos per organization policy | BR-DAT-009 |

## Approved backend decisions

### Q03

**Pet identity.** Use one platform Pet identity. Each organization owns the clinical records it authors. Cross-organization record reading follows the sharing policy.

### Q14

**One person, one account.** A User can be an owner, a Customer at several clinics and an Employee of multiple organizations. Staff roles attach to Employee memberships and have an explicit scope.
