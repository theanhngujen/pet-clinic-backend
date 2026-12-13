# FR – Billing & Payment (PAY)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-PAY |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Inventory & Financial Rules](../06-business-rules/inventory-financial-rules.md), [Payment & Inventory Workflow](../09-business-workflows/payment-inventory-workflow.md), [08 External Interfaces](../08-external-interface-requirements.md) |

**Model:**
- **Quotation** is versioned ([SM-17](../11-state-machines.md#sm-17-quotation)).
- **Invoice** is generated from one ServiceOrder, or from a BoardingStay's ServiceOrder ([SM-18](../11-state-machines.md#sm-18-invoice)).
- **Payment** is money received, with a purpose of `DEPOSIT` or `SETTLEMENT` ([SM-19](../11-state-machines.md#sm-19-payment)).
- **PaymentAllocation** links a payment to an invoice or an appointment/reservation deposit requirement.
- **Refund** is money returned against a specific payment ([SM-20](../11-state-machines.md#sm-20-refund)).
- A deposit is a Payment with purpose `DEPOSIT`; it is not a separate money container (DEC-09).
- Each Organization is the merchant of record (DEC-03).
- All amounts are in VND, as integers.
- The financial lifecycle is independent of the clinical and operational lifecycles (BR-FIN-001).

---

### FR-PAY-001 — Create quotation
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Receptionist, Veterinarian, Veterinary Surgeon (primary)
- **Trigger:** A boarding reservation, a surgery plan, or any service requiring a quote.
- **Preconditions:** Services or plan defined.
- **Inputs:** Lines (service or item, quantity, unit price from the price version, or a manual price for quote-based items), estimated ranges allowed (min–max), validity date, deposit requirement, terms.
- **Behavior:** The system shall create a quotation version with price snapshots. A revision creates a new version and supersedes the old one; accepted versions are never edited.
- **Outputs → Post:** Quotation `DRAFT`→`SENT`.
- **Business Rules:** BR-FIN-010, BR-DAT-003
- **Dependencies:** FR-SVC-008
- **AC:**
  - AC1: Given v1 sent and then revised, Then v2 is `SENT` and v1 becomes `SUPERSEDED`. Only v2 can be accepted.

### FR-PAY-002 — Accept or decline quotation
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Pet Owner, Authorized Caregiver with financial scope (primary); Receptionist (secondary, recording in-person acceptance)
- **Trigger:** Quotation sent.
- **Preconditions:** Version `SENT`, not expired.
- **Inputs:** Decision, identity, method.
- **Behavior:** The system shall record the decision against the exact version. Acceptance enables the dependent steps (consent, deposit). Declining closes the quotation and notifies the case owner (e.g. surgeon).
- **Outputs → Post:** `ACCEPTED`/`DECLINED`/`EXPIRED`.
- **Business Rules:** BR-FIN-010
- **Dependencies:** FR-PAY-001
- **AC:**
  - AC1: Given an expired quotation, When the owner accepts, Then it is refused and a re-quote is requested.

### FR-PAY-003 — Generate invoice
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary); Receptionist (secondary)
- **Trigger:** ServiceOrder completed, boarding check-out, or an interim bill for long stays.
- **Preconditions:** Chargeable lines exist.
- **Inputs:** Chargeable lines from service items, consumables, dispensed items, approved add-ons, retail items. Package entitlements and discounts are applied by FR-PAY-004.
- **Behavior:** The system shall create an invoice in `DRAFT` with snapshot prices and line provenance (source document). It excludes unapproved add-ons, applies existing deposit allocations, and computes the totals. Issuing locks the invoice (`ISSUED`).
- **Outputs → Post:** Invoice `ISSUED` with an amount due.
- **Business Rules:** BR-FIN-001, BR-FIN-002, BR-DAT-003
- **Dependencies:** FR-APT-016
- **AC:**
  - AC1: Given a deposit of 300,000 VND on an invoice of 1,000,000 VND, Then the invoice shows paid 300,000 and due 700,000.
  - AC2: Given a ServiceOrder already invoiced, When invoicing again, Then only lines not yet invoiced are proposed, including a later pickup at the same branch (Q27).

### FR-PAY-004 — Apply discounts and entitlements
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary); Branch Manager (secondary, approval over the limit)
- **Trigger:** Invoicing.
- **Preconditions:** Invoice `DRAFT`.
- **Inputs:** Discount (amount or %, reason), voucher, package entitlement.
- **Behavior:** The system shall apply discounts within the role's limit (approval above it), consume package entitlements once per line, and record the reason and approver.
- **Outputs → Post:** Discounted lines.
- **Business Rules:** BR-FIN-016, BR-FIN-013, BR-SEC-009
- **Dependencies:** FR-SVC-006
- **AC:**
  - AC1: Given a cashier limit of 10% and a 20% discount requested, Then manager approval is required. A manager cannot approve a discount on their own pet's invoice.

### FR-PAY-005 — Record offline payment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary)
- **Trigger:** Payment at the desk.
- **Preconditions:** Invoice `ISSUED`/`PARTIALLY_PAID`, or a deposit requirement.
- **Inputs:** Method (cash, bank transfer, card POS), amount, reference (transfer reference, POS slip), received by, cash shift.
- **Behavior:** The system shall record the payment and allocate it to the target. A bank transfer is recorded by the cashier as confirmed after seeing the credit. Cash goes to the current cash shift. Overpayment becomes customer credit or change given.
- **Outputs → Post:** Payment `CAPTURED`; invoice status updated.
- **Business Rules:** BR-FIN-004, BR-FIN-014
- **Dependencies:** FR-PAY-012
- **AC:**
  - AC1: Given an invoice due 700,000 and cash of 1,000,000, Then the payment captured is 700,000 and change of 300,000 is shown (or customer credit if chosen).

### FR-PAY-006 — Pay online through a gateway
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Pet Owner (primary); Payment Gateway (secondary)
- **Trigger:** The owner pays a deposit or invoice online.
- **Preconditions:** The organization has configured its own gateway merchant account (EXT-01).
- **Inputs:** Target, amount (computed by the server), return URL.
- **Behavior:** The system shall create a payment intent with a unique reference and the amount computed on the server, redirect the owner to the gateway, and treat the payment as `PENDING` until a verified callback or status query confirms it (FR-PAY-007). Client-side redirects are never treated as proof of payment.
- **Outputs → Post:** Payment `PENDING`.
- **Business Rules:** BR-FIN-003, BR-FIN-009
- **Dependencies:** FR-PAY-007
- **AC:**
  - AC1: Given a tampered amount in the client request, Then the server ignores it and uses the computed amount.

### FR-PAY-007 — Process gateway callbacks idempotently
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Payment Gateway (primary); System Scheduler (secondary, status polling)
- **Trigger:** Callback (IPN) received, or a polling result.
- **Preconditions:** Payment intent exists.
- **Inputs:** Gateway transaction ID, reference, amount, status, signature.
- **Behavior:** The system shall verify the signature and the amount, process each gateway transaction once (duplicates are acknowledged with no effect), update the payment, and apply post-payment logic. If the payment succeeded after the hold expired, it re-attempts the hold; if the slot is gone, it applies BR-FIN-008 (owner choice of alternative or automatic refund), never silent overbooking.
- **Outputs → Post:** Payment `CAPTURED`/`FAILED`; follow-up actions.
- **Business Rules:** BR-FIN-003, BR-FIN-008, BR-DAT-007
- **Dependencies:** FR-APT-004, FR-PAY-010
- **AC:**
  - AC1: Given the same success callback received 3 times, Then one payment is captured and one confirmation is sent.
  - AC2: Given a success after hold expiry with the slot taken, Then the appointment is not confirmed and the owner receives options within the notification SLA.

### FR-PAY-008 — Record and apply deposit
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier, Pet Owner (primary)
- **Trigger:** A deposit is required by policy or quotation.
- **Preconditions:** Deposit requirement exists.
- **Inputs:** Payment (offline or online).
- **Behavior:** The system shall allocate the deposit payment to the requirement (appointment, boarding reservation, or surgery case). On invoicing it reallocates the deposit to the invoice. On cancellation it follows the policy (refund, forfeit to a fee invoice, or carry over).
- **Outputs → Post:** Deposit allocation.
- **Business Rules:** BR-FIN-007, BR-FIN-004
- **Dependencies:** FR-PAY-005, FR-PAY-006
- **AC:**
  - AC1: Given a forfeited deposit, Then a cancellation-fee invoice is issued and settled by the deposit, so revenue is traceable.

### FR-PAY-009 — Accept multiple payments and methods per invoice
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier, Pet Owner (primary)
- **Trigger:** Split payment.
- **Preconditions:** Invoice outstanding.
- **Inputs:** Several payments.
- **Behavior:** The system shall allow any number of payments of any method until the invoice is fully paid, with a status of `PARTIALLY_PAID` in between. Total allocations never exceed the invoice total.
- **Outputs → Post:** Invoice `PAID` when the balance is 0.
- **Business Rules:** BR-FIN-004
- **Dependencies:** FR-PAY-005
- **AC:**
  - AC1: Given 2 concurrent payments that together exceed the balance, Then the second is limited to the remaining balance or rejected. Over-allocation never happens.

### FR-PAY-010 — Process refund
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary, request); Branch Manager, Organization Owner (secondary, approval); Payment Gateway (secondary)
- **Trigger:** Cancellation by policy, a partial service, a dispute, or a failed post-payment booking.
- **Preconditions:** A captured payment exists.
- **Inputs:** Source payment, amount, reason, method (original gateway for online payments, cash or transfer for offline).
- **Behavior:** The system shall create a refund with approval per threshold, execute it (through the gateway API, or by recording the offline payout), and link it to the adjusted invoice or credit note. The refunded total per payment never exceeds the captured amount. Refunds never alter clinical records.
- **Outputs → Post:** Refund `COMPLETED`; invoice or credit updated.
- **Business Rules:** BR-FIN-005, BR-FIN-006, BR-FIN-001, BR-SEC-011
- **Dependencies:** FR-PAY-011
- **AC:**
  - AC1: Given a captured 500,000 and refunds of 300,000 already done, When requesting 300,000, Then it is refused.
  - AC2: Given a gateway refund failure, Then the refund is `FAILED` with a retry option and the finance view lists it.

### FR-PAY-011 — Adjust or void an invoice
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary); Branch Manager (secondary)
- **Trigger:** An error or a service change after issue.
- **Preconditions:** Invoice `ISSUED` or later.
- **Inputs:** Adjustment lines (credit or debit), reason.
- **Behavior:** The system shall never edit issued lines. It creates an adjustment document (credit note or debit note) linked to the invoice. Voiding is allowed only when no payment is allocated, otherwise a full credit note is used. Clinical and stock records are untouched.
- **Outputs → Post:** Adjustment; balances updated.
- **Business Rules:** BR-FIN-002, BR-DAT-011
- **Dependencies:** –
- **AC:**
  - AC1: Given an issued invoice, When a line price is edited directly, Then the system refuses and offers an adjustment.

### FR-PAY-012 — Close cash shift
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary); Branch Manager (secondary)
- **Trigger:** End of shift.
- **Preconditions:** Shift open.
- **Inputs:** Counted cash by denomination (optional), card and transfer totals.
- **Behavior:** The system shall compare the expected totals per method with the declared ones and record discrepancies with a reason. Closed shifts are immutable.
- **Outputs → Post:** Shift `CLOSED`.
- **Business Rules:** BR-FIN-014
- **Dependencies:** FR-PAY-005
- **AC:**
  - AC1: Given a discrepancy, Then the shift closes with the discrepancy recorded and visible to the manager.

### FR-PAY-013 — Reconcile gateway transactions
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Branch Manager, Organization Owner (primary); Payment Gateway (secondary)
- **Trigger:** Daily.
- **Preconditions:** Gateway settlement data available (API or file).
- **Inputs:** Settlement report.
- **Behavior:** The system shall match gateway transactions with payments and refunds, and list mismatches (missing on either side, amount differences, stale `PENDING` payments).
- **Outputs → Post:** Reconciliation report.
- **Business Rules:** BR-FIN-003
- **Dependencies:** EXT-01
- **AC:**
  - AC1: Given a gateway transaction without a payment record, Then it appears as "unmatched – investigate".

### FR-PAY-014 — Issue payment receipt
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier (primary); Pet Owner (secondary)
- **Trigger:** Payment captured.
- **Preconditions:** –
- **Inputs:** –
- **Behavior:** The system shall produce a receipt (print or PDF) showing the organization, branch, invoice, payment, method and balance, labelled as an internal receipt and not a VAT e-invoice.
- **Outputs → Post:** Receipt.
- **Business Rules:** BR-FIN-015
- **Dependencies:** FR-PAY-005
- **AC:**
  - AC1: Given a receipt, Then it states that it is not a legal e-invoice unless one was issued through FR-PAY-015.

### FR-PAY-015 — Integrate with an e-invoice provider
- **Priority:** SHOULD · **Release:** R2 · **Status:** NEED VALIDATION · **Objective:** BO-06
- **Actors:** Cashier (primary); E-invoice Provider (secondary)
- **Trigger:** Invoice paid, or on customer request, per the organization's tax obligations.
- **Preconditions:** The organization has a contract with a licensed provider (EXT-09).
- **Inputs:** Buyer tax information (optional), invoice data.
- **Behavior:** The system shall send the invoice data to the provider and store the returned e-invoice identifiers and status. Corrections follow the provider's adjustment and replacement process.
- **Outputs → Post:** E-invoice reference.
- **Business Rules:** BR-FIN-015
- **Dependencies:** EXT-09
- **AC:**
  - AC1: Given a provider error, Then the invoice shows "e-invoice pending" and a retry queue entry.

### FR-PAY-016 — Track customer balances
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Cashier, Branch Manager (primary); Pet Owner (secondary)
- **Trigger:** Any invoice, payment, refund or credit.
- **Preconditions:** –
- **Inputs:** –
- **Behavior:** The system shall show, per customer and organization, the outstanding receivables, the credits available and their history. Q30 and Q57 define approved credit terms, limits, ledger entries and the rebuildable balance.
- **Outputs → Post:** Balance view.
- **Business Rules:** BR-FIN-004
- **Dependencies:** –
- **AC:**
  - AC1: Given a customer credit, Then it can be applied to a new invoice as a payment allocation of method "credit".

## Approved backend decisions

### Q27

**Later pickup.** At the same branch, a later pickup of the remainder of a prescription generates fresh stock entries, charges and a second invoice under the completed original ServiceOrder. Preserve the first invoice and dispense only the outstanding quantity.

### Q28

**Settlement allocation.** One Payment can settle several invoices and each invoice can receive several payments. At MVP limit allocations to the same organization, branch and liable Customer. Store actual payer separately. Lock target invoices in stable order and enforce both payment and invoice limits.

### Q30

**Independent clinical and financial states.** ServiceOrder may complete before settlement. An outstanding balance exists until settled. Offering approved credit terms is an organization policy, initially disabled, with manager approval when enabled.

### Q57

**Receivables.** Maintain an append-only receivables ledger and separate customer credit entries. Rebuild CustomerBalance from entries per organization and Customer. Credit terms require approval and a configured limit. Default due date is 30 days. Remind three days before, on and after due date. Flag overdue balances at intake. Record approved write-offs separately.
