# Boarding Workflow (WF-07)

| Field | Value |
|---|---|
| Document ID | PHSMS-09-HTL |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [HTL FRs](../05-functional-requirements/pet-hotel-boarding.md), [Pet-care Rules](../06-business-rules/pet-care-business-rules.md), [SM-12, SM-13, SM-15](../11-state-machines.md) |

## WF-07 Boarding

```mermaid
flowchart TD
  A[Date-range availability by kennel type FR-HTL-002] --> B[Reserve: per-night holds + quotation FR-HTL-003]
  B --> C[Eligibility pre-check warning FR-HTL-004]
  C --> D{Deposit required?}
  D -- Yes --> D1[Deposit FR-PAY-008] --> E
  D -- No --> E[Reservation CONFIRMED]
  E --> F[Arrival: eligibility blocking check]
  F -- Unmet --> F1[Add vaccination / manager override / refuse]
  F -- Met --> G[Assign READY kennel, belongings, care plan, emergency consent FR-HTL-005]
  G --> H[Daily care log FR-HTL-006 + owner updates FR-HTL-007]
  H --> I{Events}
  I -- Health concern --> I1[Notify owner + vet exam within consent FR-HTL-008]
  I -- Extension request --> I2[Capacity check; same kennel / move / other type FR-HTL-010]
  I -- Kennel issue / isolation --> I3[Move kennel FR-HTL-009]
  I -- Add-on spa --> I4[Add grooming item -> WF-06]
  I -- Check-out time passed --> I5[OVERDUE escalation FR-HTL-013]
  I1 --> H
  I2 --> H
  I3 --> H
  I4 --> H
  H --> J[Check-out: actual charges, belongings reconcile, authorised pick-up FR-HTL-012]
  I5 --> J
  J --> K[Kennel NEEDS_CLEANING -> CLEANING -> READY FR-HTL-014]
```

- **Alternative flows:**
  - Early check-out releases future nights and charges per policy (FR-HTL-011).
  - Late check-out fee.
  - Interim invoice for long stays (FR-PAY-003).
- **Exception flows:**

| Exception | Handling | Ref |
|---|---|---|
| Extension but the kennel is booked by another pet | Offer a move to a same-type kennel or another type or branch; never overbook | BR-HTL-007, SC-17 |
| Owner does not come | OVERDUE → escalation → manager disposition (legal advice) | BR-HTL-009, SC-18 |
| Suspected contagious disease | Isolation kennel or referral; deep disinfection | BR-HTL-011 |
| Belongings missing at check-out | Discrepancy incident | BR-HTL-004 |
| Pet dies during the stay | Clinical record by a vet (if any), stay ENDED_EARLY, owner informed, review | FR-MED-013, SM-13 |
