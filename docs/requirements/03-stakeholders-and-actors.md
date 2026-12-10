# 03 – Stakeholders and Actors

| Field | Value |
|---|---|
| Document ID | PHSMS-03 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [04 Business Requirements](04-business-requirements.md), [Global Business Rules](06-business-rules/global-business-rules.md), [17 Security & Privacy](17-security-and-privacy.md), [AUTH FRs](05-functional-requirements/authentication-authorization.md) |

## 1. Stakeholders

| ID | Stakeholder | Interest | Influence |
|---|---|---|---|
| SH-01 | Pet owners | Convenience, transparency, control over their pet's data | High (adoption) |
| SH-02 | Clinic / organization owners | Revenue, control, compliance, low running cost | Very high (buyer) |
| SH-03 | Veterinarians and surgeons | Fast, safe clinical documentation; clinical autonomy | High |
| SH-04 | Front-desk, cashier, technicians, groomers, boarding and inventory staff | Simple daily tools | Medium |
| SH-05 | Platform operator (product owner, support, operations) | Scalability, low support burden, security | High |
| SH-06 | Regulators (veterinary authority, personal-data authority, tax authority) | Compliance | High (constraint) |
| SH-07 | Payment gateways and messaging providers | Correct integration | Low |

## 2. Terminology: Actor vs User vs Employee vs Role vs Permission

| Concept | Definition in PHSMS | Example |
|---|---|---|
| **Actor** | A behavioural part played in a use case by a person or a system. Analysis-level only. | "Veterinarian" in UC-MED-01 |
| **User** | A platform account (identity and credentials). One person has exactly one User. | Nguyễn A's login |
| **Customer (client record)** | An organization's own record of a person it serves. It may or may not be linked to a User. | Clinic X's customer file for Nguyễn A |
| **Employee (membership)** | A User's employment relation with one Organization. It carries a job title, qualifications and assigned branches. One User can hold several memberships in different organizations. | Dr. B is an employee of Org X and of Org Y |
| **Role** | A named set of permissions granted to a membership within a scope (whole organization or listed branches) | `VETERINARIAN @ Org X / Branch 1,2` |
| **Permission** | An atomic right on a resource and action | `medical_record:finalize` |
| **Qualification** | A verified professional capability with validity dates, required by some permissions | Veterinary practice certificate (surgery) |

Actors map to role templates. A **job title is not an actor**: "Head Nurse" or "Senior Groomer" are titles on top of a role.

## 3. Review of the proposed actor list

| Proposed actor | Finding | Change |
|---|---|---|
| Guest | Valid. Unauthenticated browsing and searching only. | KEEP |
| Pet Owner | Valid. A missing variant is someone who cares for a pet without owning it. | KEEP, plus ADD Authorized Caregiver |
| Receptionist | Valid. Often the same person as Cashier in small clinics; handled by multiple roles, not by merging the actors. | KEEP |
| Veterinarian | Valid | KEEP |
| Veterinary Surgeon | This is a capability of a Veterinarian (qualification plus privilege), not a separate identity. Kept as an actor for use-case readability. Implemented as the VETERINARIAN role plus a `SURGERY` qualification (DEC-18). | KEEP (specialisation) |
| Anaesthetist (implicit in the brief) | A team position within a surgery case, not a system actor | Modelled as SurgicalTeam role, not an actor |
| Veterinary Technician | Valid: vitals, sample collection, assisting, administration under a vet's order | KEEP |
| Laboratory Technician | Valid. In small clinics the Veterinary Technician often performs this role. | KEEP |
| Groomer | Valid | KEEP |
| Boarding Staff | Valid | KEEP |
| Inventory Staff | Valid | KEEP |
| Cashier | Valid | KEEP |
| Clinic Manager | Ambiguous in multi-branch organizations | RENAME to **Branch Manager** |
| Clinic Owner | Ambiguous, because the legal owner may not use the system | RENAME to **Organization Owner** (organization administrator; can delegate) |
| System Admin | Must **not** have clinical data access by default | RENAME to **Platform Administrator** |
| (missing) Platform Support Agent | Needed for support with controlled, audited access (break-glass) | ADD |
| (missing) System Scheduler | Time-based triggers: hold expiry, reminders, overdue checks | ADD (system actor) |
| (missing) E-invoice Provider | If e-invoices are required (see [02 L4](02-business-context-and-research.md#4-legal-and-regulatory-findings)) | ADD (deferred) |
| Map Service / OAuth / Email / SMS-Zalo / Storage / Payment / External Lab | Valid external actors. The External Laboratory is deferred; results are entered manually. | KEEP |

## 4. Revised actor list

### 4.1 Human actors

| ID | Actor | Type | Description | Typical role template |
|---|---|---|---|---|
| ACT-01 | Guest | Primary | Unauthenticated visitor: searches branches and services, views public profiles | – |
| ACT-02 | Pet Owner | Primary | Registered user who owns pets: books, pays, views records, grants sharing | `PET_OWNER` (platform scope) |
| ACT-03 | Authorized Caregiver | Primary | Registered user given scoped, per-pet rights by the owner (book, pick up, view) | Delegation, not a role |
| ACT-04 | Receptionist | Primary | Registration, booking, check-in, queue, handover | `RECEPTIONIST` |
| ACT-05 | Veterinarian | Primary | Examination, diagnosis, prescription, vaccination decision, lab ordering, verification | `VETERINARIAN` |
| ACT-06 | Veterinary Surgeon | Primary | A Veterinarian with surgery privilege: surgery approval, plan, operation record, discharge | `VETERINARIAN` + qualification `SURGERY` |
| ACT-07 | Veterinary Technician | Primary/Secondary | Vitals, sample collection, assisting, administration under order, recovery monitoring | `VET_TECH` |
| ACT-08 | Laboratory Technician | Primary | Sample receipt, result entry. Verification only if authorised. | `LAB_TECH` |
| ACT-09 | Groomer | Primary | Grooming assessment and execution | `GROOMER` |
| ACT-10 | Boarding Staff | Primary | Boarding check-in/out, daily care, housekeeping | `BOARDING_STAFF` |
| ACT-11 | Inventory Staff | Primary | Receipts, transfers, counts, adjustments, recalls | `INVENTORY_STAFF` |
| ACT-12 | Cashier | Primary | Invoices, payments, refund requests, shift closing | `CASHIER` |
| ACT-13 | Branch Manager | Primary | Branch configuration, rosters, approvals (refunds, adjustments, overrides), branch reports | `BRANCH_MANAGER` |
| ACT-14 | Organization Owner | Primary | Organization setup, branches, staff memberships, policies, consolidated reports | `ORG_OWNER` |
| ACT-15 | Platform Administrator | Primary | Tenant verification and suspension, reference data, platform configuration. **No default clinical data access.** | `PLATFORM_ADMIN` |
| ACT-16 | Platform Support Agent | Primary | Troubleshooting through time-boxed, audited break-glass access | `PLATFORM_SUPPORT` |

### 4.2 System and external actors

| ID | Actor | Type | Purpose | Interface |
|---|---|---|---|---|
| ACT-17 | Payment Gateway | Secondary | Online payment, callbacks, refunds | [EXT-01](08-external-interface-requirements.md) |
| ACT-18 | Email Service | Secondary | Transactional email | EXT-02 |
| ACT-19 | SMS / Zalo Messaging Provider | Secondary | OTP and notifications | EXT-03, EXT-04 |
| ACT-20 | OAuth Provider | Secondary | Social login | EXT-05 |
| ACT-21 | Map Service | Secondary | Geocoding and map display for discovery | EXT-06 |
| ACT-22 | Object Storage Service | Secondary | Documents and images | EXT-07 |
| ACT-23 | External Laboratory | Secondary (DEFERRED) | Out-sourced tests. MVP uses manual entry and attachments (FR-LAB-009). | EXT-08 |
| ACT-24 | System Scheduler | Primary (system) | Hold expiry, reminders, overdue detection, recall jobs | Internal |
| ACT-25 | E-invoice Provider | Secondary (DEFERRED, NEED VALIDATION) | Legal e-invoice issuance | EXT-09 |

**Actor counts:** 16 human and 9 system/external, 25 in total.

### 4.3 Generalisation

```plantuml
@startuml
left to right direction
actor "Staff Member" as Staff
actor "Veterinarian" as Vet
actor "Veterinary Surgeon" as Surg
actor "Veterinary Technician" as Tech
actor "Laboratory Technician" as Lab
actor "Receptionist" as Rec
actor "Cashier" as Cash
actor "Groomer" as Grm
actor "Boarding Staff" as Brd
actor "Inventory Staff" as Inv
actor "Branch Manager" as BM
actor "Organization Owner" as OO
actor "Registered User" as RU
actor "Pet Owner" as PO
actor "Authorized Caregiver" as CG
actor "Guest" as G
RU <|-- PO
RU <|-- CG
RU <|-- Staff
Staff <|-- Vet
Vet <|-- Surg
Staff <|-- Tech
Staff <|-- Lab
Staff <|-- Rec
Staff <|-- Cash
Staff <|-- Grm
Staff <|-- Brd
Staff <|-- Inv
Staff <|-- BM
BM <|-- OO
G ..> RU : registers
@enduml
```

> Note: `Organization Owner` inherits Branch Manager **administrative** permissions across all branches. It does **not** inherit clinical write permissions. A clinical write requires the `VETERINARIAN` role and a valid qualification (BR-SEC-004).

## 5. Actor Responsibility Matrix

R = responsible, A = approves, C = consulted, I = informed.

| Process | Owner | Caregiver | Recep. | Vet | Surgeon | Tech | LabTech | Groomer | Boarding | Inventory | Cashier | Branch Mgr | Org Owner |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Book / reschedule / cancel | R | R (if granted) | R | I | I | – | – | I | I | – | – | A (override) | – |
| Check-in / queue | I | I | R | I | – | C | – | C | C | – | – | – | – |
| Medical examination | C | – | – | R | – | C | – | – | – | – | – | – | – |
| Vaccination decision and administration | C | – | – | R/A | – | R (administer under order) | – | – | – | – | – | – | – |
| Prescription | I | – | – | R | R | – | – | – | – | – | – | – | – |
| Dispensing | I | – | – | R | – | R | – | – | – | C | R (OTC sale line) | – | – |
| Lab sample and result | I | – | – | A (verify, if configured) | – | R (collect) | R | – | – | – | – | – | – |
| Grooming | C (approve add-ons) | C | C | C (referral) | – | – | – | R | – | – | – | A (incident) | – |
| Boarding stay | C | C | R (reservation) | C | – | – | – | – | R | – | – | A (override) | – |
| Surgery | A (consent) | – | C | C | R/A | R (assist, monitor) | C | – | – | C | C | I | – |
| Inventory movements | – | – | – | – | – | – | – | – | – | R | – | A (adjustments) | I |
| Invoice and payment | R (pay) | – | C | – | – | – | – | – | – | – | R | A (discount over limit) | – |
| Refund | I | – | – | – | – | – | – | – | – | – | R (request) | A | A (over org threshold) |
| Staff and roles | – | – | – | – | – | – | – | – | – | – | – | R (branch) | R/A |
| Policies and pricing | – | – | – | C (clinical) | – | – | – | – | – | – | – | R (branch) | A |
| Tenant verification | – | – | – | – | – | – | – | – | – | – | – | – | C |

Platform Administrator: R for tenant verification and suspension and for reference data. Platform Support: R for troubleshooting through break-glass.

## 6. Role–Permission Matrix (role templates)

Legend:
- **F** full, within the scope.
- **W** write, limited to own assignments.
- **R** read.
- **R\*** read of administrative or summary data only. No clinical narrative.
- **–** none.
- **BG** break-glass only.

Scope: **O** = organization-wide, **B** = assigned branches.

| Permission group | PET_OWNER | RECEPTIONIST (B) | VETERINARIAN (B) | VET_TECH (B) | LAB_TECH (B) | GROOMER (B) | BOARDING_STAFF (B) | INVENTORY_STAFF (B) | CASHIER (B) | BRANCH_MANAGER (B) | ORG_OWNER (O) | PLATFORM_ADMIN | PLATFORM_SUPPORT |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Own account and pets | F | – | – | – | – | – | – | – | – | – | – | – | – |
| Customer and pet registry (org) | – | F | R/W | R | R | R | R | – | R | F | F | – | BG |
| Appointments / service orders | own pets | F | R/W | R/W | R | W | W | – | R | F | R | – | BG |
| Clinical records: read | own pets (finalized summaries) | R\* | R | R | R (lab) | R\* (alerts only) | R\* (alerts, care instructions) | – | – | R\* (configurable to R) | R\* (configurable to R) | – | BG |
| Clinical records: write/finalize | – | – | F | W (vitals, observations) | – | – | – | – | – | – | – | – | – |
| Prescribe | – | – | F | – | – | – | – | – | – | – | – | – | – |
| Dispense / administer | – | – | F | W (under order) | – | – | W (owner-provided meds per instructions) | – | – | – | – | – | – |
| Lab results: enter | – | – | F | W | F | – | – | – | – | – | – | – | – |
| Lab results: verify/release | own pets (read released) | – | F (if verifier) | – | F (if verifier privilege) | – | – | – | – | – | – | – | – |
| Surgery approve / record | consent | – | F (with `SURGERY` qualification) | W (monitoring) | – | – | – | – | – | – | – | – | – |
| Grooming records | own pets | R | R | – | – | F | R | – | – | R | R | – | BG |
| Boarding stays | own pets | F (reservation) | R | R | – | R | F | – | R | F | R | – | BG |
| Inventory transactions | – | – | W (consumption) | W (consumption) | W (consumption) | W (consumption) | W (consumption) | F | – | A (adjust approve) | R | – | BG |
| Invoices and payments | own (pay) | R | R | – | – | – | – | – | F | F | R | – | BG |
| Refund approval | – | – | – | – | – | – | – | – | – | A (≤ branch limit) | A | – | – |
| Price lists and policies | – | R | R | R | R | R | R | R | R | F (branch) | F | – | – |
| Staff, roles, memberships | – | – | – | – | – | – | – | – | – | F (branch, cannot grant ORG_OWNER) | F | – | – |
| Reports | own history | R (operational) | R (own workload) | – | – | – | – | R (stock) | R (cash) | F (branch) | F | platform metrics (non-PII) | – |
| Tenant lifecycle and reference data | – | – | – | – | – | – | – | – | – | – | request | F | R |
| Audit log | own access history | – | – | – | – | – | – | – | – | R (branch) | R (org) | R (platform events) | – |

The matrix is a **PROPOSED default template**. Organizations may restrict it. They may **widen** it only within the limits in BR-SEC-004 (NEED VALIDATION with pilot clinics, OQ-03).

## 7. Scope model and multi-role cases

| Case | Handling | Reference |
|---|---|---|
| One person has several roles at the same organization (e.g. Receptionist + Cashier + Groomer) | One membership with several role assignments. Effective permissions are the union **within the active organization context only**. | FR-AUTH-009, BR-SEC-003 |
| A veterinarian works at several branches of one organization | Membership with role scope = list of branches. Rosters per branch. | FR-STF-003 |
| A veterinarian works at several independent organizations | One User, separate memberships. The user switches the active organization. Data never mixes across contexts. | FR-AUTH-012, BR-SEC-001 |
| An employee resigns or access is revoked | Membership ended. Sessions in that context revoked immediately. Future assignments flagged for reassignment. Authored records stay attributed. | FR-STF-008, FR-AUTH-011, BR-SEC-006 |
| A pet owner is also a veterinary staff member | Same User, with owner context and staff context. Conflict-of-interest restriction on approving own discounts and refunds. Clinical self-treatment is flagged. | BR-SEC-009 |
| Several people care for one pet | One primary owner plus authorized caregivers with scoped, revocable delegations | FR-PET-007, BR-PET-003 |
| An owner uses several clinics | Each organization keeps its own customer file and clinical records. Cross-organization visibility only with owner consent. | FR-PET-011, BR-PET-005 |
| Pet ownership transfer | New owner gains owner rights from the transfer date. The previous owner loses access. Records created by organizations stay with those organizations. | FR-PET-008, BR-PET-002 |
| Platform Admin or Branch Manager access to medical records | Platform Admin: none (break-glass only, by Platform Support). Branch Manager and Org Owner: administrative summary by default. Full read only if the organization explicitly enables it (audited). Never write. | BR-SEC-004, BR-SEC-005 |
