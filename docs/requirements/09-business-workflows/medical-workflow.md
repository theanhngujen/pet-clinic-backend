# Medical Workflows (WF-03, WF-05, WF-13)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-MED |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [MED](../05-functional-requirements/medical-examination-treatment.md), [RX](../05-functional-requirements/prescription-management.md), [Medical Rules](../06-business-rules/medical-business-rules.md) |

## WF-03 Medical examination

```mermaid
flowchart TD
  A[Check-in, exam item WAITING] --> B[Intake/triage: complaint, weight, vitals FR-MED-001]
  B --> C[Vet opens encounter DRAFT FR-MED-002]
  C --> D[History review FR-MED-012]
  D --> E[SOAP notes FR-MED-003]
  E --> F[Diagnoses provisional/confirmed FR-MED-004]
  F --> G{Plan}
  G -- Lab --> L[Lab order FR-LAB-002 -> WF-08]
  G -- Medication --> R[Prescription FR-RX-001 -> WF-05]
  G -- Procedure --> P[Procedure + consumables FR-MED-005]
  G -- Surgery --> S[Surgery request FR-SUR-001 -> WF-09]
  G -- Referral --> RF[Referral FR-MED-008]
  G -- Vaccination today --> V[Eligibility FR-VAC-004 -> WF-04]
  L --> E
  R --> Z
  P --> Z
  S --> Z
  RF --> Z
  V --> Z
  Z[Follow-up FR-MED-007] --> FN[Finalize FR-MED-010]
  FN --> AM{Later correction?}
  AM -- Yes --> AD[Addendum FR-MED-011]
```

- **Alternative flows:**
  - Results arrive after the visit: the vet reviews them in a later encounter or adds an addendum.
  - A treatment episode spans several visits (FR-MED-006).
  - The owner declines a recommended test or treatment: an informed-refusal note goes in the SOAP plan.
- **Exceptions:**
  - Allergy match (BR-MED-006).
  - A concurrent edit conflict (BR-DAT-006).
  - The pet deteriorates: urgent re-triage; referral if the clinic cannot treat.
  - The pet dies (FR-MED-013).
  - The vet leaves the organization with drafts open (FR-STF-008).

## WF-05 Prescription and dispensing

```mermaid
flowchart TD
  A[Prescription DRAFT FR-RX-001] --> B{Allergy match?}
  B -- Yes --> B1[Warning + override reason FR-RX-002]
  B -- No --> C
  B1 --> C[Issue FR-RX-003]
  C --> D[Dispense: FEFO batch FR-INV-010]
  D --> E{Enough stock?}
  E -- Yes --> F[Full dispense -> DISPENSED]
  E -- Partial --> G[Partial -> PARTIALLY_DISPENSED; remaining 'fill later/externally']
  F --> H[Stock ISSUE once per line BR-INV-002 + charge lines]
  G --> H
  H --> I[Owner instructions printout FR-RX-006]
  C --> X{Change needed?}
  X -- Yes --> Y[Cancel + replace FR-RX-003]
```

- **Exceptions:**
  - Dispensing after the validity period (BR-RX-005).
  - Over-dispensing is refused (BR-RX-002).
  - A batch becomes recalled between the suggestion and confirmation: re-validated at posting (BR-INV-005).
  - The owner returns unopened medication (FR-RX-007).

## WF-13 Health record sharing

```mermaid
sequenceDiagram
  actor O as Owner
  participant P as PHSMS
  participant B as Org B (recipient)
  participant A as Org A (source)
  O->>P: grant consent (Org B, categories, period) FR-PET-011
  P-->>O: disclosure: copies already taken are not retracted
  B->>P: open shared view
  P->>P: check active consent + owner-visible filter BR-PET-005, BR-SEC-007
  P-->>B: records from Org A (labelled source)
  P->>P: audit read; visible to owner FR-ADM-003
  O->>P: revoke consent
  B->>P: open shared view
  P-->>B: denied
```

- **Alternative flows:**
  - A clinic requests access, and the owner approves it in the app.
  - A referral creates a scoped consent (FR-MED-008).
- **Exceptions:**
  - Ownership transfer: consents granted by the previous owner end (BR-PET-002).
  - Org A suspended: shared data remains readable under consent (BR-ORG-005).
  - Pet deceased: consents remain until they expire.
