# 01 – Project Vision and Scope

| Field | Value |
|---|---|
| Document ID | PHSMS-01 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [02 Business Context](02-business-context-and-research.md), [04 Business Requirements](04-business-requirements.md), [19 Assumptions & Decisions](19-assumptions-and-open-questions.md), [20 MVP & Roadmap](20-mvp-and-release-roadmap.md) |

## 1. Vision statement

PHSMS is a multi-tenant platform. Veterinary clinics, veterinary hospitals and pet-care centres in Vietnam use it to run day-to-day operations: booking, clinical records, preventive care, grooming, boarding, laboratory, surgery, inventory and billing. Pet owners use a companion portal to book services, receive reminders and keep one longitudinal health record for each pet. They decide who can see that record.

## 2. Problem statements (product hypotheses – NEED VALIDATION)

The problems below are hypotheses. None has been validated with clinics or owners (see [ASM-01..ASM-05](19-assumptions-and-open-questions.md#2-assumption-register)).

| ID | Problem hypothesis | Affected stakeholder | Evidence status |
|---|---|---|---|
| PRB-01 | Clinics book by phone, Zalo or Facebook messages, which causes double bookings, missed appointments and no reliable no-show history. | Receptionist, Clinic | Hypothesis. Spa software vendors report similar booking-loss problems for paper and Excel based shops ([02 §3](02-business-context-and-research.md)). |
| PRB-02 | Health records are kept in paper booklets or tools that do not talk to each other. A pet visiting a second clinic arrives without verifiable history. | Veterinarian, Owner | Hypothesis |
| PRB-03 | Vaccination and parasite-control follow-ups depend on staff memory, so preventive revenue and compliance are lost. | Clinic, Owner | Hypothesis |
| PRB-04 | Vaccine and drug batches, expiry dates and recalls are tracked manually, which creates safety and wastage risk. | Clinic, Inventory Staff | Hypothesis |
| PRB-05 | Multi-service visits (exam + vaccine + grooming) and boarding stays are billed manually, which causes revenue leakage and disputes. | Cashier, Owner | Hypothesis |
| PRB-06 | High-risk services (surgery, boarding) lack structured consent, quotation and handover records, which exposes clinics to disputes. | Clinic Owner, Surgeon | Hypothesis |
| PRB-07 | Multi-branch chains have no consolidated view of revenue, stock and staff workload. | Organization Owner | Hypothesis |

## 3. Business model assessment

### 3.1 Two products in one

The proposal combines two different products:

| Aspect | Booking / discovery marketplace (B2C side) | Practice management system, PMS (B2B side) |
|---|---|---|
| Primary customer | Pet owner | Clinic / organization |
| Who pays | Usually the clinic (commission or listing fee) | The clinic (subscription) |
| Core value | Discovery, convenience, reminders | Operational control, records, billing, stock |
| Critical success factor | Network effect: enough clinics with **real-time accurate availability** | Daily-use depth: fast front desk, reliable records |
| Main risk | Cold start: owners do not come without clinics and clinics do not join without owners | Switching cost; competition with spreadsheets and low-cost POS tools |

### 3.2 Assessment

1. **The marketplace depends on the PMS.** Online booking is only trustworthy if the clinic's real calendar, staff rosters and resources live in the system. If a clinic does not run its operations in PHSMS, online availability will be wrong. Online booking is therefore a feature that a working PMS makes possible. It should not be built as a standalone product.
2. **Recommendation (DEC-06, PROPOSED): B2B-first, owner portal as a companion.** In the MVP each clinic invites its own clients to the owner portal, where they book with that clinic, see their pets' records and receive reminders. Public cross-clinic discovery (search and map) is kept but rated SHOULD/COULD. It becomes valuable only once enough verified clinics exist.
3. **Cross-clinic health record is the main differentiator.** Of the proposed features, the owner-controlled record that follows the pet across clinics is the hardest for a single-clinic tool to copy. It is also the most sensitive feature from a privacy and governance point of view (see [17 Security & Privacy](17-security-and-privacy.md)).
4. **Payment model.** If the platform collects money on behalf of clinics, it may fall under licensed intermediary payment services (see [02 §4](02-business-context-and-research.md#4-legal-and-regulatory-findings)). The MVP therefore treats each organization as the merchant of record (DEC-03).

### 3.3 Features that look useful but have doubtful MVP value

| Feature | Why doubtful now | Decision |
|---|---|---|
| AI chatbot | High liability in a medical context. Answers can be read as clinical advice. Content would need clinical governance. | WON'T (now) |
| Realtime chat | Owners in Vietnam already use Zalo with clinics. A duplicate chat channel needs staff to watch it and does not replace Zalo. | COULD (R4) |
| Loyalty points / membership tiers | Revenue-sharing rules are unclear. Points are only worth building after the core is adopted. | COULD/WON'T |
| Google Calendar sync | Low value for clinic staff, who work in the PMS calendar. Possible owner convenience. | COULD (R4) |
| Dark mode | Cosmetic. | COULD |
| "Smart" scheduling optimisation | Correct conflict detection matters far more than optimisation. | WON'T (now). Rule-based availability only. |
| Public QR pet passport | Exposes data unless carefully designed. Value is unproven. | COULD (R4), privacy-by-design |

## 4. Scope by service group

None of the six confirmed service groups is removed. Each has a minimal and an advanced scope. The release for each is set in [20 MVP & Roadmap](20-mvp-and-release-roadmap.md).

| # | Service | Necessity | Complexity | Minimal scope (first release of the service) | Deferrable advanced scope | Key dependencies |
|---|---|---|---|---|---|---|
| S01 | Vaccination & Preventive Care | Very high: recurring, high-frequency revenue and a legal rabies obligation | Medium | Vaccine catalogue, clinic-defined protocols, personal plan, screening/eligibility, administration with batch, external records (unverified), reminders, recall trace | Multi-dose vial wastage analytics, smart reminders, e-booklet sharing via QR | MED (screening), INV (batch), NOT |
| S02 | Medical Examination & Treatment | Very high: the core of a vet PMS | High | Intake, encounter, SOAP, multiple diagnoses, procedures, follow-up, documents, finalize/addendum, Rx and dispense | Treatment episodes analytics, referral exchange with other systems | PET, APT, RX, INV |
| S03 | Spa & Grooming | High in volume, low clinical risk | Medium | Assessment, price tier confirmation, add-on approval, incident/stop handling, handover, photos | Groomer commission, advanced packages | APT, SVC pricing, PET |
| S04 | Pet Hotel & Boarding | Medium-high | High (date-range capacity, long-running billing) | Kennel types, date-range availability, reservation, eligibility, check-in/out, care log, extension, overdue pickup, housekeeping | Webcam, dynamic pricing, overbooking | RES, VAC (eligibility), PAY (deposits) |
| S05 | Laboratory & Diagnostics | High as a support to S02 and S06 | Medium-high | Test catalogue, orders, samples, rejection/recollection, manual results with clinic-defined ranges, verification and release, correction, external lab results (manual) | Analyser integration, trending charts, external lab API | MED, SUR |
| S06 | Advanced Surgery | Medium in volume, very high in risk and value | Very high | Request, pre-op assessment, plan, approval, quotation, consent, scheduling, readiness checklist, anaesthesia and operation records, consumables, recovery, discharge, adverse events | OR utilisation optimisation, implant registry | MED, LAB, RES, INV, PAY, consent |

### 4.1 Boundary: surgery, recovery, inpatient care and emergency

The brief keeps surgery in scope but puts "complete long-term inpatient care" and "a dedicated 24/7 emergency system" out of scope. That is a **real inconsistency**. Major surgery often requires overnight observation. A surgical complication is itself an emergency.

| Concept | Definition in PHSMS | Scope |
|---|---|---|
| Post-operative recovery | Monitoring a surgical patient from the end of surgery until the responsible veterinarian approves discharge, including overnight stays when needed. Recorded in the SurgeryCase (RecoveryLog) on a resource of type `RECOVERY_CAGE`. | **IN** (R3), FR-SUR-014..016 |
| Short-term medical observation (non-surgical, e.g. day-care fluid therapy) | A pet that stays in the clinic for a medical reason without surgery | **OUT of MVP**. Interim workaround: repeated encounters within a TreatmentEpisode (FR-MED-006). Raised as [OQ-05](19-assumptions-and-open-questions.md#4-open-questions-register) because many clinics do this daily. |
| Inpatient care (hospitalisation with treatment sheets, multi-day MAR, ward management) | A complete hospitalisation module | **OUT** (future "Inpatient" module) |
| Emergency handling | A walk-in with urgent triage priority; emergency surgery under the emergency-consent path | **IN** as an urgent priority flag and an emergency path (FR-APT-008, FR-APT-010, BR-SUR-001). A dedicated 24/7 emergency system with ER boards and triage scoring is **OUT**. |
| Continued care after surgery | Exit options: discharge home, transfer/referral to another facility, or continued recovery in the clinic | **IN** (FR-SUR-016). Long-term inpatient workflows are OUT. |

Boarding is not a hospital. A boarded pet that becomes sick is referred to the medical workflow (FR-HTL-008). It is not treated inside the boarding module.

## 5. Shared modules in scope

Authentication & Authorization (AUTH), Organization (ORG), Customer & Pet (PET), Staff (STF), Resources (RES), Service & Pricing (SVC), Appointment & Service Order (APT), Electronic Medical Record (MED and parts of VAC, RX, LAB, SUR), Inventory (INV), Billing & Payment (PAY), Notification (NOT), Customer Experience (CX), Reporting (RPT), System Administration (ADM). Module definitions: [05 Functional Requirements](05-functional-requirements/README.md).

## 6. Out of scope (reviewed)

| Item | Brief says | Review comment | Decision |
|---|---|---|---|
| Pet e-commerce marketplace | Out | Consistent | OUT |
| Full retail store management | Out | **Partial conflict.** Clinics sell medicines and products over the counter, and dispensing (RX) and vaccine sales need stock and invoicing. Minimal over-the-counter item sale on an invoice is kept (FR-PAY-003 allows product lines). A full POS with barcode scanning and promotions is OUT. | OUT (minimal sale IN) |
| Pet insurance | Out | Consistent. Invoices should still carry itemised detail that could support claims later. | OUT |
| Breeding, adoption/rescue | Out | Consistent | OUT |
| Pet transport | Out | Consistent. Boarding pick-up and drop-off by the clinic is not supported. | OUT |
| Full enterprise accounting | Out | Consistent. Exports are provided for accounting. **Legal e-invoicing may still be required** (see [02 §4](02-business-context-and-research.md#4-legal-and-regulatory-findings)). | OUT, e-invoice integration R2 |
| Payroll | Out | Consistent. Staff workload reports remain. | OUT |
| Dedicated 24/7 emergency system | Out | Partial conflict with surgery (see §4.1) | OUT, emergency path IN |
| Complete long-term inpatient care | Out | Conflict with surgery recovery (see §4.1) | OUT, recovery IN |
| PACS integration | Out | Consistent. Image upload as documents is IN. | OUT |
| Direct device control / analyser integration | Out | Consistent. Manual entry. | OUT |
| AI self-diagnosis or self-prescribing | Out | Consistent. Enforced by BR-MED-005. | OUT |
| Platform subscription billing (SaaS fees to clinics) | Not mentioned | Missing from the brief. It is needed commercially but is outside clinic operations. | OUT of this SRS, OQ-12 |

## 7. Constraints

| ID | Constraint | Source |
|---|---|---|
| CON-01 | Target market is Vietnam: Vietnamese language, VND, Asia/Ho_Chi_Minh time zone, Vietnamese address structure | Brief |
| CON-02 | Six service groups are confirmed and must not be removed from the long-term scope | Brief (CONFIRMED) |
| CON-03 | The system must not diagnose, prescribe or decide vaccination or surgery on its own | Brief (CONFIRMED) |
| CON-04 | No medical protocols, dosages, anaesthesia criteria or reference ranges are invented. All clinical content is clinic-defined and must be validated. | Brief (CONFIRMED) |
| CON-05 | Personal-data processing must comply with Vietnamese personal data protection law (Law 91/2025/QH15 and its implementing decree) | [02 §4](02-business-context-and-research.md#4-legal-and-regulatory-findings), NEED VALIDATION by counsel |
| CON-06 | Technology choices must stay proportionate (no microservices for their own sake) | Brief (CONFIRMED) |

## 8. Success metrics (PROPOSED – baselines NEED VALIDATION)

| ID | Metric | Target type | Note |
|---|---|---|---|
| KPI-01 | Share of appointments booked online or by staff in the system (vs. outside) | Increase vs. baseline | A baseline must be measured at pilot clinics |
| KPI-02 | No-show rate | Decrease vs. baseline | Reminders (FR-NOT-002) |
| KPI-03 | Vaccination doses completed within the clinic-defined grace window | Increase vs. baseline | FR-VAC-007 |
| KPI-04 | Stock write-off value due to expiry | Decrease vs. baseline | FR-INV-011 |
| KPI-05 | Invoices issued with zero manual price edits | Increase | Price snapshots, FR-SVC-008 |
| KPI-06 | Weekly active staff users per pilot clinic | Adoption threshold to be agreed | Shows whether the PMS is really used |

## Approved backend decisions

### Q01

**Product goal.** Use the backend to develop engineering expertise, pilot with real veterinary clinics and build a commercial SaaS product.

### Q02

**Customers and marketplace.** Serve independent organizations with multiple branches. Clinics operate the practice-management system and pet owners discover verified clinics and book their services through the marketplace.

### Q06

**Delivery constraints.** One backend developer owns the product and uses AI agents throughout development. Keep initial infrastructure costs low. The separate frontend consumes the backend's versioned API.
