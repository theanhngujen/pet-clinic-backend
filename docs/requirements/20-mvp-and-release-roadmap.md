# 20 – MVP and Release Roadmap

| Field | Value |
|---|---|
| Document ID | PHSMS-20 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [01 Vision & Scope](01-project-vision-and-scope.md), [05 FRs](05-functional-requirements/README.md), [16 RTM](16-traceability-matrix.md), [19 Decisions](19-assumptions-and-open-questions.md#3-decision-log) |

This roadmap orders releases by **dependency and value**. It contains **no time or cost estimates**, and assumes one AI-assisted backend developer.

## 1. Full product vs MVP vs future

| Layer | Content |
|---|---|
| **Full product** | The 20 modules, 222 FRs and six service groups described in [05](05-functional-requirements/README.md). |
| **MVP (R1)** | A vet clinic (one or more branches) can run its daily work in PHSMS: accounts, organization and branches, staff, pets, services and prices, appointments and walk-ins, medical exam, vaccination, prescription and dispensing, basic inventory, invoicing and payment, notifications, basic reports. |
| **Future** | R2 (grooming, boarding, laboratory, customer experience, Zalo, e-invoice), R3 (advanced surgery), R4 (enhancements). |

## 2. Releases

FR counts include the R2 custom-role decision (Q45).

| Release | Theme | Modules (FR count in this release) | MUST | SHOULD | COULD | WONT | Total |
|---|---|---|---|---|---|---|---|
| **R1 – MVP** | Core platform + medical and preventive care | AUTH 12, ORG 9, PET 12, STF 8, RES 5, SVC 7, APT 17, MED 13, VAC 12, RX 6, INV 14, PAY 14, NOT 7, RPT 7, ADM 6 | 114 | 35 | 0 | 0 | 149 |
| **R2** | Grooming, boarding, laboratory, customer experience | AUTH 1, GRM 9, HTL 14, LAB 11, CX 4, APT 1, PAY 2, PET 1, INV 1, ORG 1, RX 1, RPT 1, SVC 1, ADM 2 | 29 | 16 | 5 | 0 | 50 |
| **R3** | Advanced surgery | SUR 18 | 17 | 1 | 0 | 0 | 18 |
| **R4** | Enhancements | SVC-007 promotions, PET-014 QR passport, LAB-010 result trends, CX-005 loyalty, CX-006 membership tiers | 0 | 0 | 4 | 1 | 5 |
| **Total** | | | 160 | 52 | 9 | 1 | 222 |

MoSCoW is applied **within** each release. A SHOULD FR in R1 may move to a later release without breaking the release goal. A MUST FR may not.

## 3. Mapping to the proposed Phases 1–5

| Proposed phase | Content | Release | Adjustment and reason |
|---|---|---|---|
| Phase 1 – Core Platform | Accounts, branches, staff, pets, services, booking, resources, inventory, basic payment | R1 | Unchanged. |
| Phase 2 – Medical & Preventive Care | Vaccination, exam, prescription, laboratory, health records | R1 (exam, vaccination, prescription, records) and R2 (laboratory) | **Merged with Phase 1** (DEC-07): a vet clinic cannot use booking and payment without clinical records. **Laboratory moved to R2** (DEC-19): it adds sample, verification and correction workflows to an already large R1. In R1, external or in-house lab reports can be attached to the encounter as documents (FR-MED-009). |
| Phase 3 – Grooming & Boarding | Spa, hotel, capacity, care logs, dynamic pricing | R2 | Unchanged. Dynamic pricing is limited to the rule-based pricing in FR-SVC-* (no automatic demand pricing). |
| Phase 4 – Advanced Surgery | Pre-op, indication, consent, OR, team, surgery, recovery | R3 | Unchanged. Depends on R1 (encounter, Rx, inventory, quotation) and R2 (laboratory results for readiness). |
| Phase 5 – Product Enhancements | Advanced utilities, optimisation, integrations, reports | R2 (integrations: Zalo, e-invoice) and R4 (utilities) | Integrations with high value for Vietnamese clinics are brought forward to R2, subject to OQ-16 and the e-invoice research ([02](02-business-context-and-research.md#4-legal-and-regulatory-findings)). |

## 4. Dependency rationale

```mermaid
flowchart LR
  AUTH --> ORG --> STF --> RES
  ORG --> SVC --> APT
  RES --> APT
  PET --> APT
  APT --> MED --> RX
  APT --> VAC
  INV --> VAC
  INV --> RX
  APT --> PAY
  MED --> LAB
  APT --> GRM
  RES --> HTL
  PAY --> HTL
  MED --> SUR
  LAB --> SUR
  PAY --> SUR
  NOT -.-> APT
```

- APT, PAY and INV are shared by all six service groups. They must be stable before R2 and R3 modules are added.
- SUR depends on LAB (readiness checks use lab results) and on PAY (quotations and deposits). It therefore comes last of the service groups.
- HTL depends on date-range capacity in RES and on deposits in PAY.

## 5. Three delivery scenarios

| Scenario | Goal | Scope | Notes |
|---|---|---|---|
| **Student / academic project** | Demonstrate the design end to end | R1 MUST FRs for one organization and one branch, plus one R2 service group (for example, grooming) to show the shared order model. External integrations simulated. | Multi-tenancy rules still apply in the data design so the model stays valid. |
| **MVP for pilot clinics** | Validate the problem hypotheses (OQ-01) | All of R1 (MUST + SHOULD as the Product Owner chooses). Cash and bank transfer as payment; one online payment provider (selection under OQ-15). | Success measured by AC-REL-03 and the KPIs in [01](01-project-vision-and-scope.md). |
| **Commercial product** | Sell to multi-branch clinics and service centres | R1 + R2, then R3 for clinics with surgical capability. Legal review completed (AC-REL-05, AC-REL-09). | Requires decisions on hosting (OQ-14) and SaaS billing (OQ-12). |

## 6. Items explicitly not in any release

These items are recorded in [01 – out of scope](01-project-vision-and-scope.md#6-out-of-scope-reviewed):

- Non-surgical inpatient care (OQ-05).
- AI medical advice (DEC-13).
- Online self-booking of surgery (DEC-14).
- Platform-held customer funds (DEC-03).
- Offline mode (ASM-09).

## Approved backend decisions

### Q05

**First working slice.** Deliver a complete clinic journey incrementally: account and clinic setup, staff, customer and pet, appointment, check-in, exam, prescription, dispensing, payment and history. This is the first integration milestone within the R1 roadmap.
