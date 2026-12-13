# FR – Inventory Management (INV)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-INV |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [Inventory & Financial Rules](../06-business-rules/inventory-financial-rules.md), [Payment & Inventory Workflow](../09-business-workflows/payment-inventory-workflow.md) |

**Model (DEC-08):**
- Stock is an **append-only ledger** of StockTransactions per warehouse, item and batch, kept in base units.
- On-hand stock is derived from the ledger.
- Reservations are soft and reduce available stock, never on-hand stock.
- Consumption is recorded **on actual use** (administration, dispense, procedure, surgery), never on booking.

---

### FR-INV-001 — Manage item catalogue
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary); Branch Manager (secondary)
- **Trigger:** New product.
- **Preconditions:** –
- **Inputs:** Name, category (`DRUG`, `VACCINE`, `MEDICAL_SUPPLY`, `CONSUMABLE`, `RETAIL_PRODUCT`), base unit, unit conversions (e.g. box = 10 strips = 100 tablets; vial = 10 ml), fractional dispensing allowed, batch and expiry tracking required (mandatory for DRUG and VACCINE), storage condition, prescription-only flag, controlled flag (NEED VALIDATION), reorder level, sale price link.
- **Behavior:** The system shall maintain organization-level items with branch-level settings (reorder level, active).
- **Outputs → Post:** Item.
- **Business Rules:** BR-INV-006, BR-RX-004
- **Dependencies:** –
- **AC:**
  - AC1: Given an item of category `VACCINE`, Then batch and expiry tracking cannot be disabled.

### FR-INV-002 — Manage warehouses
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Branch Manager (primary)
- **Trigger:** Branch setup.
- **Preconditions:** Branch exists.
- **Inputs:** Warehouse or location (e.g. main store, pharmacy shelf, surgery room store, vaccine fridge).
- **Behavior:** The system shall support one or more stock locations per branch, each with its own ledger.
- **Outputs → Post:** Warehouse.
- **Business Rules:** BR-SEC-002
- **Dependencies:** FR-ORG-003
- **AC:**
  - AC1: Given a staff member scoped to Branch 1, Then they cannot post transactions to Branch 2 warehouses.

### FR-INV-003 — Manage suppliers
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary)
- **Trigger:** Setup.
- **Preconditions:** –
- **Inputs:** Name, tax code, contact, items supplied.
- **Behavior:** The system shall maintain organization-level suppliers used on receipts and returns.
- **Outputs → Post:** Supplier.
- **Business Rules:** BR-DAT-005
- **Dependencies:** –
- **AC:**
  - AC1: Given a supplier with past receipts, When deactivated, Then the receipts still show the supplier.

### FR-INV-004 — Receive goods
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary)
- **Trigger:** Delivery.
- **Preconditions:** Warehouse exists.
- **Inputs:** Supplier, document reference, lines (item, batch number, expiry date, quantity in a purchase unit, unit cost).
- **Behavior:** The system shall convert to base units, create or locate the batch (item + batch number + expiry), and post `RECEIPT` transactions. It rejects expired batches and warns about short-dated batches (threshold configurable).
- **Outputs → Post:** Stock increased.
- **Business Rules:** BR-INV-002, BR-INV-006, BR-INV-010
- **Dependencies:** FR-INV-001
- **AC:**
  - AC1: Given 2 boxes received with box = 100 tablets, Then on-hand increases by 200 tablets.

### FR-INV-005 — Consume stock from a source document
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** System on behalf of clinical and operational staff (primary)
- **Trigger:** Vaccination administration, dispense, procedure, surgery consumable, grooming product, retail sale line.
- **Preconditions:** Batch issuable; available quantity sufficient.
- **Inputs:** Source document type, ID and line; item; batch; quantity; unit.
- **Behavior:** The system shall post exactly one `ISSUE` transaction per source line (idempotent on source type, ID and line), validate the batch (BR-INV-005) and refuse it if the batch would go negative. Reversal of an issue is only possible through FR-INV-015.
- **Outputs → Post:** Stock decreased.
- **Business Rules:** BR-INV-001, BR-INV-002, BR-INV-003, BR-INV-005
- **Dependencies:** NFR-REL-01
- **AC:**
  - AC1: Given the same source line submitted twice, Then a single transaction exists.
  - AC2: Given an available quantity of 1 and a requested 2, Then the issue is refused with the shortage shown.

### FR-INV-006 — Reserve stock for planned services
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** System (primary); Receptionist, Veterinary Surgeon (secondary)
- **Trigger:** A confirmed appointment includes a vaccination, or a surgery plan is scheduled with planned consumables.
- **Preconditions:** Item tracked.
- **Inputs:** Item, quantity, required-by date, source.
- **Behavior:** The system shall create a soft reservation at item level (not batch) that reduces available stock, release it on cancellation or completion, and warn when available stock would go below zero at the time of booking.
- **Outputs → Post:** Reservation.
- **Business Rules:** BR-INV-001
- **Dependencies:** FR-APT-005, FR-SUR-007
- **AC:**
  - AC1: Given 2 vaccine doses available and 2 reserved, When a third booking needs the vaccine, Then the booking shows a stock warning (not a hard block, configurable).

### FR-INV-007 — Transfer stock between warehouses
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary); receiving Inventory Staff (secondary)
- **Trigger:** Rebalancing.
- **Preconditions:** Source has stock.
- **Inputs:** Lines with batches, quantities.
- **Behavior:** The system shall post `TRANSFER_OUT` at dispatch (stock in transit, not available anywhere) and `TRANSFER_IN` at receipt with the actual quantities. Discrepancies create a variance record.
- **Outputs → Post:** Transfer `IN_TRANSIT` → `RECEIVED`.
- **Business Rules:** BR-INV-009
- **Dependencies:** FR-INV-002
- **AC:**
  - AC1: Given 10 sent and 9 received, Then a variance of 1 is recorded for approval.

### FR-INV-008 — Stock count and adjustment
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary); Branch Manager (secondary, approver)
- **Trigger:** Periodic count or discrepancy.
- **Preconditions:** –
- **Inputs:** Counted quantity per batch, reason.
- **Behavior:** The system shall compute the difference from the ledger at the count time. It posts `ADJUSTMENT` transactions after approval when the value exceeds the threshold, and immediately otherwise. Movements posted during the count are handled by comparing against the count timestamp.
- **Outputs → Post:** Ledger adjusted.
- **Business Rules:** BR-INV-008, BR-SEC-011
- **Dependencies:** –
- **AC:**
  - AC1: Given an adjustment above the threshold made by the same person who will approve it, Then approval by that person is refused.

### FR-INV-009 — Record wastage and write-off
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff, Veterinary Technician (primary)
- **Trigger:** Expiry, damage, cold-chain failure, open-vial expiry.
- **Preconditions:** –
- **Inputs:** Batch, quantity, reason category.
- **Behavior:** The system shall post `WRITE_OFF` transactions by reason for wastage reporting.
- **Outputs → Post:** Stock decreased.
- **Business Rules:** BR-INV-002, BR-VAC-005
- **Dependencies:** –
- **AC:**
  - AC1: Given an expired batch, Then a one-click write-off of its remaining quantity is offered.

### FR-INV-010 — Suggest batch by FEFO
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** System (primary); issuing staff (secondary)
- **Trigger:** Any issue.
- **Preconditions:** Batches available.
- **Inputs:** Item, warehouse, quantity.
- **Behavior:** The system shall propose the issuable batch with the earliest expiry (First Expired, First Out). It splits across batches if needed, and requires a reason when the staff member picks a different batch.
- **Outputs → Post:** Suggested batch(es).
- **Business Rules:** BR-INV-004
- **Dependencies:** –
- **AC:**
  - AC1: Given batch A expiring in March and batch B in June, Then A is proposed.

### FR-INV-011 — Low-stock and expiry alerts
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** System Scheduler (primary); Inventory Staff, Branch Manager (secondary)
- **Trigger:** Daily job and transactions.
- **Preconditions:** –
- **Inputs:** Reorder levels; expiry warning window.
- **Behavior:** The system shall alert when available stock falls below the reorder level and when batches are within the expiry window.
- **Outputs → Post:** Alerts.
- **Business Rules:** –
- **Dependencies:** FR-NOT-007
- **AC:**
  - AC1: Given an available quantity below the reorder level, Then one alert per item per day is raised (no duplicate spam).

### FR-INV-012 — Quarantine or recall a batch
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff, Branch Manager (primary)
- **Trigger:** Recall notice, cold-chain breach, suspected quality problem.
- **Preconditions:** Batch exists.
- **Inputs:** Batch, status (`QUARANTINED`, `RECALLED`, `RELEASED` back to available), reason, scope (organization-wide).
- **Behavior:** The system shall block issuing from the batch in every warehouse of the organization while it is `QUARANTINED` or `RECALLED`, and cancel item-level reservations that can no longer be met.
- **Outputs → Post:** Batch status.
- **Business Rules:** BR-INV-005, BR-VAC-006
- **Dependencies:** FR-VAC-009
- **AC:**
  - AC1: Given a recalled batch, When a vet selects it at administration, Then it is refused in every branch.

### FR-INV-013 — Trace batch usage
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff, Branch Manager (primary)
- **Trigger:** Recall or audit.
- **Preconditions:** –
- **Inputs:** Batch.
- **Behavior:** The system shall list every transaction of the batch with its source document, which lets clinicians identify the pets that received it (clinical details remain permission-controlled).
- **Outputs → Post:** Trace report.
- **Business Rules:** BR-SEC-004
- **Dependencies:** FR-INV-005
- **AC:**
  - AC1: Given an Inventory Staff user, Then the trace shows pet and source document identifiers but not clinical notes.

### FR-INV-014 — Return to supplier
- **Priority:** COULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff (primary)
- **Trigger:** Recall return or defective goods.
- **Preconditions:** Batch on hand.
- **Inputs:** Supplier, lines, reason.
- **Behavior:** The system shall post `SUPPLIER_RETURN` transactions.
- **Outputs → Post:** Stock decreased.
- **Business Rules:** BR-INV-002
- **Dependencies:** FR-INV-003
- **AC:**
  - AC1: Given a return quantity larger than on-hand, Then it is refused.

### FR-INV-015 — Return unused items to stock (reversal)
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Veterinary Technician, Inventory Staff (primary); Branch Manager (secondary)
- **Trigger:** An item was issued but not used (e.g. surgery cancelled after picking, wrong item issued).
- **Preconditions:** An `ISSUE` transaction exists for the source line.
- **Inputs:** Original issue reference, quantity, condition.
- **Behavior:** The system shall post a `RETURN_TO_STOCK` transaction referencing the original issue, limited to the quantity issued minus the quantity already returned, and only for items confirmed unused and in sellable condition. It never happens automatically on service cancellation.
- **Outputs → Post:** Stock increased.
- **Business Rules:** BR-INV-007, BR-INV-002
- **Dependencies:** FR-INV-005
- **AC:**
  - AC1: Given a cancelled service, Then no return transaction is created unless staff explicitly perform this function.

## Approved backend decisions

### Q25

**One stock model.** Drugs, vaccines, consumables and retail products share InventoryItem, batches, warehouse balances and movements in base units. Use MedicineProduct and VaccineProduct for type-specific attributes.

### Q58

**Transfer discrepancy.** Debit actual dispatched quantity and credit actual received quantity. For 100 dispatched and 98 received, open a variance for two. Allow supplemental receipt, damage, loss, recount correction or return to source with linked movements and approvals as applicable. Close after all quantities are accounted for.

### Q59

**Batch lifecycle and recall.** Store AVAILABLE, QUARANTINED or RECALLED. Derive expiry from expiry date and depletion from each warehouse balance. Alert at 90, 60, 30 and 7 days (information, warning, high, critical). Block expired issues. Trace recalled usage to movements, pets, branches, staff and follow-up records.
