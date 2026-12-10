# Grooming Workflow (WF-06)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-GRM |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [GRM FRs](../05-functional-requirements/spa-grooming.md), [Pet-care Rules](../06-business-rules/pet-care-business-rules.md), [SM-11](../11-state-machines.md#sm-11-groomingrecord) |

## WF-06 Grooming

```mermaid
flowchart TD
  A[Check-in grooming item] --> B[Assessment + before photos FR-GRM-001]
  B --> C{Price basis changed?}
  C -- Yes, above threshold --> C1[Owner acknowledgement FR-GRM-002]
  C -- No --> D
  C1 --> D[Grooming with checklist FR-GRM-003]
  D --> E{Add-on needed?}
  E -- Yes --> E1[Approval request FR-GRM-004]
  E1 -- Approved --> D
  E1 -- Declined/expired --> D
  D --> F{Incident / health concern?}
  F -- Yes --> F1[Pause + incident + notify FR-GRM-006] --> F2{Vet exam?}
  F2 -- Yes --> F3[Add exam item -> WF-03]
  F2 -- No --> D
  D --> G{Pet cannot be handled safely?}
  G -- Yes --> G1[Abort, partial charge FR-GRM-007]
  G -- No --> H[Complete + after photos FR-GRM-005]
  H --> I[Notify ready]
  G1 --> I
  I --> J[Verify pick-up person + handover FR-GRM-008]
```

- **Alternative flows:**
  - A package entitlement is used for payment (FR-SVC-006).
  - Grooming as an add-on during a boarding stay (FR-HTL-005), with handover at check-out.
- **Exceptions:**
  - Owner unreachable for an add-on approval: the request expires and the original scope continues (BR-GRM-003).
  - An unauthorised pick-up person (BR-GRM-007).
  - Photo publication without consent is blocked (BR-GRM-005).
