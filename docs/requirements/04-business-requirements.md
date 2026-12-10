# 04 – Business Requirements

| Field | Value |
|---|---|
| Document ID | PHSMS-04 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [01 Vision & Scope](01-project-vision-and-scope.md), [05 Functional Requirements](05-functional-requirements/README.md), [16 Traceability](16-traceability-matrix.md) |

## 1. Business objectives

| ID | Objective | Related problem | KPI |
|---|---|---|---|
| BO-01 | Make booking reliable and convenient. Reduce double bookings and no-shows. | PRB-01 | KPI-01, KPI-02 |
| BO-02 | Digitise each branch's day-to-day work from arrival to handover and billing | PRB-01, PRB-05 | KPI-06 |
| BO-03 | Keep an accurate, auditable, long-term health record for each pet, with owner-controlled sharing | PRB-02 | – |
| BO-04 | Improve compliance with preventive care (vaccination, parasite control) | PRB-03 | KPI-03 |
| BO-05 | Control inventory by batch and expiry. Support recalls. Reduce losses. | PRB-04 | KPI-04 |
| BO-06 | Produce accurate, transparent bills and reconcile payments | PRB-05 | KPI-05 |
| BO-07 | Handle high-risk services (surgery, boarding) safely with consent, quotation and handover records | PRB-06 | – |
| BO-08 | Run a secure multi-tenant platform for independent organizations and multi-branch chains | PRB-07 | – |
| BO-09 | Give managers visibility of operations, revenue, stock and workload | PRB-07 | – |

## 2. Business requirements

Each business requirement (BREQ) is realised by functional requirements (FR). The full mapping is in [16 Traceability](16-traceability-matrix.md).

| ID | Business requirement | Objective | Realised by (modules) | Status |
|---|---|---|---|---|
| BREQ-01 | Organizations can onboard themselves, be verified and run several branches with their own policies | BO-08 | ORG, ADM | PROPOSED |
| BREQ-02 | Staff access is controlled by role, organization and branch, and revoked when employment ends | BO-08 | AUTH, STF | PROPOSED |
| BREQ-03 | Owners can manage pet profiles and authorize caregivers. Ownership changes are traceable. | BO-03 | PET | PROPOSED |
| BREQ-04 | Owners and staff can book one or more services for a pet against real availability of staff and resources | BO-01 | APT, RES, STF, SVC | PROPOSED |
| BREQ-05 | Each visit is tracked from check-in to completion, including unplanned and partially performed services | BO-02 | APT | PROPOSED |
| BREQ-06 | Veterinarians document examinations, diagnoses, procedures and follow-ups in a record that cannot be altered without trace | BO-03 | MED | PROPOSED |
| BREQ-07 | Vaccinations follow clinic-defined protocols with screening, batch traceability and reminders | BO-04 | VAC, INV, NOT | PROPOSED |
| BREQ-08 | Prescriptions are issued and dispensed (fully or partially) with stock deducted exactly once | BO-03, BO-05 | RX, INV | PROPOSED |
| BREQ-09 | Grooming is performed with assessment, approved add-ons, incident handling and controlled handover | BO-02 | GRM | PROPOSED |
| BREQ-10 | Boarding capacity is sold by date range without overbooking. Stays are documented daily and billed on actual use. | BO-02, BO-07 | HTL, RES, PAY | PROPOSED |
| BREQ-11 | Laboratory tests are ordered, sampled, resulted, verified and released, with corrections traceable | BO-03 | LAB | PROPOSED |
| BREQ-12 | Surgery can proceed only after approval, accepted quotation, valid consent and a completed readiness checklist. Recovery and discharge are documented. | BO-07 | SUR, PAY | PROPOSED |
| BREQ-13 | Stock is tracked by batch and expiry with FEFO, counts, adjustments, transfers and recalls | BO-05 | INV | PROPOSED |
| BREQ-14 | Quotations, invoices, deposits, payments and refunds are consistent, idempotent and independent of clinical status | BO-06 | PAY | PROPOSED |
| BREQ-15 | Owners and staff receive timely reminders and alerts on the channels they choose | BO-01, BO-04 | NOT | PROPOSED |
| BREQ-16 | Managers see branch and organization reports and can export them | BO-09 | RPT | PROPOSED |
| BREQ-17 | Personal and clinical data are processed lawfully and audited. Data subject requests are supported. | BO-03, BO-08 | ADM, AUTH, PET | PROPOSED, NEED VALIDATION (legal) |
| BREQ-18 | Owners can rate services and raise complaints. Organizations can respond. | BO-01 | CX | PROPOSED |

## 3. Business service model

```mermaid
flowchart LR
  subgraph Owner side
    O[Pet Owner / Caregiver]
  end
  subgraph Organization
    direction TB
    B1[Branch]
    SVC[Service catalogue & price lists]
    ST[Staff & resources]
  end
  O -- discovers / books --> B1
  B1 -- offers --> SVC
  B1 -- runs on --> ST
  B1 -- produces --> REC[(Org-owned records:\nclinical, grooming, boarding,\nfinancial)]
  O -- consents to share --> REC
  REC -- owner-visible summaries --> O
  B1 -- bills, merchant of record --> PAYM[Payments]
  O -- pays --> PAYM
```

## 4. Business process overview

| ID | Process | Description | Workflow |
|---|---|---|---|
| BP-01 | Book and visit | Book → hold → confirm → check in → service order → perform items → complete → invoice → pay → handover | [service-workflow](09-business-workflows/service-workflow.md) |
| BP-02 | Preventive care cycle | Plan → remind → screen → vaccinate → observe → next due | [vaccination-workflow](09-business-workflows/vaccination-workflow.md) |
| BP-03 | Clinical care | Intake → encounter → diagnose → order (lab, Rx, procedure, surgery) → finalize → follow-up | [medical-workflow](09-business-workflows/medical-workflow.md) |
| BP-04 | Grooming | Assess → confirm price → groom → add-ons → handover | [grooming-workflow](09-business-workflows/grooming-workflow.md) |
| BP-05 | Boarding | Reserve → eligibility → check in → daily care → extend → check out | [boarding-workflow](09-business-workflows/boarding-workflow.md) |
| BP-06 | Laboratory | Order → sample → result → verify → release → correct | [laboratory-workflow](09-business-workflows/laboratory-workflow.md) |
| BP-07 | Surgery | Request → pre-op → plan → approve → quote → consent → schedule → readiness → operate → recover → discharge | [surgery-workflow](09-business-workflows/surgery-workflow.md) |
| BP-08 | Supply and money | Receive → reserve → consume → count; quote → invoice → pay → refund → reconcile | [payment-inventory-workflow](09-business-workflows/payment-inventory-workflow.md) |
