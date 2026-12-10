# Laboratory Workflow (WF-08)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-LAB |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [LAB FRs](../05-functional-requirements/laboratory-diagnostics.md), [Medical Rules](../06-business-rules/medical-business-rules.md), [SM-08..SM-10](../11-state-machines.md) |

## WF-08 Laboratory

```mermaid
flowchart TD
  A[Vet orders tests/panels FR-LAB-002] --> B[System derives sample requirements BR-LAB-007]
  B --> C[Collect + label samples FR-LAB-003]
  C --> D{In-house or external?}
  D -- In-house --> E[Receive at bench FR-LAB-004]
  D -- External --> X[IN_TRANSIT -> external lab]
  E --> F{Sample acceptable?}
  F -- No --> F1[Reject with reason -> AWAITING_RECOLLECTION, notify vet]
  F1 --> C
  F -- Yes --> G[Enter results FR-LAB-005; flags vs range snapshot]
  G --> H{Critical value?}
  H -- Yes --> H1[Immediate alert, ack required BR-LAB-006]
  H -- No --> I
  H1 --> I{Doubtful?}
  I -- Yes --> I1[Rerun FR-LAB-006] --> G
  I -- No --> J[Verify + release FR-LAB-007]
  X --> X1[Report received; attach/enter FR-LAB-009] --> J
  J --> K[Visible in encounter, surgery readiness, owner portal]
  K --> L{Error found later?}
  L -- Yes --> L1[Correct -> new version, notify, reset surgery readiness FR-LAB-008]
```

- **Alternative flows:**
  - One sample serves several tests.
  - A test is cancelled before results (FR-LAB-012).
  - Attachment-only external result.
- **Exceptions:**
  - Sample lost in transit (SM-09).
  - Analyser out of service (FR-RES-004).
  - No reference range configured: the result is unflagged and labelled (BR-LAB-005).
