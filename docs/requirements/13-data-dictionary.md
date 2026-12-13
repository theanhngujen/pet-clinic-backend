# 13 – Business Data Dictionary

| Field | Value |
|---|---|
| Document ID | PHSMS-13 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [12 Domain Model](12-conceptual-domain-model.md), [21 Glossary](21-glossary.md) |

Business-level attributes only. No data types, keys or physical names.

**Scope column:** P = platform; O = organization (tenant); B = branch-owned inside the tenant.

**Lifecycle column:** the related state machine or history mechanism.

| Entity | Description | Key business attributes | Scope | Lifecycle / versioning | Retention note |
|---|---|---|---|---|---|
| User | A person's platform identity | Name, verified phone, verified email, 2FA status, language, accepted privacy-notice version | P | ACTIVE / LOCKED / CLOSED | Anonymise on deletion (BR-DAT-009) |
| Organization | Tenant | Legal name, business registration number, tax code, legal representative, verified service groups, status | P/O | PENDING_VERIFICATION / ACTIVE / SUSPENDED / CLOSING / CLOSED / REJECTED | Legal period |
| Branch | Operating location | Name, address (admin units), geolocation, time zone, contact, hours, status | O | ACTIVE / TEMPORARILY_CLOSED / CLOSING / CLOSED | – |
| BranchPolicy | Versioned policy set | Type (booking, cancellation, deposit, boarding), parameters, effective from | O/B | Versions | Keep while referenced |
| Employee | Membership of a User in an Organization | Job title, branches, start/end dates, status | O | ACTIVE / ENDED | Keep for attribution |
| RoleAssignment | Role granted in a scope | Role, scope (organization or branches), valid from/to | O | Active / ended | Audit |
| Qualification | Professional capability | Type, number, issuer, valid from/to, evidence, verified by | O | Valid / expired | – |
| EmploymentPeriod | One spell of employment | Employee, job title, start and end dates | O | Open / ended | Keep for attribution |
| Shift / Unavailability | Roster entries and absences | Employee, branch, start, end, type, reason category | B | – | – |
| Customer | Organization's client file | Display name, phone(s), contact preferences, notes, linked User, no-show count | O | Active / merged | Pseudonymise on request |
| Pet | Animal identity | Name, species, breed, sex, neuter status, date of birth (estimated flag), markings, photo, status | P | ACTIVE / DECEASED; transfers are ownership history | Clinical retention |
| PetOwnership | Ownership period | Pet, owner (User or Customer), from, to, transfer method | P | History | – |
| CaregiverDelegation | Delegated rights | Pet, caregiver, scopes, expiry, status | P | ACTIVE / REVOKED / EXPIRED | – |
| PetIdentifier | Microchip and others | Type, value, implant date, organization | P | Active / retired | – |
| PetAlert | Allergy, behavioural or medical alert | Type, substance or group, reaction, severity, source, verification status | P (owner-provided) / O (clinical) | Active / inactive | – |
| PetMeasurement | Weight and body condition | Value, unit, time, source | P/O | Append-only | – |
| Service | Catalogue service | Name, category, domain type, species applicability | O | ACTIVE / INACTIVE | – |
| BranchServiceOffering | Branch-specific service setup | Duration(s), buffers, eligibility, prerequisites, online flag, confirmation mode, resource requirements | B | Versions | – |
| PriceList / PriceVersion / PriceRule | Pricing | Model, tiers, amounts (VND), effective from | B | Versions | Keep |
| ServicePackage / PackageEntitlement | Prepaid bundle and the remaining quantity | Contents, validity, price, consumed count | O | ACTIVE / EXPIRED / REFUNDED | Financial |
| Appointment | Booking intent | Pet, branch, planned window, channel, policy snapshot, estimate, deposit requirement | B | SM-01 | Operational |
| AppointmentItem | Requested service in a booking | Service, planned start and duration, preferred staff | B | SM-02 | – |
| ServiceOrder | Visit container | Pet, customer, branch, arrival, origin (appointment or walk-in), urgency | B | SM-03 | Financial link |
| ServiceOrderItem | Performed service | Service, source (planned or unplanned), approval evidence, actual times, outcome, charge basis | B | SM-04 | – |
| StaffAssignment | Staff on an item | Employee, assignment role (performer, assistant, surgeon, anaesthesia, circulating) | B | – | – |
| Resource | Bookable resource | Type, capacity, attributes, operational status | B | Status history | – |
| ResourceReservation | Capacity hold | Resource, interval, quantity, source, hold_until | B | SM-14 | – |
| Encounter / EncounterVersion | Clinical contact and its versions | Attending vet, SOAP sections, vitals, summary for the owner, finalized-by, amendment reason | O | SM-06 | Clinical retention (OQ-10) |
| Diagnosis | Clinical problem | Term, status, primary flag, onset, episode | O | Status history | Clinical |
| TreatmentEpisode | Problem over time | Title, status, encounters | O | ACTIVE / RESOLVED / CHRONIC | Clinical |
| Procedure | In-clinic treatment | Type, performer, time, consumables | O | Immutable after finalization | Clinical |
| Referral | Referral to another facility | Destination, reason, urgency, letter, consent link | O | Created / sent | Clinical |
| VaccineProduct | Vaccine definition | Item link, diseases covered, presentation, open-vial window | O | Active / inactive | – |
| VaccinationProtocol | Clinic protocol template | Species, steps by disease, timing rules, version, approver | O | DRAFT / APPROVED / RETIRED | Keep versions |
| VaccinationPlan / PlannedDose | Personal plan and due doses | Protocol version, doses by disease, due dates, statuses | O | SM-05 | Clinical |
| ScreeningDecision | Pre-vaccination decision | Decision, reason, vet, time | O | Immutable | Clinical |
| VaccinationRecord | Administered or historical vaccination | Product, batch, dose, site, route, time, administering staff, facility, source, verification status | O (clinic) / P (owner-entered) | UNVERIFIED / VERIFIED / REJECTED | Clinical |
| Prescription / PrescriptionItem | Medication order | Drug, strength, dose, route, frequency, duration, quantity, instructions | O | SM-07 | Clinical |
| MedicationDispense / MedicationAdministration | Hand-over or in-clinic dose | Quantity, batch, time, staff, outcome | O | Immutable | Clinical |
| GroomingRecord | Grooming documentation | Assessment, checklist, photos (visibility), notes, handover | B | SM-11 | Organization policy |
| AddOnApproval | Owner approval of extra work | Item, price, requested at, decision, approver, method | B | PENDING / APPROVED / DECLINED / EXPIRED | Financial evidence |
| Incident | Adverse occurrence in a non-clinical service | Type, severity, time, description, photos, actions | B | Open / closed | Dispute evidence |
| KennelType / Kennel | Boarding capacity | Size, species, features, isolation flag | B | SM-15 | – |
| BoardingReservation | Date-range booking | Pet, type, dates, policy snapshot, quotation | B | SM-12 | – |
| BoardingStay | Actual stay | Kennel history, belongings, care instructions, emergency consent, actual dates | B | SM-13 | – |
| CarePlanTask / DailyCareLog | Care schedule and its records | Task type, schedule, done flag, observation, staff | B | Append-only | – |
| LabTest / Parameter / ReferenceRange | Lab catalogue | Sample type, units, ranges by species and age band and analyser, critical limits, version | O | Versions | Keep versions |
| LabOrder / LabOrderItem | Test request | Tests, priority, location, clinical question | O | SM-08 | Clinical |
| Sample / SampleAllocation | Specimen and the tests it serves | Label ID, type, collected time and person, status, rejection reason | O | SM-09 | Per lab policy |
| LabResult / LabResultVersion | Results | Values, units, flags, range snapshot, attempts, verifier, version reason | O | SM-10 | Clinical |
| SurgeryCase | Surgical lifecycle | Indication, urgency, responsible surgeon, status | O | SM-16 | Clinical |
| SurgicalPlan | Versioned plan | Procedures, approach, anaesthesia plan, team roles, resources, consumables, contingencies | O | Versions | Clinical |
| ConsentRecord | Any consent | Type, subject, signer, method, witness, template version, bound versions (plan, quotation), contingency choices, status | P/O | SM-21 (surgical) / VALID-WITHDRAWN | Evidence |
| ReadinessChecklist | Pre-start checks | Items, confirmed by, time | O | Immutable after start | Clinical |
| AnesthesiaRecord / OperationRecord / RecoveryLog / DischargeRecord | Surgical records | Time-stamped entries; findings; criteria; instructions | O | Append-only / finalized | Clinical |
| IntraOpChangeEvent / AdverseEvent | Surgical events | Change, decision basis, contact log / event, outcome | O | Append-only | Clinical |
| InventoryItem / UnitConversion | Stock item | Category, base unit, conversions, flags (Rx-only, controlled, batch-tracked) | O | Active / inactive | – |
| InventoryBatch | Batch | Batch number, expiry, status (AVAILABLE / QUARANTINED / RECALLED) | O | Status history | Traceability |
| Warehouse | Stock location | Branch, name | B | – | – |
| StockTransaction | Ledger entry | Type, batch, quantity (base unit), source reference, staff, time, reason | B | Append-only | Financial / legal |
| StockReservation | Soft reservation | Item, quantity, required-by date, source | B | Active / released / consumed | – |
| OpenVial | Opened multi-dose vial | Batch, opened at, doses drawn, closes at | B | Open / closed | – |
| Supplier | Vendor | Name, tax code, contact | O | Active / inactive | – |
| Quotation / QuotationVersion | Price offer | Lines (snapshots), ranges, validity, deposit requirement, terms | B | SM-17 | Financial |
| DepositRequirement | Deposit due | Target, amount, deadline, policy version | B | Open / satisfied / waived | Financial |
| Invoice / InvoiceLine | Bill | Lines with provenance and snapshots, totals, status | B | SM-18 | Financial retention |
| InvoiceAdjustment | Credit or debit note | Lines, reason, approver | B | Immutable | Financial |
| Payment | Money received | Method, amount, purpose (DEPOSIT, SETTLEMENT), gateway transaction ID, reference, cash shift | B | SM-19 | Financial |
| PaymentAllocation | Link from a payment to a target | Amount, target | B | Immutable (reversal by new entry) | Financial |
| Refund | Money returned | Source payment, amount, reason, approver, provider refund ID | B | SM-20 | Financial |
| CashShift | Cash drawer session | Cashier, opened and closed, expected vs declared, discrepancy | B | OPEN / CLOSED | Financial |
| Notification / DeliveryAttempt | Message | Event, recipient, channel, template version, status | P/O | QUEUED / SENT / DELIVERED / FAILED | 90 days (PROPOSED) |
| NotificationTemplate / NotificationPreference | Template and user choice | Event, channel, language, text / categories, channels, quiet hours | P/O | Versions | – |
| Alert | Staff operational alert | Type, target, recipients, acknowledgement | B | OPEN / ACKNOWLEDGED / RESOLVED | 1 year (PROPOSED) |
| Review / Complaint | Customer feedback | Rating, text, response / category, status, log | O | Published / hidden; ticket states | Per policy |
| AuditLog | Audit entry | Actor, context, action, target, time, outcome, reason, change summary | P/O | Append-only | ≥ related records |
| BreakGlassGrant | Support access grant | Agent, ticket, scope, approver(s), start, expiry | P | ACTIVE / EXPIRED / REVOKED | Audit |
| DataSubjectRequest | Privacy request | Requester, type, scope, deadline, outcome | P | Open / closed | Legal |

## Approved backend decisions

### Q21

**Record lifecycle.** Close or anonymize accounts subject to retention, close organizations and branches, end employment and cancel appointments. Preserve finalized clinical versions, issued invoice adjustments, append-only stock reversals and audit history. Purge expired OTPs and refresh tokens after their technical retention periods. Legal retention durations remain open.
