# Vaccination Workflow (WF-04)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-VAC |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [VAC FRs](../05-functional-requirements/vaccination-preventive-care.md), [Medical Rules](../06-business-rules/medical-business-rules.md), [SM-05](../11-state-machines.md#sm-05-vaccinationplan-and-planneddose) |

## WF-04 Vaccination

```mermaid
flowchart TD
  P[Plan ACTIVE from approved protocol FR-VAC-003] --> R[Reminder at due offsets FR-VAC-007]
  R --> B[Booking: screening exam + vaccination items, soft stock reservation FR-INV-006]
  B --> C[Check-in]
  C --> S[Screening by vet FR-VAC-004]
  S --> D{Decision}
  D -- ELIGIBLE --> V[Select product + batch FEFO FR-INV-010]
  D -- POSTPONE --> PP[New due date; item NOT_PERFORMED; offer booking]
  D -- DECLINE_BY_OWNER --> DC[Informed refusal note; item NOT_PERFORMED]
  V --> K{Batch valid & in stock?}
  K -- No --> KS[Alternative product per vet / reschedule]
  K -- Yes --> A[Record administration FR-VAC-005; stock ISSUE once]
  A --> O[Observation period; reaction? FR-VAC-008]
  O --> N[Plan doses SATISFIED; next due computed]
  N --> R
```

- **Alternative flows:**
  - History from another clinic is entered as UNVERIFIED and then verified (FR-VAC-006).
  - A combination vaccine satisfies several diseases at once (FR-VAC-001).
  - A multi-dose vial is drawn from an open vial (FR-VAC-012).
  - Parasite prevention uses the same reminder loop (FR-VAC-011).
- **Exception flows:**

| Exception | Handling | Ref |
|---|---|---|
| Vaccine out of stock at arrival | Vet decides on an equivalent product (a clinical decision) or reschedules; no charge for the vaccine | SC-03 |
| Overdue dose | Status OVERDUE; the vet may adjust the plan (new version) | BR-VAC-007 |
| Batch recalled after use | Recall case → per-pet vet follow-up → owner notification | FR-VAC-009, SC-04 |
| Adverse reaction | Alert on the pet; serious reaction → batch review flag | FR-VAC-008 |
| In-platform ownership transfer | Preserve plan, revoke former recipients and re-evaluate upcoming reminders | BR-PET-002 |
| Pet deceased | Plan CLOSED; reminders cancelled | BR-MED-007 |
