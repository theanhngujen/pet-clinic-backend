# Software Requirements Specification – Pet Healthcare & Service Management System (PHSMS)

The [approved backend decision index](backend-decisions.md) links the 70 product owner decisions to their detailed specifications.

| Field | Value |
|---|---|
| Document ID | PHSMS-SRS |
| Version | 0.1.0 |
| Status | Product owner baseline Q01–Q70 approved; outstanding external validation tracked separately |
| Last Updated | 2026-12-11 |
| Related Documents | [README](README.md), [00 Executive Summary](00-executive-summary.md), [16 RTM](16-traceability-matrix.md), [22 Review Report](22-requirements-review-report.md) |

This SRS is the entry point to the requirement set. It summarises each area and links to the document that holds the detail. **Each requirement is defined once, in its detail document. This SRS does not restate requirements.**

The structure follows the information items of ISO/IEC/IEEE 29148 for an SRS. This document does not claim conformance to that standard.

## 1. Introduction

### 1.1 Purpose

The SRS defines what PHSMS must do and the qualities it must have. It is written for:

- stakeholders who validate the requirements: clinic owners, veterinarians and the product owner;
- the people who design, build and test the system.

### 1.2 Scope

PHSMS is a multi-tenant platform for veterinary clinics, veterinary hospitals and pet-care centres in Vietnam, with a portal for pet owners. It covers six service groups:

- Vaccination
- Medical Examination
- Spa/Grooming
- Pet Hotel/Boarding
- Laboratory
- Advanced Surgery

The shared modules are booking, records, inventory, billing, notifications and reporting. Scope, exclusions and boundaries are in [01 – Vision & Scope](01-project-vision-and-scope.md).

### 1.3 Definitions

See the [Glossary](21-glossary.md).

### 1.4 References

- Market and legal research, with sources and access dates: [02](02-business-context-and-research.md).
- ISO/IEC/IEEE 29148 was used as a structural reference only.

### 1.5 Document status

- All requirements are **Draft – Pending Stakeholder Validation**.
- Item statuses are CONFIRMED, PROPOSED, NEED VALIDATION, DEFERRED or REJECTED (see [05 README](05-functional-requirements/README.md)).

## 2. Overall description

### 2.1 Product perspective

**Business model.** B2B2C:

- Organizations (tenants) operate one or more branches.
- Owners use one platform account across organizations.
- Go-to-market is B2B-first (DEC-06).

**Multi-tenancy model** (DEC-01):

- tenant = Organization;
- Branch is a sub-scope inside the tenant;
- Pet identity is platform-level, and clinical records are owned by the organization (DEC-02).

See [17 §2](17-security-and-privacy.md#2-multi-tenancy-model-dec-01).

### 2.2 Business context

| Item | Summary | Detail |
|---|---|---|
| Problems (hypotheses) | 7 problem statements, PRB-01..PRB-07, none validated | [01 §2](01-project-vision-and-scope.md) |
| Business objectives | 9 (BO-01..BO-09) | [04](04-business-requirements.md) |
| Business requirements | 18 (BREQ-01..BREQ-18) | [04](04-business-requirements.md) |
| Market and legal context | 8 market findings; 7 legal areas, all NEED VALIDATION | [02](02-business-context-and-research.md) |

### 2.3 Users and actors

There are 25 actors: 16 human (ACT-01..ACT-16) and 9 system (ACT-17..ACT-25).

- One user can hold several roles in several organizations, and works in one active context at a time.
- Roles are templates. Permissions are scoped to an organization or to branches.

See [03 – Stakeholders & Actors](03-stakeholders-and-actors.md), including the role–permission matrix.

### 2.4 Constraints

These are listed in [01 §7](01-project-vision-and-scope.md):

- Vietnamese language and currency (VND).
- Vietnamese personal data protection law (Law 91/2025/QH15; Decree 356/2025).
- The organization is the merchant of record (DEC-03).
- No medical parameters are built into the system. Clinics configure protocols, ranges and prices (ASM-11).
- AI never replaces a veterinarian's decision (DEC-13, BR-MED-005).

### 2.5 Assumptions and dependencies

There are 12 assumptions, ASM-01..ASM-12. See [19 §2](19-assumptions-and-open-questions.md#2-assumption-register).

## 3. Functional requirements

There are 222 functional requirements in 20 modules, with 251 acceptance criteria in Given/When/Then form.

| Module | Code | FRs | Document |
|---|---|---|---|
| Authentication & Authorization | AUTH | 13 | [authentication-authorization.md](05-functional-requirements/authentication-authorization.md) |
| Organization & Branch | ORG | 10 | [organization-management.md](05-functional-requirements/organization-management.md) |
| Customer & Pet | PET | 14 | [customer-pet-management.md](05-functional-requirements/customer-pet-management.md) |
| Staff | STF | 8 | [staff-resource-management.md](05-functional-requirements/staff-resource-management.md) |
| Resource | RES | 5 | [staff-resource-management.md](05-functional-requirements/staff-resource-management.md) |
| Service & Pricing | SVC | 9 | [service-pricing-management.md](05-functional-requirements/service-pricing-management.md) |
| Appointment & Service Order | APT | 18 | [appointment-service-order.md](05-functional-requirements/appointment-service-order.md) |
| Vaccination & Preventive Care | VAC | 12 | [vaccination-preventive-care.md](05-functional-requirements/vaccination-preventive-care.md) |
| Medical Examination & Treatment | MED | 13 | [medical-examination-treatment.md](05-functional-requirements/medical-examination-treatment.md) |
| Prescription & Dispensing | RX | 7 | [prescription-management.md](05-functional-requirements/prescription-management.md) |
| Spa & Grooming | GRM | 9 | [spa-grooming.md](05-functional-requirements/spa-grooming.md) |
| Pet Hotel & Boarding | HTL | 14 | [pet-hotel-boarding.md](05-functional-requirements/pet-hotel-boarding.md) |
| Laboratory & Diagnostics | LAB | 12 | [laboratory-diagnostics.md](05-functional-requirements/laboratory-diagnostics.md) |
| Advanced Surgery | SUR | 18 | [advanced-surgery.md](05-functional-requirements/advanced-surgery.md) |
| Inventory | INV | 15 | [inventory-management.md](05-functional-requirements/inventory-management.md) |
| Billing & Payment | PAY | 16 | [billing-payment.md](05-functional-requirements/billing-payment.md) |
| Notification & Communication | NOT | 7 | [notification-communication.md](05-functional-requirements/notification-communication.md) |
| Customer Experience | CX | 6 | [customer-experience.md](05-functional-requirements/customer-experience.md) |
| Reporting & Dashboard | RPT | 8 | [reporting-dashboard.md](05-functional-requirements/reporting-dashboard.md) |
| System Administration | ADM | 8 | [system-administration.md](05-functional-requirements/system-administration.md) |

**Electronic medical record.** EMR is not a separate module (RRI-03). The pet's health record is the combined timeline of:

- MED encounters;
- VAC records;
- RX prescriptions and dispenses;
- LAB results;
- SUR records.

## 4. Business rules

There are 132 business rules in 14 categories: SEC, DAT, ORG, SCH, MED, VAC, RX, LAB, SUR, PET, GRM, HTL, INV and FIN. See [06 – Business Rules](06-business-rules/README.md).

## 5. Use cases

There are 45 use cases: 30 with detailed specifications and 15 brief. See the [catalog](10-use-cases/use-case-catalog.md) and the [specifications](10-use-cases/use-case-specifications.md).

## 6. Business processes, workflows and states

- **Workflows:** 14 business workflows, WF-01..WF-14. See [09](09-business-workflows/README.md).
- **State machines:** 21 state machines, SM-01..SM-21, with transition tables. See [11](11-state-machines.md).

## 7. Data requirements

- **Conceptual domain model:** aggregates, tenant ownership, snapshot and versioning rules. See [12](12-conceptual-domain-model.md).
- **Business data dictionary:** see [13](13-data-dictionary.md).
- **Retention periods:** NEED VALIDATION (OQ-10).

## 8. External interface requirements

- **User interfaces:** UI-01..UI-06.
- **Hardware:** HW-01..HW-04.
- **External systems:** EXT-01..EXT-10, including payment gateways, messaging, e-invoice and object storage.

See [08](08-external-interface-requirements.md).

## 9. Non-functional requirements

There are 64 NFRs in 17 categories:

- security, privacy, performance, scalability, availability, reliability;
- usability, accessibility, maintainability, interoperability, data integrity, concurrency;
- audit, observability, backup, disaster recovery, localization.

The metric values are PROPOSED or NEED VALIDATION. They depend on the sizing assumptions in ASM-06. See [07](07-non-functional-requirements.md).

## 10. Security and privacy

The security and privacy requirements are in [17](17-security-and-privacy.md). They cover:

- data classification (C1–C6);
- tenant isolation;
- 15 threats (THR-01..THR-15);
- medical record access policy;
- consent management;
- audit scope.

## 11. Verification and acceptance

| Item | Detail |
|---|---|
| Acceptance framework | Release-level criteria AC-REL-01..AC-REL-10, Definition of Ready and Definition of Done, cross-cutting test suites. See [15](15-acceptance-criteria.md). |
| End-to-end scenarios | 37 scenarios: the 30 required plus 7 additional. See [14](14-business-scenarios.md). |
| Traceability | Generated FR-level matrix. See [16](16-traceability-matrix.md). |

## 12. Release plan

There are four releases: R1 (MVP) 149 FRs, R2 50, R3 18 and R4 5. There are no time or cost estimates. See [20](20-mvp-and-release-roadmap.md).

## 13. Risks

There are 18 risks, of which 12 are rated High. See [18](18-risk-register.md).

## 14. Decisions and open questions

The [decision and question register](19-assumptions-and-open-questions.md) tracks DEC-01 through DEC-19 and OQ-01 through OQ-16. Consult the [approved backend decisions](backend-decisions.md) for the scope confirmed on December 11.

## 15. Review status

There are 26 review issues; 7 remain open. The quality gate passed for stakeholder review, not for development commitment. See [22](22-requirements-review-report.md).
