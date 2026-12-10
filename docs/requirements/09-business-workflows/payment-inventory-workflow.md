# Payment and Inventory Workflows (WF-10, WF-11, WF-12)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-PAYINV |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [INV](../05-functional-requirements/inventory-management.md), [PAY](../05-functional-requirements/billing-payment.md), [Inventory & Financial Rules](../06-business-rules/inventory-financial-rules.md) |

## WF-10 Inventory

```mermaid
flowchart LR
  R[Goods receipt w/ batch+expiry FR-INV-004] --> S[(Stock ledger)]
  S --> RS[Soft reservation for planned use FR-INV-006]
  S --> U[Issue on actual use, FEFO FR-INV-005 / FR-INV-010]
  S --> T[Transfer out -> in transit -> in FR-INV-007]
  S --> C[Count -> adjustment w/ approval FR-INV-008]
  S --> W[Write-off: expiry/damage/open vial FR-INV-009]
  S --> Q[Quarantine/recall FR-INV-012] --> TR[Trace usage FR-INV-013]
  U --> RT[Return unused to stock (explicit only) FR-INV-015]
  S --> A[Alerts low stock / expiry FR-INV-011]
```

- **Exceptions:**
  - Issue exceeds availability: refused (BR-INV-001).
  - Retry of the same issue: single transaction (BR-INV-002).
  - Recalled batch selected: refused (BR-INV-005).
  - Transfer variance: variance record (BR-INV-009).

## WF-11 Payment

```mermaid
flowchart TD
  SO[ServiceOrder COMPLETED / stay check-out] --> I[Invoice DRAFT: snapshot lines, apply deposits FR-PAY-003]
  I --> D[Discounts / entitlements within authority FR-PAY-004]
  D --> V{Variance vs accepted quote above threshold?}
  V -- Yes --> V1[Owner notification recorded BR-SUR-007 / BR-FIN-011]
  V -- No --> IS
  V1 --> IS[Issue invoice]
  IS --> P{Method}
  P -- Cash/transfer/POS --> P1[Record offline FR-PAY-005, cash shift]
  P -- Online --> P2[Intent w/ server amount FR-PAY-006] --> P3[Verified callback, idempotent FR-PAY-007]
  P1 --> AL[Allocate <= due BR-FIN-004]
  P3 --> AL
  AL --> ST{Balance 0?}
  ST -- No --> P
  ST -- Yes --> PD[PAID + receipt FR-PAY-014]
  PD --> EI[E-invoice if required FR-PAY-015]
```

- **Exceptions:**
  - Duplicate callback (BR-FIN-003).
  - Payment after the hold expired (BR-FIN-008).
  - Concurrent overpayment prevented (NFR-CON-03).
  - Gateway down: offline methods only (NFR-AVL-03).
  - Error after issue: adjustment document (FR-PAY-011).

## WF-12 Refund

```mermaid
flowchart TD
  T[Trigger: policy cancellation / partial service / dispute / failed booking after payment] --> C[Compute refundable per payment BR-FIN-005]
  C --> A{Approval needed? BR-FIN-006}
  A -- Auto (policy-driven) --> E
  A -- Yes --> A1[Approver != requester BR-SEC-011] --> E[Execute]
  E --> M{Original method}
  M -- Online --> G[Gateway refund API, idempotent] --> R{Result}
  M -- Offline --> O[Record payout cash/transfer]
  R -- Fail --> F[FAILED, alert, retry]
  R -- OK --> K[COMPLETED]
  O --> K
  K --> L[Credit note / invoice status updated FR-PAY-011]
  K -.-> X[No change to clinical records or stock BR-FIN-001, BR-INV-007]
```
