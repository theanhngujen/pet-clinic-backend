# 18 – Risk Register

| Field | Value |
|---|---|
| Document ID | PHSMS-18 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [19 Assumptions & Open Questions](19-assumptions-and-open-questions.md), [20 Roadmap](20-mvp-and-release-roadmap.md), [17 Security & Privacy](17-security-and-privacy.md) |

**Scales:**

- **Probability (P)** and **Impact (I):** 1 (low) to 3 (high).
- **Severity = P × I:** 1–2 Low, 3–4 Medium, 6–9 High.

The ratings are analyst judgement and are not measured.

| ID | Risk | Category | P | I | Severity | Mitigation | Related | Owner | Status |
|---|---|---|---|---|---|---|---|---|---|
| RSK-01 | The competitor scan is incomplete, so differentiation may be overstated. | Market | 2 | 2 | Medium (4) | A structured competitor review before committing the R2/R3 scope | [02](02-business-context-and-research.md#2-market-context), OQ-01 | Product Owner | Open |
| RSK-02 | Problem hypotheses are not validated, so the product may solve the wrong problems. | Market | 2 | 3 | High (6) | Pilot interviews; build R1 for 2–3 pilot clinics first | ASM-01..05, OQ-01 | Product Owner | Open |
| RSK-03 | The scope (six service groups, 20 modules) is too large for the team and time available. | Delivery | 3 | 3 | High (9) | Strict release slicing (R1–R4); MoSCoW within each release; scope freeze per release | [20](20-mvp-and-release-roadmap.md), DEC-07 | Product Owner | Open |
| RSK-04 | A cross-tenant data leak, caused by a missing organization filter or a wrong permission check. | Security / privacy | 2 | 3 | High (6) | Tenant scoping enforced centrally; automated isolation tests; audit logs | BR-SEC-001, NFR-SEC, THR-01 | Solution Architect | Open |
| RSK-05 | Non-compliance with the Personal Data Protection law (Law 91/2025, Decree 356/2025): consent, data subject rights, cross-border transfer. | Legal | 2 | 3 | High (6) | Legal review before go-live; consent records; DSR workflow; hosting decision | OQ-14, NFR-PRV-* | Legal advisor | Open |
| RSK-06 | Double booking or kennel overbooking under concurrent requests. | Technical | 2 | 3 | High (6) | Atomic holds; concurrency tests (NFR-CON-01) | BR-SCH-001, BR-HTL-001, SC-21 | Solution Architect | Open |
| RSK-07 | A wrong pet merge or ownership transfer exposes or mixes clinical records. | Data integrity | 2 | 3 | High (6) | Merge confirmation by the owner; reversible merge window; audit | DEC-02, FR-PET-012, SC-37 | Business Analyst | Open |
| RSK-08 | Payment callbacks are lost, duplicated or arrive after the hold expired, leaving money without service. | Financial | 2 | 3 | High (6) | Idempotent callbacks; status polling; auto-refund path; daily reconciliation | BR-FIN-003, BR-FIN-008, SC-24, SC-25 | Solution Architect | Open |
| RSK-09 | Stock records drift from physical stock (use not recorded, wrong units). | Operational | 3 | 2 | High (6) | Base-unit ledger; deduct on use; stock counts with variance approval | DEC-08, FR-INV-* | Inventory lead (pilot) | Open |
| RSK-10 | Legal requirements for drugs, rabies reporting, records retention and e-invoices are unknown or change. | Legal | 3 | 2 | High (6) | Configurable rules; legal review per release; keep items NEED VALIDATION | OQ-08, OQ-09, OQ-10, [02](02-business-context-and-research.md#4-legal-and-regulatory-findings) | Legal advisor | Open |
| RSK-11 | Surgical consent captured electronically is not legally valid. | Legal / clinical | 2 | 3 | High (6) | Legal opinion before R3; support printed and signed forms as a fallback | OQ-04, FR-SUR-005 | Legal advisor | Open |
| RSK-12 | Staff do not adopt the system at busy times and fall back to paper. | Adoption | 2 | 3 | High (6) | Fast reception flows; walk-in in few steps; training; pilot feedback loop | NFR-USA-*, ASM-05 | Product Owner | Open |
| RSK-13 | Dependence on third parties (payment, SMS, Zalo, e-invoice) whose terms are unknown. | Vendor | 2 | 2 | Medium (4) | Adapter pattern per provider; manual fallbacks (cash, bank transfer) | OQ-15, OQ-16, EXT-* | Solution Architect | Open |
| RSK-14 | Misuse of support access (break-glass) to clinic data. | Security | 1 | 3 | Medium (3) | Owner approval; time-boxed read-only grants; audit visible to the owner | FR-ADM-004, BR-SEC-005, SC-35 | Platform Administrator | Open |
| RSK-15 | Clinical safety: the system is seen as giving medical advice, or wrong defaults lead to harm. | Clinical | 1 | 3 | Medium (3) | No medical defaults (ASM-11); no AI clinical decisions (DEC-13); vet confirms every clinical action | BR-MED-*, DEC-13 | Veterinary advisor | Open |
| RSK-16 | The owner app has little value until enough clinics use the platform (B2B2C cold start). | Market | 3 | 2 | High (6) | B2B-first (DEC-06); owner features tied to the clinic the owner already visits | DEC-06 | Product Owner | Open |
| RSK-17 | Internet outages at a branch stop reception and payment. | Operational | 2 | 2 | Medium (4) | Retry-safe UI; printed day schedule; offline mode considered later | ASM-07, ASM-09 | Solution Architect | Open |
| RSK-18 | Data loss from an infrastructure failure or a deletion mistake. | Technical | 1 | 3 | Medium (3) | Backups, restore tests, DR targets | NFR-BKP-*, NFR-DR-* | Solution Architect | Open |

**Risk count:** 18 (High: 12, Medium: 6, Low: 0).
