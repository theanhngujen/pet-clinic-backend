# Surgery Workflow (WF-09)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-SUR |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [SUR FRs](../05-functional-requirements/advanced-surgery.md), [Medical Rules](../06-business-rules/medical-business-rules.md), [SM-16, SM-21](../11-state-machines.md) |

## WF-09 Surgery

```mermaid
flowchart TD
  A[Encounter / lab result -> Surgery request FR-SUR-001] --> B[Pre-op assessment + pre-op labs FR-SUR-002]
  B --> C[Surgical & anaesthesia plan v1 FR-SUR-003]
  C --> D{Surgeon approval FR-SUR-004}
  D -- Not recommended / refer --> D1[Case CLOSED / referral]
  D -- Approved --> E[Quotation versioned FR-PAY-001]
  E --> F{Owner decision FR-PAY-002}
  F -- Decline --> F1[Case CLOSED; release tentative slot]
  F -- Accept --> G[Consent bound to plan+quote versions FR-SUR-005]
  G --> H[Deposit if policy FR-PAY-008]
  H --> I[Schedule CONFIRMED: OR, team, equipment, recovery cage FR-SUR-007]
  I --> J[Day of surgery: readiness checklist FR-SUR-008]
  J -- Fail --> J1[Postpone/cancel FR-SUR-013]
  J -- Pass --> K[IN_SURGERY: anaesthesia record + operation record FR-SUR-009/010]
  K --> K1{Unexpected finding?}
  K1 -- Yes --> K2[Intra-op change w/ contingency or contact log FR-SUR-012] --> K
  K --> L[Consumables actual FR-SUR-011]
  L --> M[POST_OP -> IN_RECOVERY monitoring FR-SUR-014]
  M --> N{Outcome}
  N -- Criteria met --> O[Discharge approval + instructions + Rx + follow-up FR-SUR-015]
  N -- Needs more care --> P[Transfer / extended recovery FR-SUR-016]
  N -- Death / serious event --> Q[Adverse event FR-SUR-017]
  O --> R[Invoice: actual vs quote variance disclosure BR-SUR-007]
  P --> R
  Q --> R2[Invoice only after cashier review, no auto reminders]
```

- **Alternative flows:**
  - **Emergency surgery:** verbal or documented consent, quotation deferred (BR-SUR-001 emergency path).
  - Case conference before approval (FR-SUR-002).
  - The plan is revised after consent, so a new plan version requires re-consent (BR-SUR-003).
- **Exception flows:**

| Exception | Handling | Ref |
|---|---|---|
| Owner declines the quotation | Case CLOSED; no consent; no charges except an exam already done | SC-10 |
| Consent withdrawn before the start | Case ON_HOLD; start blocked; deposit per policy | SC-11 |
| Postponed after the deposit | Carry over or full refund (clinic or clinical cause); policy (owner cause) | SC-12 |
| Extra consumables beyond the quote | Recorded actuals; variance disclosure before the invoice | SC-13 |
| Pre-op result corrected after review | Readiness reset | FR-LAB-008 |
| Surgeon's qualification expired | Approval or confirmation blocked; reassign the surgeon | BR-MED-001 |
| OR equipment failure on the day | Reservation flagged; reschedule | FR-RES-004 |
| Pet needs continued care | Transfer or extended recovery | SC-14 |
| Death | DECEASED; pet deceased; review task | SC-15 |
