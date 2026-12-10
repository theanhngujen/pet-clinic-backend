# Use Case Catalog

| Field | Value |
|---|---|
| Document ID | PHSMS-10-CAT |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Use Case Specifications](use-case-specifications.md), [03 Actors](../03-stakeholders-and-actors.md) |

## 1. Catalog

Detail: **D** = detailed specification in [use-case-specifications.md](use-case-specifications.md); **B** = brief (FRs suffice).

| UC ID | Use case | Primary actor | Supporting actors | Related FRs | Detail | Release |
|---|---|---|---|---|---|---|
| UC-AUTH-01 | Register and verify account | Guest | SMS/Zalo Provider, Email Service | FR-AUTH-001, FR-AUTH-002, FR-AUTH-004 | B | R1 |
| UC-AUTH-02 | Sign in and switch context | Registered User | OAuth Provider | FR-AUTH-003, FR-AUTH-006, FR-AUTH-012 | B | R1 |
| UC-AUTH-03 | Manage staff memberships and roles | Organization Owner | Branch Manager | FR-STF-001, FR-AUTH-009, FR-AUTH-011, FR-STF-008 | B | R1 |
| UC-ORG-01 | Register and verify organization | Organization Owner | Platform Administrator | FR-ORG-001, FR-ORG-002, FR-ADM-001 | B | R1 |
| UC-ORG-02 | Configure branch, hours and policies | Branch Manager | Organization Owner | FR-ORG-003..FR-ORG-008 | B | R1 |
| UC-STF-01 | Manage roster, leave and reassignment | Branch Manager | Receptionist | FR-STF-004, FR-STF-005, FR-STF-007 | B | R1 |
| UC-PET-03 | Manage pet profile and caregivers | Pet Owner | Receptionist | FR-PET-001, FR-PET-002, FR-PET-004..FR-PET-007 | B | R1 |
| UC-PET-01 | Transfer Pet Ownership | Pet Owner | New owner, Receptionist | FR-PET-008 | D | R1 |
| UC-PET-02 | Share Medical Record | Pet Owner | Receiving Veterinarian | FR-PET-011, FR-MED-012 | D | R2 |
| UC-APT-01 | Book Multi-Service Appointment | Pet Owner | Receptionist, Payment Gateway | FR-APT-002, FR-APT-003, FR-APT-004 | D | R1 |
| UC-APT-02 | Confirm Appointment | Receptionist | Pet Owner | FR-APT-005 | D | R1 |
| UC-APT-03 | Check-in Pet | Receptionist | Pet Owner | FR-APT-009, FR-APT-010 | D | R1 |
| UC-APT-04 | Reschedule or Cancel Appointment | Pet Owner | Receptionist | FR-APT-006, FR-APT-007 | B | R1 |
| UC-APT-05 | Register Walk-in | Receptionist | – | FR-APT-008, FR-PET-002 | B | R1 |
| UC-MED-01 | Perform Medical Examination | Veterinarian | Veterinary Technician | FR-MED-001..FR-MED-012 | D | R1 |
| UC-VAC-01 | Perform Vaccination | Veterinarian | Veterinary Technician | FR-VAC-004, FR-VAC-005, FR-VAC-008 | D | R1 |
| UC-VAC-02 | Recall Vaccine Batch | Inventory Staff | Branch Manager, Veterinarian, Pet Owner | FR-VAC-009, FR-INV-012, FR-INV-013 | D | R1 |
| UC-RX-01 | Create Prescription | Veterinarian | – | FR-RX-001, FR-RX-002, FR-RX-003 | D | R1 |
| UC-RX-02 | Dispense Medication | Veterinary Technician | Veterinarian, Cashier | FR-RX-004 | D | R1 |
| UC-GRM-01 | Perform Grooming Service | Groomer | Pet Owner, Receptionist | FR-GRM-001..FR-GRM-008 | D | R2 |
| UC-HTL-01 | Reserve Boarding Room | Pet Owner | Receptionist, Payment Gateway | FR-HTL-002, FR-HTL-003 | D | R2 |
| UC-HTL-02 | Check-in Boarding | Boarding Staff | Receptionist, Pet Owner | FR-HTL-004, FR-HTL-005 | D | R2 |
| UC-HTL-03 | Record Daily Care | Boarding Staff | Veterinary Technician | FR-HTL-006, FR-HTL-007, FR-HTL-008 | D | R2 |
| UC-HTL-04 | Extend Boarding Stay | Pet Owner | Receptionist | FR-HTL-010, FR-HTL-009 | D | R2 |
| UC-HTL-05 | Check-out Boarding | Receptionist | Boarding Staff, Pet Owner | FR-HTL-011, FR-HTL-012, FR-HTL-014 | D | R2 |
| UC-HTL-06 | Handle Unclaimed Pet | System Scheduler | Receptionist, Branch Manager | FR-HTL-013 | B | R2 |
| UC-LAB-01 | Request Laboratory Test | Veterinarian | – | FR-LAB-002 | D | R2 |
| UC-LAB-02 | Manage Laboratory Sample | Laboratory Technician | Veterinary Technician | FR-LAB-003, FR-LAB-004 | D | R2 |
| UC-LAB-03 | Verify Laboratory Result | Veterinarian | Laboratory Technician | FR-LAB-005, FR-LAB-007 | D | R2 |
| UC-LAB-04 | Correct Released Result | Veterinarian | Pet Owner | FR-LAB-008 | B | R2 |
| UC-SUR-01 | Create Surgery Request | Veterinarian | Veterinary Surgeon | FR-SUR-001, FR-SUR-002 | D | R3 |
| UC-SUR-02 | Approve Surgery | Veterinary Surgeon | – | FR-SUR-003, FR-SUR-004 | D | R3 |
| UC-SUR-03 | Confirm Surgical Consent | Pet Owner | Veterinary Surgeon, Receptionist | FR-PAY-002, FR-SUR-005, FR-SUR-006 | D | R3 |
| UC-SUR-04 | Schedule Surgery | Veterinary Surgeon | Receptionist | FR-SUR-007 | D | R3 |
| UC-SUR-05 | Perform Surgery | Veterinary Surgeon | Veterinary Technician, Veterinarian (anaesthesia) | FR-SUR-008..FR-SUR-012 | D | R3 |
| UC-SUR-06 | Monitor Recovery | Veterinary Technician | Veterinarian | FR-SUR-014 | D | R3 |
| UC-SUR-07 | Approve Discharge | Veterinary Surgeon | Receptionist, Pet Owner | FR-SUR-015, FR-SUR-016 | D | R3 |
| UC-SUR-08 | Postpone or Cancel Surgery | Veterinary Surgeon | Pet Owner, Receptionist | FR-SUR-013 | B | R3 |
| UC-PAY-01 | Generate Invoice | Cashier | Receptionist | FR-PAY-003, FR-PAY-004 | D | R1 |
| UC-PAY-02 | Process Payment | Cashier | Pet Owner, Payment Gateway | FR-PAY-005..FR-PAY-009 | D | R1 |
| UC-PAY-03 | Process Refund | Cashier | Branch Manager, Payment Gateway | FR-PAY-010, FR-PAY-011 | D | R1 |
| UC-INV-01 | Manage Inventory Transaction | Inventory Staff | Branch Manager | FR-INV-004..FR-INV-010, FR-INV-015 | D | R1 |
| UC-ADM-01 | Grant Break-glass Access | Platform Support Agent | Organization Owner | FR-ADM-004 | B | R1 |
| UC-RPT-01 | View and Export Reports | Branch Manager | Organization Owner | FR-RPT-001..FR-RPT-008 | B | R1 |
| UC-NOT-01 | Manage Notification Preferences | Pet Owner | – | FR-NOT-004 | B | R1 |

**Count:** 45 use cases (30 detailed, 15 brief).

## 2. Overall use case diagram

```plantuml
@startuml
left to right direction
skinparam packageStyle rectangle
actor "Pet Owner" as PO
actor "Receptionist" as REC
actor "Veterinarian" as VET
actor "Veterinary Surgeon" as SUR
actor "Veterinary Technician" as TECH
actor "Laboratory Technician" as LAB
actor "Groomer" as GRM
actor "Boarding Staff" as BRD
actor "Inventory Staff" as INV
actor "Cashier" as CASH
actor "Branch Manager" as BM
actor "Organization Owner" as OO
actor "Platform Administrator" as PA
actor "Platform Support Agent" as PS
actor "Payment Gateway" as PG <<system>>
actor "System Scheduler" as SCH <<system>>

rectangle PHSMS {
  usecase "Book Multi-Service Appointment" as UC_APT01
  usecase "Confirm Appointment" as UC_APT02
  usecase "Check-in Pet" as UC_APT03
  usecase "Perform Medical Examination" as UC_MED01
  usecase "Perform Vaccination" as UC_VAC01
  usecase "Create Prescription" as UC_RX01
  usecase "Dispense Medication" as UC_RX02
  usecase "Perform Grooming Service" as UC_GRM01
  usecase "Reserve Boarding Room" as UC_HTL01
  usecase "Check-out Boarding" as UC_HTL05
  usecase "Request Laboratory Test" as UC_LAB01
  usecase "Verify Laboratory Result" as UC_LAB03
  usecase "Perform Surgery" as UC_SUR05
  usecase "Confirm Surgical Consent" as UC_SUR03
  usecase "Process Payment" as UC_PAY02
  usecase "Process Refund" as UC_PAY03
  usecase "Manage Inventory Transaction" as UC_INV01
  usecase "Share Medical Record" as UC_PET02
  usecase "Register and verify organization" as UC_ORG01
  usecase "Grant Break-glass Access" as UC_ADM01
}
PO --> UC_APT01
REC --> UC_APT01
REC --> UC_APT02
REC --> UC_APT03
VET --> UC_MED01
TECH --> UC_MED01
VET --> UC_VAC01
VET --> UC_RX01
TECH --> UC_RX02
GRM --> UC_GRM01
PO --> UC_HTL01
BRD --> UC_HTL05
VET --> UC_LAB01
LAB --> UC_LAB03
SUR --> UC_SUR05
PO --> UC_SUR03
CASH --> UC_PAY02
CASH --> UC_PAY03
BM --> UC_PAY03
INV --> UC_INV01
PO --> UC_PET02
OO --> UC_ORG01
PA --> UC_ORG01
PS --> UC_ADM01
OO --> UC_ADM01
UC_PAY02 --> PG
UC_APT01 ..> UC_PAY02 : <<include>> (deposit)
UC_MED01 ..> UC_RX01 : <<extend>>
UC_MED01 ..> UC_LAB01 : <<extend>>
UC_VAC01 ..> UC_MED01 : <<include>> (screening)
SCH --> UC_APT01 : hold expiry
@enduml
```

## 3. Surgery use case diagram

```plantuml
@startuml
left to right direction
actor "Veterinarian" as VET
actor "Veterinary Surgeon" as SUR
actor "Veterinary Technician" as TECH
actor "Pet Owner" as PO
actor "Receptionist" as REC
rectangle "Advanced Surgery" {
  usecase "Create Surgery Request" as U1
  usecase "Approve Surgery" as U2
  usecase "Confirm Surgical Consent" as U3
  usecase "Schedule Surgery" as U4
  usecase "Perform Surgery" as U5
  usecase "Monitor Recovery" as U6
  usecase "Approve Discharge" as U7
  usecase "Postpone or Cancel Surgery" as U8
  usecase "Request Laboratory Test" as L1
}
VET --> U1
SUR --> U2
PO --> U3
SUR --> U3
SUR --> U4
REC --> U4
SUR --> U5
TECH --> U5
TECH --> U6
SUR --> U7
SUR --> U8
U1 ..> L1 : <<include>> pre-op
U5 ..> U8 : <<extend>> readiness fails
@enduml
```

## 4. Boarding and grooming use case diagram

```plantuml
@startuml
left to right direction
actor "Pet Owner" as PO
actor "Receptionist" as REC
actor "Boarding Staff" as BRD
actor "Groomer" as GRM
actor "System Scheduler" as SCH
rectangle "Pet care" {
  usecase "Reserve Boarding Room" as H1
  usecase "Check-in Boarding" as H2
  usecase "Record Daily Care" as H3
  usecase "Extend Boarding Stay" as H4
  usecase "Check-out Boarding" as H5
  usecase "Handle Unclaimed Pet" as H6
  usecase "Perform Grooming Service" as G1
}
PO --> H1
REC --> H1
BRD --> H2
BRD --> H3
PO --> H4
REC --> H5
SCH --> H6
GRM --> G1
H3 ..> G1 : <<extend>> spa add-on
@enduml
```
