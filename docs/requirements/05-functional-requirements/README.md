# 05 – Functional Requirements (Index)

| Field | Value |
|---|---|
| Document ID | PHSMS-05 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [06 Business Rules](../06-business-rules/README.md), [10 Use Cases](../10-use-cases/README.md), [16 Traceability](../16-traceability-matrix.md), [20 Roadmap](../20-mvp-and-release-roadmap.md) |

## 1. Conventions

- **ID format:** `FR-<MODULE>-<NNN>`. IDs are never reused. A removed requirement keeps its ID with status REJECTED.
- **Single source:** each FR is defined only in its module file. Other documents refer to it by ID only.
- **Wording:** "The system shall …" states the observable obligation.
- **Field mapping.** Each FR block contains every field required by the template:

| Template field | Where in the FR block |
|---|---|
| Requirement ID, Name | Heading |
| Module | The file the FR belongs to |
| Description, Expected Behavior | **Behavior** ("The system shall …") |
| Primary / Secondary Actors | **Actors** |
| Trigger, Preconditions, Inputs | Same-named lines |
| Outputs, Postconditions | **Outputs → Post** |
| Business Rules, Dependencies | Same-named lines |
| Priority, Release, Validation Status, Objective | Header line |
| Acceptance Criteria | **AC** list. Each criterion has the ID `<FR-ID>.ACn`. |

- **Priority** is MoSCoW **within the FR's target release** (MUST, SHOULD, COULD, WONT).
- **Release:** R1 = MVP, R2, R3, R4 (see [20 Roadmap](../20-mvp-and-release-roadmap.md)).
- **Validation status:** CONFIRMED, PROPOSED, NEED VALIDATION, DEFERRED, REJECTED (see [19](../19-assumptions-and-open-questions.md)).

## 2. Modules

| Code | Module | File | Main objective |
|---|---|---|---|
| AUTH | Authentication & Authorization | [authentication-authorization.md](authentication-authorization.md) | BO-08 |
| ORG | Organization & Branch Management | [organization-management.md](organization-management.md) | BO-08 |
| PET | Customer & Pet Management | [customer-pet-management.md](customer-pet-management.md) | BO-03 |
| STF | Staff Management | [staff-resource-management.md](staff-resource-management.md) | BO-02 |
| RES | Resource Management | [staff-resource-management.md](staff-resource-management.md) | BO-01 |
| SVC | Service & Pricing | [service-pricing-management.md](service-pricing-management.md) | BO-06 |
| APT | Appointment & Service Order | [appointment-service-order.md](appointment-service-order.md) | BO-01, BO-02 |
| VAC | Vaccination & Preventive Care | [vaccination-preventive-care.md](vaccination-preventive-care.md) | BO-04 |
| MED | Medical Examination & Treatment (EMR core) | [medical-examination-treatment.md](medical-examination-treatment.md) | BO-03 |
| RX | Prescription & Dispensing | [prescription-management.md](prescription-management.md) | BO-03 |
| GRM | Spa & Grooming | [spa-grooming.md](spa-grooming.md) | BO-02 |
| HTL | Pet Hotel & Boarding | [pet-hotel-boarding.md](pet-hotel-boarding.md) | BO-02, BO-07 |
| LAB | Laboratory & Diagnostics | [laboratory-diagnostics.md](laboratory-diagnostics.md) | BO-03 |
| SUR | Advanced Surgery | [advanced-surgery.md](advanced-surgery.md) | BO-07 |
| INV | Inventory | [inventory-management.md](inventory-management.md) | BO-05 |
| PAY | Billing & Payment | [billing-payment.md](billing-payment.md) | BO-06 |
| NOT | Notification & Communication | [notification-communication.md](notification-communication.md) | BO-01, BO-04 |
| CX | Customer Experience | [customer-experience.md](customer-experience.md) | BO-01 |
| RPT | Reporting & Dashboard | [reporting-dashboard.md](reporting-dashboard.md) | BO-09 |
| ADM | System Administration | [system-administration.md](system-administration.md) | BO-08 |

The **Electronic Medical Record** from the brief is not a separate module. Its parts belong to MED, VAC, RX, LAB, SUR and PET (sharing), and they share the rules in [medical-business-rules](../06-business-rules/medical-business-rules.md). This avoids defining "medical record" twice (see review issue RRI-03 in [22](../22-requirements-review-report.md)).

## 3. Cross-module dependency overview

```mermaid
flowchart LR
  AUTH --> ORG --> STF --> RES
  ORG --> SVC
  AUTH --> PET
  SVC --> APT
  RES --> APT
  STF --> APT
  PET --> APT
  APT --> MED
  APT --> GRM
  APT --> HTL
  MED --> RX
  MED --> LAB
  MED --> SUR
  MED --> VAC
  LAB --> SUR
  INV --> VAC
  INV --> RX
  INV --> SUR
  APT --> PAY
  SUR --> PAY
  HTL --> PAY
  PAY --> RPT
  APT --> NOT
  VAC --> NOT
  ADM --> AUTH
```

## 4. Classification of brief items that are not functional requirements

| Brief item | Classification | Where handled |
|---|---|---|
| Responsive design, PWA, dark mode, multi-language | Non-functional / technical design suggestion | [07 NFR](../07-non-functional-requirements.md) (NFR-USA-03, NFR-LOC-01). PWA and dark mode are COULD. |
| Google login, OTP, email verification, 2FA | Supporting functional requirements | FR-AUTH-002, FR-AUTH-004, FR-AUTH-006 |
| Online payment, Zalo, email, maps, OAuth, storage | External integration requirements | [08 External Interfaces](../08-external-interface-requirements.md) |
| Realtime notification, realtime chat | Realtime in-app updates: technical design suggestion (NFR-PERF-04). Chat: optional enhancement (R4, not specified). | – |
| Backup and recovery | Non-functional requirement, not an FR | NFR-BKP-01, NFR-DR-01 |
| AI chatbot, smart scheduling | Optional enhancement, WONT for now (DEC-13) | [20 Roadmap](../20-mvp-and-release-roadmap.md) |
| Smart vaccination reminder | Core FR, rule-based (FR-VAC-007). "Smart" ML is not needed. | VAC |
| Interactive dashboard, PDF/Excel export | Supporting FRs | FR-RPT-007, FR-RPT-008 |
| QR pet passport | Optional enhancement with privacy constraints | FR-PET-014 |
| Loyalty programme | Optional enhancement | FR-CX-005, FR-CX-006 |
| Google Calendar integration | Optional enhancement (R4) | [08](../08-external-interface-requirements.md) EXT-10 |
