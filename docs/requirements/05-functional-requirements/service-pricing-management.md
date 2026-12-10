# FR – Service & Pricing Management (SVC)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-SVC |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Inventory & Financial Rules](../06-business-rules/inventory-financial-rules.md), [PAY FRs](billing-payment.md) |

**Module purpose:** service catalogue, branch offerings, pricing models, price versions, surcharges, packages and promotions. Pricing is never hard-coded and never shared across organizations (BR-ORG-003).

---

### FR-SVC-001 — Manage service catalogue
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Organization Owner (primary); Platform Administrator (secondary, platform-wide service categories)
- **Trigger:** Setup.
- **Preconditions:** Organization exists.
- **Inputs:** Service name, platform category (one of the six service groups or a shared category), domain type (`EXAM`, `VACCINATION`, `PROCEDURE`, `LAB_TEST`, `GROOMING`, `BOARDING`, `SURGERY`, `PRODUCT`), species applicability, description.
- **Behavior:** The system shall maintain an organization service catalogue. Each service has a domain type that decides which execution record it creates (encounter, vaccination record, grooming record, lab order, boarding stay, surgery case).
- **Outputs → Post:** Service `ACTIVE`/`INACTIVE`.
- **Business Rules:** BR-DAT-005, BR-ORG-002
- **Dependencies:** FR-ADM-002
- **AC:**
  - AC1: Given a service referenced by past invoices, When deactivated, Then history still shows it and new bookings cannot select it.

### FR-SVC-002 — Configure branch service offering
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-01
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup.
- **Preconditions:** FR-SVC-001.
- **Inputs:** Enabled flag, planned duration (may vary by size or weight tier), buffers, eligibility conditions (species, minimum age, required prior service), online-bookable flag, requires-approval flag.
- **Behavior:** The system shall store the branch-specific offering used by availability, booking and eligibility checks. Services of domain type `SURGERY` cannot be marked online-bookable; only a "surgical consultation" exam can be.
- **Outputs → Post:** Offering active.
- **Business Rules:** BR-SCH-005, BR-ORG-002
- **Dependencies:** FR-RES-002
- **AC:**
  - AC1: Given a `SURGERY` service, When a manager sets it online-bookable, Then the save is rejected with an explanation.

### FR-SVC-003 — Define price lists and pricing models
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Branch Manager, Organization Owner (primary)
- **Trigger:** Setup or price review.
- **Preconditions:** Service offering exists.
- **Inputs:** Pricing model per service: `FIXED`, `WEIGHT_TIER`, `SPECIES_SIZE`, `COAT_TYPE` (combinable with weight), `PER_UNIT` (quantity), `PER_NIGHT`/`PER_DAY`/`PER_HOUR`, `QUOTE_BASED`; amounts in VND; tax category (NEED VALIDATION).
- **Behavior:** The system shall store branch price lists (optionally inherited from the organization default) supporting these models. A price can always be resolved for a given pet and quantity, or the service is reported as "quote required".
- **Outputs → Post:** Price list draft.
- **Business Rules:** BR-ORG-003, BR-FIN-002
- **Dependencies:** FR-SVC-002
- **AC:**
  - AC1: Given weight tiers 0–5 kg and 5–10 kg, When the weight is exactly 5 kg, Then the tier boundary rule (lower-inclusive, configurable) is applied consistently and shown in the estimate.

### FR-SVC-004 — Version prices with effective dates
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Branch Manager (primary)
- **Trigger:** Price change.
- **Preconditions:** Price list exists.
- **Inputs:** New amounts, effective-from date.
- **Behavior:** The system shall create a new price version without changing past versions. Quotations and invoices keep a snapshot of the price used.
- **Outputs → Post:** Version history.
- **Business Rules:** BR-DAT-003, BR-FIN-002, BR-FIN-012
- **Dependencies:** FR-SVC-003
- **AC:**
  - AC1: Given an invoice issued under version 1, When version 2 becomes effective, Then the invoice still shows the version 1 amounts.

### FR-SVC-005 — Define surcharges
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Branch Manager (primary)
- **Trigger:** Setup.
- **Preconditions:** FR-SVC-003.
- **Inputs:** Name, applicable services, amount type (fixed/%), trigger (e.g. matted coat, aggressive behaviour, out-of-hours, late pick-up), owner-approval-required flag.
- **Behavior:** The system shall offer surcharges to staff during execution. Surcharges flagged as approval-required can be added to the bill only after the owner approves.
- **Outputs → Post:** Surcharge catalogue.
- **Business Rules:** BR-GRM-002, BR-FIN-011
- **Dependencies:** FR-GRM-004
- **AC:**
  - AC1: Given an approval-required surcharge without owner approval, When the invoice is generated, Then it is excluded and listed as "pending approval".

### FR-SVC-006 — Define service packages
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Organization Owner (primary); Pet Owner (secondary, purchaser)
- **Trigger:** Commercial offer.
- **Preconditions:** Services exist.
- **Inputs:** Package contents (service × quantity), validity period, price, applicable branches, pet-bound or owner-bound, refund rule for unused entitlement.
- **Behavior:** The system shall sell packages as prepaid entitlements, consume one entitlement per performed service order item, and track remaining balance and expiry.
- **Outputs → Post:** Entitlements.
- **Business Rules:** BR-FIN-013
- **Dependencies:** FR-PAY-004
- **AC:**
  - AC1: Given a 5-bath package with 2 used, When a bath is completed and paid with the package, Then 2 remain, and the consumption is linked to the service order item exactly once.

### FR-SVC-007 — Manage promotions and vouchers
- **Priority:** COULD · **Release:** R4 · **Status:** DEFERRED · **Objective:** BO-06
- **Actors:** Organization Owner (primary)
- **Trigger:** Marketing campaign.
- **Preconditions:** –
- **Inputs:** Code, discount rule, eligibility, usage limits, validity.
- **Behavior:** The system shall validate and apply vouchers at invoicing, enforce usage limits atomically, and record the discount source on the invoice line.
- **Outputs → Post:** Voucher usage.
- **Business Rules:** BR-FIN-016
- **Dependencies:** FR-PAY-004
- **AC:**
  - AC1: Given a single-use voucher, When applied twice concurrently, Then only one application succeeds.

### FR-SVC-008 — Calculate price estimate
- **Priority:** MUST · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-06
- **Actors:** Pet Owner, Receptionist (primary)
- **Trigger:** Booking, quotation, check-in.
- **Preconditions:** Pet data and services selected.
- **Inputs:** Pet (species, latest valid weight, coat type), services, quantities, dates.
- **Behavior:** The system shall compute an itemised estimate showing the pricing basis (tier, nights, etc.). Items whose basis is missing (e.g. no valid weight) are shown as a price range. Quote-based items are shown as "quote required".
- **Outputs → Post:** Estimate (not binding unless converted into an accepted quotation).
- **Business Rules:** BR-FIN-012, BR-PET-007
- **Dependencies:** FR-SVC-003
- **AC:**
  - AC1: Given no weight on file, When estimating a weight-tiered bath, Then the minimum–maximum range is displayed with "final price after weighing".

### FR-SVC-009 — Define service prerequisites and sequencing
- **Priority:** SHOULD · **Release:** R1 · **Status:** PROPOSED · **Objective:** BO-02
- **Actors:** Branch Manager, Veterinarian (primary)
- **Trigger:** Setup.
- **Preconditions:** Services exist.
- **Inputs:** Rules such as "Vaccination requires a same-visit screening outcome = eligible", "Grooming after vaccination in the same visit: allowed/not allowed", "Parallel allowed with …".
- **Behavior:** The system shall apply these rules when ordering appointment items and when staff start an item.
- **Outputs → Post:** Rule set.
- **Business Rules:** BR-SCH-008, BR-VAC-002
- **Dependencies:** FR-APT-003, FR-APT-013
- **AC:**
  - AC1: Given an appointment with grooming and vaccination where the rule says grooming must come first, When booked, Then the proposed schedule orders grooming first.
- **Note:** Which combinations are clinically acceptable is decided by each clinic and is NEED VALIDATION. The system ships no clinical defaults.
