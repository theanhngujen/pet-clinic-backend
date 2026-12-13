# 19 – Assumptions, Decisions and Open Questions

| Field | Value |
|---|---|
| Document ID | PHSMS-19 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [01 Vision & Scope](01-project-vision-and-scope.md), [02 Business Context](02-business-context-and-research.md), [18 Risk Register](18-risk-register.md), [22 Review Report](22-requirements-review-report.md) |

## 1. Purpose

This document holds three registers:

- **Assumptions** (§2): things taken as true without evidence.
- **Decisions** (§3): choices made during the analysis, with their rationale.
- **Open questions** (§4): items that need a stakeholder, legal or clinical answer.

The [interview baseline](backend-decisions.md) records product owner approval on 2026-12-11. Unresolved clinical, legal, vendor and pilot assumptions retain their individual status.

## 2. Assumption Register

| ID | Assumption | Basis | Impact if wrong | Validation method | Owner | Status |
|---|---|---|---|---|---|---|
| ASM-01 | Clinics book through phone calls and chat apps (Zalo, Facebook), which causes double bookings, missed appointments and no reliable no-show history (PRB-01). | General domain knowledge; not measured in Vietnam | Booking features (APT, RES) give less value; scope may shrink | Interviews and observation at 5+ clinics (OQ-01) | Product Owner | NEED VALIDATION |
| ASM-02 | Pets arrive at a second clinic without verifiable history, and owners want one record that they control and will consent to share (PRB-02). | Hypothesis | Cross-org sharing (FR-PET-011) loses priority | Owner survey and pilot usage | Product Owner | NEED VALIDATION |
| ASM-03 | Preventive follow-ups depend on staff memory, and vaccine and drug batches are tracked manually (PRB-03, PRB-04). | Hypothesis | Reminder and batch-tracking features (VAC, INV) are over-built | Clinic interviews; review of current stock records | Business Analyst | NEED VALIDATION |
| ASM-04 | Multi-service visits, boarding and surgery are billed and documented manually, which causes revenue leakage and disputes; deposits and reminders reduce no-shows (PRB-05, PRB-06). | Hypothesis; no Vietnamese data found | The integrated order model (DEC-04) and deposit features (FR-PAY-008) give less value than expected | Pilot measurement of disputes and no-show rate | Product Owner | NEED VALIDATION |
| ASM-05 | Multi-branch chains want a consolidated view, and clinics will pay for and train staff on a subscription product (PRB-07). | Hypothesis; competitor products exist ([02](02-business-context-and-research.md#2-market-context)) | Adoption risk; go-to-market changes | Pilot agreement and willingness-to-pay interviews | Organization sponsor | NEED VALIDATION |
| ASM-06 | Adopt pilot and commercial sizing targets in SRS 07 §1 (Q31). | Product owner planning targets | Re-size capacity using measured demand | Load and pilot measurements | Solution Architect | CONFIRMED targets |
| ASM-07 | Each branch has a stable internet connection during working hours, and staff use a computer or tablet at reception and in clinical rooms. | Common for urban clinics | Usability and availability need offline support | Site visits | Business Analyst | NEED VALIDATION |
| ASM-08 | Each organization has its own payment merchant account, or can open one with a provider (DEC-03). | Payment law requires an intermediary licence for collecting on behalf of others ([02 L5](02-business-context-and-research.md#4-legal-and-regulatory-findings)) | Online payment is delayed; cash and bank transfer remain | Discussions with payment providers (OQ-15) | Product Owner | NEED VALIDATION |
| ASM-09 | Offline mode is not required for the MVP. The UI must tolerate retries without creating duplicates. | Assumption to limit scope | Clinics with unstable internet cannot work | Pilot feedback | Product Owner | PROPOSED |
| ASM-10 | Clinic staff can read English drug names and clinical terms; the UI is Vietnamese with English as a second language. | Common practice in Vietnamese vet clinics (not verified) | Terminology localisation effort increases | Clinic interviews | Business Analyst | NEED VALIDATION |
| ASM-11 | Each clinic defines its own vaccination protocols, lab reference ranges and price lists. The platform provides no medical defaults. | Avoids fabricating medical parameters | Clinics need onboarding help to configure | Pilot onboarding | Product Owner | PROPOSED |
| ASM-12 | The organization (not the platform) is responsible for the clinical content it records and for compliance with veterinary practice rules. | Platform is a tool; legal review needed | Platform liability exposure | Legal review | Legal advisor | NEED VALIDATION |

## 3. Decision Log

| ID | Decision | Alternatives considered | Rationale | Consequences | Related | Status |
|---|---|---|---|---|---|---|
| DEC-01 | **Multi-tenant model.** Tenant = Organization; Branch is a sub-scope inside the tenant. User identity, Pet identity, consents and reference data are platform-level. | Tenant = Branch; separate database per clinic | Matches how chains operate; one owner account serves several clinics; isolation is enforced at the organization boundary | Every query is organization-scoped; cross-org access only via consent ([17 §2](17-security-and-privacy.md#2-multi-tenancy-model-dec-01)) | BR-SEC-001, FR-ORG-001 | CONFIRMED |
| DEC-02 | **Pet identity is platform-level**, with clinical records owned by the organization that created them. A clinic may create an unclaimed pet that the owner later claims or merges. | Pet per organization (duplicates); fully shared records | Enables continuity and owner control without exposing one clinic's records to another without consent | Merge and claim flows are needed (FR-PET-002, FR-PET-012); merge mistakes are a risk (RSK-07) | BR-PET-001, BR-DAT-012 | CONFIRMED |
| DEC-03 | **The organization is the merchant of record.** Payments go to each organization's own merchant account; the platform does not hold customer money. | Platform collects and pays out | Avoids the intermediary payment licence ([02 L5](02-business-context-and-research.md#4-legal-and-regulatory-findings)) | Per-organization gateway credentials; no platform wallet | BR-FIN-009, EXT-01 | PROPOSED |
| DEC-04 | **Appointment model:** Appointment (intent) + AppointmentItem → ServiceOrder (visit) + ServiceOrderItem, with StaffAssignment and ResourceReservation. | One flat "booking" record per service | Handles multi-service visits, walk-ins and unplanned items with one model | All six service groups share the order and billing path | FR-APT-*, SM-01..SM-04 | CONFIRMED |
| DEC-05 | **Surgery boundary:** post-operative recovery and discharge are inside SurgeryCase. Non-surgical inpatient observation is out of scope. Emergency surgery has its own path. | Full inpatient module; no recovery at all | Surgery is in scope and needs recovery; full hospitalisation is a large separate domain | Transfers out are needed (FR-SUR-016); OQ-05 stays open | [01 §4.1](01-project-vision-and-scope.md#41-boundary-surgery-recovery-inpatient-care-and-emergency) | PROPOSED |
| DEC-06 | **B2B-first go-to-market** inside a B2B2C design: clinics are the paying customers; owner features support clinic use first. | Consumer-first app | Clinics bring the owners; owner value depends on clinic adoption | Owner app features in R1 are limited to booking, records view and payments | [01 §3](01-project-vision-and-scope.md) | PROPOSED |
| DEC-07 | **Release plan:** the user's proposed Phase 1 (core) and Phase 2 (medical/vaccination) are merged into R1, because a clinic cannot use the core without clinical records. | Keep five separate phases | A core without exam and vaccination has no usable value for a vet clinic | R1 is larger; see [20](20-mvp-and-release-roadmap.md) | – | PROPOSED |
| DEC-08 | **Inventory is an append-only ledger in base units; stock is deducted on actual use**, not at booking. Reservations are soft. Returned items do not go back to stock automatically. | Deduct at booking or at invoice | Clinical reality: what was used is known only after the procedure | Reconciliation between use and invoice is needed (FR-INV-007) | BR-INV-001..003 | CONFIRMED |
| DEC-09 | **A deposit is a Payment with purpose DEPOSIT**, allocated to the appointment, quotation or invoice. No separate Deposit entity. | Separate Deposit entity | One money path; simpler refunds and reconciliation | Allocation rules (BR-FIN-007) | FR-PAY-008 | PROPOSED |
| DEC-10 | **Clinical records are immutable after finalization**; corrections are addenda that create a new version with a reason. | Editable records with an audit log | Medical-legal defensibility and trust in shared records | Version views and "superseded" markers are needed | BR-MED-002, SM-06 | CONFIRMED |
| DEC-11 | **Architecture direction: modular monolith** with clear module boundaries; no microservices for their own sake. | Microservices from the start | Team size and the MVP do not justify distributed complexity | Modules must communicate through defined interfaces (NFR-MNT) | [07](07-non-functional-requirements.md) | CONFIRMED |
| DEC-12 | **Notification channels:** in-app and email in R1; SMS for critical messages only; Zalo in R2 after terms are clarified. | Zalo in R1 | Zalo template and commercial terms are unknown (OQ-16) | Owners without the app or email receive only critical SMS in R1 | FR-NOT-*, EXT-03, EXT-04 | PROPOSED |
| DEC-13 | **An AI chatbot for medical advice is WONT.** AI may only support staff (for example, drafting summaries) and never replaces a veterinarian's decision. | Symptom checker for owners | Clinical and legal risk; no validated model | Future AI items are marked COULD/WONT with human review | [05 README](05-functional-requirements/README.md) | PROPOSED |
| DEC-14 | **No online self-booking of surgery.** Owners may request a consultation; surgery is scheduled by the clinic after assessment. | Online surgery booking | Surgery needs assessment, consent and a quotation first | FR-SUR-001 starts from a vet request | UC-SUR-01 | PROPOSED |
| DEC-15 | **Owner-entered or external records are UNVERIFIED** until a clinic verifies them, and are shown with that label. | Treat as equal to clinic records | Prevents false vaccination evidence | Verification workflow (FR-VAC-010) | BR-VAC-008 | PROPOSED |
| DEC-16 | **A separate ServiceTask entity is rejected.** ServiceOrderItem + StaffAssignment cover the work unit. | Task entity per step | Avoids a duplicate lifecycle | Checklists live inside the domain record (for example, GroomingRecord) | [12](12-conceptual-domain-model.md) | PROPOSED |
| DEC-17 | **No overbooking of boarding kennels.** Capacity is a hard limit per kennel type. | Allow overbooking with a waitlist | Animal welfare and safety | Waitlist only; extensions may require moving kennels | BR-HTL-001 | PROPOSED |
| DEC-18 | **"Veterinary Surgeon" is a qualification (SURGERY) on a Veterinarian**, not a separate role. | Separate role | One person, one role set; the qualification gates surgical actions | Qualification validity checks (BR-SUR-*) | [03](03-stakeholders-and-actors.md) | PROPOSED |
| DEC-19 | **Laboratory (LAB) is delivered in R2**, although the proposed Phase 2 includes it. In R1, lab reports are attached to the encounter as documents. | Lab in R1 | R1 is already the largest release; lab adds sample, verification and correction workflows that the core clinic flow does not need on day one | Structured lab data and lab-based surgery readiness start in R2 | [20](20-mvp-and-release-roadmap.md), FR-MED-009 | PROPOSED |

## 4. Open Questions Register

| ID | Question | Why it matters | Affected items | Who should answer | Needed by | Status |
|---|---|---|---|---|---|---|
| OQ-01 | What do clinics and owners in Vietnam actually do today, and which problems hurt most? | All problem statements are hypotheses (ASM-01..05) | Priorities, MVP scope | Product Owner with pilot clinics | Before R1 scope freeze | NEED VALIDATION |
| OQ-02 | When an owner shares records with another clinic, does the originating clinic also need to agree, or is the owner's consent enough? | PDP law and veterinary practice; ownership of clinical notes | FR-PET-011, BR-PET-005, SC-29 | Legal advisor | Before R1 | NEED VALIDATION |
| OQ-03 | Default clinical reading across branches | Continuity and scope | BR-SEC-004 | Product Owner | R1 | RESOLVED Q47: organization-wide for vets, configurable narrower |
| OQ-04 | Are electronic signatures and recorded verbal consent legally valid for surgical consent in Vietnam? Is the clinical-necessity path acceptable? | Surgery cannot proceed without valid consent | FR-SUR-005, FR-SUR-012, SC-36 | Legal advisor | Before R3 | NEED VALIDATION |
| OQ-05 | Is non-surgical inpatient observation (hospitalisation) needed, and in which release? | Currently out of scope (DEC-05) | Scope, SM-16 | Pilot clinics | Before R3 | NEED VALIDATION |
| OQ-06 | Which diagnosis coding should be used: free text, a clinic list or a standard veterinary terminology? | Reporting and referral exchange | FR-MED-*, NFR-INT-03 | Veterinary advisor | Before R1 | NEED VALIDATION |
| OQ-07 | What is the legal procedure for an animal that is not picked up from boarding? | Disposition must follow the law | FR-HTL-013, BR-HTL-009, SC-18 | Legal advisor | Before R2 | NEED VALIDATION |
| OQ-08 | What must a clinic report to authorities for rabies vaccination and adverse events, in what format and to whom? | Law on Animal Husbandry 2018 Art. 66; TT 07/2016 | FR-VAC-*, BR-VAC-* | Legal and veterinary advisors | Before R1 | NEED VALIDATION |
| OQ-09 | What rules apply to prescription-only and controlled veterinary drugs (prescription format, record keeping)? | Not researched | FR-RX-*, BR-RX-* | Veterinary regulatory advisor | Before R1 | NEED VALIDATION |
| OQ-10 | How long must clinical, financial and audit records be kept? | Retention and deletion design | BR-DAT-*, NFR-PRV, [13](13-data-dictionary.md) | Legal advisor | Before R1 | NEED VALIDATION |
| OQ-11 | Which authoritative, updatable source should provide the administrative address structure after the 2025 changes? | Address data quality | NFR-LOC-03 | Business Analyst | Before R1 | NEED VALIDATION |
| OQ-12 | Will the platform bill organizations for subscriptions inside the product? | Currently out of scope | Scope | Organization sponsor | Before R2 | NEED VALIDATION |
| OQ-13 | May the responsible surgeon also be responsible for anaesthesia monitoring? | Clinic policy and safety | BR-SUR-* team rule | Veterinary advisor | Before R3 | NEED VALIDATION |
| OQ-14 | Where will data be hosted (Vietnam or abroad), and what cross-border transfer obligations apply? | PDP law compliance | NFR-PRV-05 | Legal advisor, Solution Architect | Before R1 go-live | NEED VALIDATION |
| OQ-15 | Which payment provider(s) will be integrated, and do they support per-merchant credentials and refunds by API? | DEC-03; refund flows | EXT-01, FR-PAY-007, FR-PAY-010 | Product Owner | Before R1 | NEED VALIDATION |
| OQ-16 | What are Zalo's commercial and technical terms for template notifications? | Main owner channel in Vietnam | EXT-04, DEC-12 | Product Owner | Before R2 | NEED VALIDATION |
