# FR – Reporting & Dashboard (RPT)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-RPT |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [07 NFR](../07-non-functional-requirements.md), [Global Rules](../06-business-rules/global-business-rules.md) |

**General rules:**
- Reports respect the user's organization and branch scope (BR-SEC-002).
- Clinical counts are aggregates; drill-down to clinical content follows clinical permissions (BR-SEC-004).
- Financial reports distinguish **invoiced (revenue)**, **collected (cash)**, **refunded** and **outstanding**.
- Large reports run asynchronously (NFR-PERF-03).

---

### FR-RPT-001 — Revenue and collections report
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Branch Manager, Organization Owner (primary); Cashier (secondary, own shift)
- **Trigger:** On demand.
- **Preconditions:** –
- **Inputs:** Period, branches, grouping (service group, service, staff, payment method).
- **Behavior:** The system shall report invoiced amounts net of adjustments, collected amounts by method, refunds, deposits held (unallocated), and outstanding balances. All figures are reproducible from immutable financial records.
- **Outputs → Post:** Report.
- **Business Rules:** BR-FIN-001, BR-DAT-011
- **Dependencies:** FR-PAY-003, FR-PAY-005
- **AC:**
  - AC1: Given an invoice issued in March and paid in April, Then March revenue includes it and April collections include it.

### FR-RPT-002 — Appointment statistics
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** On demand.
- **Preconditions:** –
- **Inputs:** Period, branch, service.
- **Behavior:** The system shall report appointments by status and channel (online/staff/walk-in), the cancellation rate by initiator and the no-show rate, as defined in [21 Glossary](../21-glossary.md).
- **Outputs → Post:** Report.
- **Business Rules:** BR-SCH-007
- **Dependencies:** FR-APT-014
- **AC:**
  - AC1: Given 100 confirmed appointments with 8 no-shows, Then the no-show rate shows 8%.

### FR-RPT-003 — Clinical and service activity statistics
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Branch Manager, Veterinarian (primary)
- **Trigger:** On demand.
- **Preconditions:** –
- **Inputs:** Period, branch.
- **Behavior:** The system shall report counts of encounters, vaccinations by disease and product, overdue preventive doses, lab tests by status and turnaround time, surgeries by outcome, and grooming jobs by status, with no clinical narrative.
- **Outputs → Post:** Report.
- **Business Rules:** BR-SEC-004
- **Dependencies:** –
- **AC:**
  - AC1: Given a Branch Manager without clinical read, Then the report shows counts only, with no pet-level drill-down into notes.

### FR-RPT-004 — Boarding occupancy report
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Branch Manager (primary)
- **Trigger:** On demand.
- **Preconditions:** HTL enabled.
- **Inputs:** Period, kennel type.
- **Behavior:** The system shall report occupied nights ÷ available nights per type and day, excluding out-of-service kennels from the available nights, as well as average length of stay and extensions.
- **Outputs → Post:** Report.
- **Business Rules:** BR-HTL-001
- **Dependencies:** FR-HTL-012
- **AC:**
  - AC1: Given 10 kennels with 2 out of service and 6 occupied on a night, Then the occupancy for that night is 6/8 = 75%.

### FR-RPT-005 — Inventory movement, valuation and wastage report
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-05
- **Actors:** Inventory Staff, Branch Manager (primary)
- **Trigger:** On demand.
- **Preconditions:** –
- **Inputs:** Period, warehouse, category.
- **Behavior:** The system shall report opening balance, receipts, issues by source type, adjustments, write-offs by reason, transfers and closing balance per item and batch, and stock value using the costing method chosen by the organization (NEED VALIDATION: moving average proposed).
- **Outputs → Post:** Report.
- **Business Rules:** BR-INV-010
- **Dependencies:** FR-INV-005
- **AC:**
  - AC1: Given the ledger, Then opening + receipts − issues ± adjustments − write-offs ± transfers = closing for every item.

### FR-RPT-006 — Staff workload report
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Branch Manager (primary); staff (secondary, own data)
- **Trigger:** On demand.
- **Preconditions:** –
- **Inputs:** Period, staff, service.
- **Behavior:** The system shall report items performed, time spent (actual vs planned) and rostered hours per staff member. It is not a payroll calculation.
- **Outputs → Post:** Report.
- **Business Rules:** BR-SEC-002
- **Dependencies:** FR-APT-013
- **AC:**
  - AC1: Given a staff member, Then they can see only their own workload unless they are a manager.

### FR-RPT-007 — Export reports
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Report users (primary)
- **Trigger:** Export request.
- **Preconditions:** Permission to view the report.
- **Inputs:** Format (CSV, XLSX, PDF).
- **Behavior:** The system shall export the report as displayed, include the generation time, scope and generating user, and audit the export.
- **Outputs → Post:** File; audit entry.
- **Business Rules:** BR-DAT-002
- **Dependencies:** –
- **AC:**
  - AC1: Given an export containing personal data, Then the audit log records who exported what scope.

### FR-RPT-008 — Organization-level dashboard
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-09
- **Actors:** Organization Owner, Branch Manager (primary)
- **Trigger:** Opening the dashboard.
- **Preconditions:** –
- **Inputs:** Period, branch filter.
- **Behavior:** The system shall show key indicators (today's appointments and queue, revenue vs collected, overdue preventive doses, low stock, open alerts, boarding occupancy) across the user's branches, with drill-down to the reports.
- **Outputs → Post:** Dashboard.
- **Business Rules:** BR-SEC-002
- **Dependencies:** FR-RPT-001, FR-RPT-002
- **AC:**
  - AC1: Given a Branch Manager of 2 of 5 branches, Then the dashboard aggregates only those 2.
