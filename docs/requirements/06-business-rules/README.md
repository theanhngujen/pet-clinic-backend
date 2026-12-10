# 06 – Business Rules (Index)

| Field | Value |
|---|---|
| Document ID | PHSMS-06 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [05 Functional Requirements](../05-functional-requirements/README.md), [11 State Machines](../11-state-machines.md), [19 Open Questions](../19-assumptions-and-open-questions.md) |

## 1. Conventions

- **ID format:** `BR-<AREA>-<NNN>`. Each rule is defined in exactly one file.

| Area | Meaning | File |
|---|---|---|
| SEC | Authorization and access | [global-business-rules.md](global-business-rules.md) |
| DAT | Data integrity, privacy, audit | [global-business-rules.md](global-business-rules.md) |
| ORG | Tenant and branch policy | [global-business-rules.md](global-business-rules.md) |
| SCH | Scheduling and capacity | [scheduling-business-rules.md](scheduling-business-rules.md) |
| MED, VAC, RX, LAB, SUR | Clinical | [medical-business-rules.md](medical-business-rules.md) |
| PET, GRM, HTL | Pet identity and pet care | [pet-care-business-rules.md](pet-care-business-rules.md) |
| INV, FIN | Inventory and financial | [inventory-financial-rules.md](inventory-financial-rules.md) |

- **Rule types:**

| Type | Meaning |
|---|---|
| System Invariant | Must always hold. Not configurable. |
| Authorization Rule | Who may do what, in which scope |
| Data Integrity Rule | Consistency, immutability, idempotency |
| Configurable Business Policy | Behaviour fixed by the system; the parameters are set per organization or branch |
| Clinical Rule | Patient safety. The content is **clinic-defined** and **requires veterinary validation**. |
| Financial Rule | Money correctness |
| Regulatory Rule | Derived from law. **Requires legal validation.** |

- **Block fields:** ID and name; Type; Priority (MUST/SHOULD/COULD); Validation Status; Applies to (trigger or applicability); Rule (description); Validation (condition checked); On failure (failure behaviour); Related FR; Config (parameters and the PROPOSED default, if configurable).

## 2. Fixed vs configurable

- **Fixed system rules:** all System Invariants, Authorization, Data Integrity and Financial rules except for their thresholds.
- **Configurable policies:** time windows, fees, thresholds, prerequisites, checklists, reference content. Each branch receives a **policy snapshot** at booking time (BR-ORG-003), so a policy change never retroactively changes an existing booking.
- **Clinical content** (protocols, ranges, checklists, discharge criteria) is configurable **data**, authored and approved by the clinic's veterinarians. The system ships no defaults.

## 3. Mandatory principles from the brief → rule mapping

| Principle | Rule(s) |
|---|---|
| No unauthorized cross-tenant access | BR-SEC-001, BR-SEC-012 |
| No resource overbooking beyond capacity | BR-SCH-001, BR-HTL-001 |
| No duplicate payment recording | BR-FIN-003, BR-DAT-007 |
| No duplicate stock deduction | BR-INV-002 |
| No negative available stock | BR-INV-001 |
| No use of expired or recalled vaccine batches | BR-VAC-001, BR-INV-005 |
| No loss of confirmed medical record history | BR-DAT-001, BR-MED-002 |
| No automatic diagnosis or prescribing | BR-MED-005 |
| No scheduled surgery without confirmed professional conditions | BR-SUR-001, BR-SUR-002 |
| No loss of medical data on invoice cancellation or refund | BR-FIN-001 |
| No automatic return of used supplies to stock | BR-INV-007 |
| End of surgery ≠ fit for discharge | BR-SUR-005 |
| No release of unverified lab results | BR-LAB-001 |
| No assumption of identical prices and policies across clinics | BR-ORG-003 |

## 4. Rule counts

The counts are computed in the quality gate ([22](../22-requirements-review-report.md)).
