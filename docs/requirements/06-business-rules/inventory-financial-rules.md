# Inventory & Financial Business Rules (INV, FIN)

| Field | Value |
|---|---|
| Document ID | PHSMS-06-INVFIN |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [INV](../05-functional-requirements/inventory-management.md), [PAY](../05-functional-requirements/billing-payment.md), [Payment & Inventory Workflow](../09-business-workflows/payment-inventory-workflow.md) |

## Consistency model between Service Order, Inventory, Invoice, Payment, Deposit and Refund

| Event | Stock effect | Financial effect | Clinical or operational effect |
|---|---|---|---|
| Booking / reservation | Optional soft reservation (no on-hand change) | Optional deposit requirement | Appointment `CONFIRMED` |
| Item performed (administer, dispense, consume) | `ISSUE` once per source line | Charge line on the ServiceOrder | Domain record saved |
| Service cancelled **before** use | Release the reservation | Charge line removed; deposit per policy | Item `CANCELLED` |
| Service cancelled **after** use | Nothing automatic (consumption stands); explicit return only if unused (FR-INV-015) | Charge per policy or waived via adjustment | Item `ABORTED`/`CANCELLED` with outcome |
| Invoice issued | – | Invoice `ISSUED`; deposits allocated | – |
| Invoice adjusted or credited | – | Credit/debit note | **No change** to clinical data |
| Refund | – | Refund against a payment | **No change** to clinical data |

## A. Inventory (INV)

### BR-INV-001 — Non-negative stock
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Every issue, transfer, adjustment and write-off.
- **Rule:** On-hand stock per warehouse and batch never goes below 0. Available = on-hand − reserved − (quarantined/recalled). Available can go negative only through reservations, and that raises a warning, never an issue.
- **Validation:** Atomic check at posting.
- **On failure:** Refuse the posting.
- **Related FR:** FR-INV-005, FR-INV-006, FR-RX-004

### BR-INV-002 — Exactly-once stock movement per source line
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Stock transactions.
- **Rule:** Each transaction references (source type, source ID, source line, movement type). That combination is unique, which prevents double deduction on retries or concurrent submissions.
- **Validation:** Uniqueness.
- **On failure:** Return the existing transaction.
- **Related FR:** FR-INV-004, FR-INV-005, FR-INV-009, FR-INV-014, FR-INV-015, FR-VAC-005, FR-VAC-012, FR-MED-005, FR-RX-005, FR-SUR-009, FR-SUR-011

### BR-INV-003 — Deduct on actual use
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Clinical and service consumption.
- **Rule:** Stock is issued when the item is actually administered, dispensed or consumed, never when it is booked, ordered or quoted.
- **Validation:** Issue triggered by execution events only.
- **On failure:** Not applicable.
- **Related FR:** FR-INV-005, FR-VAC-005, FR-VAC-011, FR-MED-005, FR-GRM-005, FR-SUR-011

### BR-INV-004 — FEFO with justified override
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Batch selection.
- **Rule:** The earliest-expiring issuable batch is proposed. Selecting another batch requires a reason.
- **Validation:** At issue.
- **On failure:** Require a reason.
- **Related FR:** FR-INV-010, FR-RX-004

### BR-INV-005 — Non-issuable batches
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Issues.
- **Rule:** Expired, `QUARANTINED` or `RECALLED` batches cannot be issued, sold, dispensed or administered.
- **Validation:** Batch status and expiry at the posting time.
- **On failure:** Refuse.
- **Related FR:** FR-INV-005, FR-INV-012, FR-VAC-005, FR-VAC-009

### BR-INV-006 — Unit conversion
- **Type:** Data Integrity Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Every quantity.
- **Rule:** Quantities are stored in the item's base unit. The conversion factors are defined per item and versioned. Fractional quantities are allowed only if the item allows them.
- **Validation:** Conversion exists.
- **On failure:** Refuse.
- **Related FR:** FR-INV-001, FR-INV-004, FR-RX-004

### BR-INV-007 — No automatic return of used items
- **Type:** System Invariant · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Service, lab or surgery cancellation; invoice credit; refund.
- **Rule:** Cancelling or refunding never restores stock automatically. Only an explicit return-to-stock transaction (FR-INV-015) for confirmed unused, sellable items can do so.
- **Validation:** Design constraint.
- **On failure:** Not applicable.
- **Related FR:** FR-INV-015, FR-RX-007, FR-LAB-012, FR-SUR-013

### BR-INV-008 — Adjustment approval
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Count adjustments.
- **Rule:** Adjustments whose value exceeds `adjustment_threshold` need a Branch Manager approval from a person other than the counter (BR-SEC-011).
- **Validation:** At posting.
- **On failure:** Pending approval.
- **Related FR:** FR-INV-008
- **Config:** `adjustment_threshold` (organization-defined).

### BR-INV-009 — In-transit stock
- **Type:** Data Integrity Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Transfers.
- **Rule:** Stock in transit is not available at either warehouse until it is received. Receipt quantity differences create variances.
- **Validation:** Transfer state.
- **On failure:** Not applicable.
- **Related FR:** FR-INV-007

### BR-INV-010 — Append-only ledger
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Stock transactions.
- **Rule:** Posted transactions are never edited or deleted. Corrections are compensating transactions.
- **Validation:** Design constraint.
- **On failure:** Refuse edits.
- **Related FR:** FR-INV-004, FR-RPT-005

## B. Financial (FIN)

### BR-FIN-001 — Financial independence from clinical status
- **Type:** System Invariant · **Priority:** MUST · **Status:** CONFIRMED
- **Applies to:** Invoices, payments, refunds vs. clinical and operational records.
- **Rule:** Financial state is tracked separately.
  - Completing, cancelling or reversing a financial document never changes or deletes clinical or operational records.
  - Clinical progress is not blocked by unpaid status, except where a policy explicitly requires a deposit before a step (e.g. surgery readiness, BR-SUR-002).
- **Validation:** Design constraint.
- **On failure:** Not applicable.
- **Related FR:** FR-APT-016, FR-PAY-003, FR-PAY-010, FR-HTL-012, FR-LAB-012, FR-SUR-017, FR-RPT-001

### BR-FIN-002 — Issued invoices are immutable
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Invoices `ISSUED` or later.
- **Rule:** Lines carry price snapshots (BR-DAT-003). Changes happen only via adjustment documents (credit or debit notes) linked to the invoice.
- **Validation:** State check.
- **On failure:** Refuse.
- **Related FR:** FR-SVC-003, FR-SVC-004, FR-PAY-003, FR-PAY-011, FR-RX-007

### BR-FIN-003 — Payment idempotency
- **Type:** System Invariant · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Online payments and callbacks; offline payments with an external reference.
- **Rule:**
  - A gateway transaction ID maps to at most one Payment.
  - Duplicate callbacks are acknowledged with no effect.
  - A payment is captured only after server-side verification of the signature, amount and currency.
- **Validation:** Uniqueness plus verification.
- **On failure:** Ignore the duplicate; reject an invalid callback and raise a security alert.
- **Related FR:** FR-PAY-006, FR-PAY-007, FR-PAY-013

### BR-FIN-004 — Allocation limits
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Payment allocations.
- **Rule:** The sum of allocations to an invoice ≤ its total (after adjustments). The sum of allocations from a payment ≤ the payment amount minus refunds. Excess becomes customer credit or change.
- **Validation:** Atomic check.
- **On failure:** Refuse or limit.
- **Related FR:** FR-PAY-005, FR-PAY-008, FR-PAY-009, FR-PAY-016, FR-CX-005

### BR-FIN-005 — Refund limits and method
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Refunds.
- **Rule:** The refunded total per payment ≤ the captured amount. Online payments are refunded through the original gateway when supported; otherwise by recorded bank transfer with a reason.
- **Validation:** At refund creation.
- **On failure:** Refuse.
- **Related FR:** FR-PAY-010

### BR-FIN-006 — Refund approval
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Refunds.
- **Rule:**
  - Policy-driven refunds (clinic-initiated cancellation, rejection) up to the deposit amount are approved automatically.
  - Other refunds above `refund_threshold_branch` need Branch Manager approval, and above `refund_threshold_org` need Organization Owner approval.
  - Segregation of duties applies.
- **Validation:** At approval.
- **On failure:** Pending.
- **Related FR:** FR-PAY-010

### BR-FIN-007 — Deposit outcomes
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Deposits on appointments, boarding reservations and surgery cases.
- **Rule:**
  - The outcome is driven by the policy snapshot and the initiator.
  - Owner cancellation outside the free window: refund. Inside the window: forfeit, or a fee settled from the deposit.
  - Clinic-initiated cancellation, rejection, or a clinical postponement: full refund or carry-over at the owner's choice.
  - Completion: allocate to the invoice. For a partially performed visit apply the deposit to completed services first. The customer chooses refund or carry-over for any surplus (Q29).
- **Validation:** At the cancellation, completion or postponement event.
- **On failure:** Not applicable.
- **Related FR:** FR-ORG-006, FR-ORG-007, FR-APT-003, FR-APT-005, FR-APT-007, FR-APT-014, FR-PAY-008, FR-SUR-006, FR-SUR-013, FR-HTL-003

### BR-FIN-008 — Late payment after hold expiry
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Payments captured after the appointment or reservation expired.
- **Rule:** The system tries to re-hold the same slot. If the slot is available, it confirms a new appointment linked to the expired one. If not, it offers the owner alternative slots for up to 24 hours, refunds immediately upon request and refunds automatically if the owner does not choose one. It never confirms over capacity.
- **Validation:** At payment capture.
- **On failure:** Automatic refund.
- **Related FR:** FR-APT-004, FR-PAY-007

### BR-FIN-009 — Merchant of record
- **Type:** Regulatory Rule · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Payment collection.
- **Rule:** Customer payments are collected into each organization's own payment accounts (gateway merchant, bank account). The platform does not hold customer funds in this release (DEC-03; [02 L5](../02-business-context-and-research.md#4-legal-and-regulatory-findings)).
- **Validation:** Gateway credentials are per organization.
- **On failure:** Online payment is unavailable for that organization.
- **Related FR:** FR-PAY-006

### BR-FIN-010 — Quotation versioning and validity
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Quotations.
- **Rule:** Acceptance binds to one version. Accepted versions are immutable. A revision supersedes earlier versions. An expired quotation cannot be accepted.
- **Validation:** State and dates.
- **On failure:** Refuse.
- **Related FR:** FR-PAY-001, FR-PAY-002, FR-SUR-005, FR-HTL-003

### BR-FIN-011 — Charges beyond the accepted estimate
- **Type:** Financial Rule · **Priority:** MUST · **Status:** PROPOSED
- **Applies to:** Any ServiceOrder with an accepted quotation or estimate.
- **Rule:** Additional chargeable items require approval (BR-MED-008, BR-GRM-002). The total variance above the threshold requires owner notification before the invoice is issued (see BR-SUR-007 for surgery).
- **Validation:** At item addition and at invoicing.
- **On failure:** Block.
- **Related FR:** FR-APT-012, FR-SVC-005, FR-SUR-011, FR-SUR-016

### BR-FIN-012 — Price used at service time
- **Type:** Configurable Business Policy · **Priority:** MUST · **Status:** NEED VALIDATION
- **Applies to:** Bookings created before a price change.
- **Rule:** The default is the price version effective at the time of service. If the total or any service price increases by more than 10% over the booked estimate (default threshold), the owner must acknowledge it at check-in. Option: the branch can choose "honour the booking estimate". Accepted quotations are always honoured until they expire.
- **Validation:** At check-in and at invoicing.
- **On failure:** Acknowledgement required.
- **Related FR:** FR-SVC-004, FR-SVC-008, FR-GRM-002
- **Config:** `price_basis` (`AT_SERVICE` default | `AT_BOOKING`), `price_change_threshold`.

### BR-FIN-013 — Package entitlements
- **Type:** Financial Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Prepaid packages.
- **Rule:**
  - An entitlement is consumed once per completed ServiceOrderItem, and restored if that item is cancelled before it is performed.
  - Expired entitlements follow the package's refund rule.
  - On organization or branch closure, unused entitlements must be honoured at another branch or refunded pro rata (BR-ORG-004).
- **Validation:** Entitlement ledger.
- **On failure:** Refuse double consumption.
- **Related FR:** FR-SVC-006, FR-PAY-004, FR-ORG-009

### BR-FIN-014 — Cash shift integrity
- **Type:** Financial Rule · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Cash handling.
- **Rule:** Each cash payment belongs to an open shift. Closed shifts are immutable. Discrepancies are recorded, never edited away.
- **Validation:** Shift state.
- **On failure:** Refuse.
- **Related FR:** FR-PAY-005, FR-PAY-012

### BR-FIN-015 — Tax and e-invoice obligations
- **Type:** Regulatory Rule · **Priority:** SHOULD · **Status:** NEED VALIDATION
- **Applies to:** Invoices and receipts.
- **Rule:** PHSMS documents are internal bills and receipts unless a legal e-invoice is issued through a licensed provider. Whether and when each organization must issue e-invoices (including e-invoices generated from cash registers) depends on its tax status and the current decree ([02 L4](../02-business-context-and-research.md#4-legal-and-regulatory-findings)).
- **Validation:** Receipt labelling.
- **On failure:** Not applicable.
- **Related FR:** FR-PAY-014, FR-PAY-015

### BR-FIN-016 — Discount authority
- **Type:** Configurable Business Policy · **Priority:** SHOULD · **Status:** PROPOSED
- **Applies to:** Discounts and vouchers.
- **Rule:**
  - Each role has a maximum discount (percentage and amount). Above it, a manager must approve.
  - A voucher is applied at most up to its usage limit, enforced atomically.
  - Discounts never reduce a line below 0.
- **Validation:** At application.
- **On failure:** Approval required or refused.
- **Related FR:** FR-PAY-004, FR-SVC-007

## Approved backend decisions

### Q29

**Partial visit deposit.** Apply the deposit to completed chargeable work first. For a 200,000 VND deposit and a 150,000 VND exam with vaccination postponed, allocate 150,000 VND and let the customer choose a 50,000 VND refund or carry-over. Record each allocation, reversal and refund.

### Q53

**Price changes.** Default to service-time prices, with organization/branch option to honor the booked estimate. Require customer acknowledgement if the total or any individual service increases by more than 10%. Honor a valid accepted quote. Preserve the booked estimate, price versions and final invoice snapshot.

### Q56

**Approval matrix.** Version organization policies. Cashier discounts up to 10% within amount limit, Branch Manager above 10% through 30%, Organization Owner above 30%. Ordinary refunds up to 1M VND: Cashier, above 1M through 5M: Branch Manager, above 5M: Organization Owner. System approves policy deposit refunds. Manager or higher approves debt and above-limit stock adjustments, Organization Owner approves debt write-off. Separate requester and approver where approval is needed, prohibit self-interested approval, require step-up for sensitive actions, audit and aggregate related transactions to detect splitting.
