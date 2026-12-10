# 08 – External Interface Requirements

| Field | Value |
|---|---|
| Document ID | PHSMS-08 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [03 Actors](03-stakeholders-and-actors.md), [07 NFR](07-non-functional-requirements.md), [PAY](05-functional-requirements/billing-payment.md), [NOT](05-functional-requirements/notification-communication.md) |

## 1. User interfaces

| ID | Interface | Users | Key requirements |
|---|---|---|---|
| UI-01 | Owner portal (responsive web; installable PWA is COULD) | Guest, Pet Owner, Caregiver | Discovery, booking, pet timeline, approvals (add-ons, quotations, consent), payments, notifications, sharing management. Mobile-first (NFR-USA-03). |
| UI-02 | Branch operations console (web, tablet and desktop) | Receptionist, Cashier, Groomer, Boarding Staff, Technicians | Day schedule, queue board, check-in, service order, care log, POS-style payment screen |
| UI-03 | Clinical workspace (web) | Veterinarian, Surgeon, Lab Technician | Encounter (SOAP), orders, prescriptions, vaccination, lab bench, surgery case board |
| UI-04 | Management console | Branch Manager, Organization Owner | Configuration, staff, price lists, policies, reports, approvals |
| UI-05 | Platform admin console | Platform Administrator, Platform Support | Tenant verification and lifecycle, reference data, break-glass, monitoring |
| UI-06 | Printable documents | All | Receipts, prescriptions, referral letters, lab reports, vaccination booklet, consent forms, discharge summaries (PDF, A4 and 80 mm receipt formats) |

Usability and localization: [07 §8](07-non-functional-requirements.md#8-usability-nfr-usa) and [07 §17](07-non-functional-requirements.md#17-localization-nfr-loc).

## 2. Hardware interfaces

| ID | Device | Requirement | Priority |
|---|---|---|---|
| HW-01 | Receipt printer (80 mm) and A4 printer | Print via the browser print dialog. No drivers are required. | SHOULD |
| HW-02 | Barcode/QR scanner (keyboard-wedge) | Sample labels, batch numbers and microchip numbers can be entered through scanner input fields | COULD |
| HW-03 | Label printer | Sample labels and kennel cards printed as PDF sized for labels | COULD |
| HW-04 | Laboratory analysers, monitors | **Out of scope.** Manual entry only (see [01 §6](01-project-vision-and-scope.md#6-out-of-scope-reviewed)). | – |

## 3. Software and communication interfaces

| ID | External system | Direction | Purpose | Requirements | Release | Status |
|---|---|---|---|---|---|---|
| EXT-01 | Payment gateway(s) operating in Vietnam (specific providers TBD) | Out (create intent, refund, query) / In (callback, IPN) | Online deposit and invoice payment | Per-organization merchant credentials (BR-FIN-009); signature verification; idempotent callbacks (BR-FIN-003); status polling for missing callbacks; refund API where supported; settlement report for reconciliation (FR-PAY-013). **Provider selection NEED VALIDATION** (OQ-15). | R1 (SHOULD) | PROPOSED |
| EXT-02 | Email service | Out; In (bounce webhook) | Transactional email | Verified sender domains per organization or a platform default; bounce and complaint handling | R1 | PROPOSED |
| EXT-03 | SMS provider | Out | OTP, critical notifications | Registered brand name as required by Vietnamese carriers (NEED VALIDATION); rate limiting (NFR-SEC-06) | R1 | PROPOSED |
| EXT-04 | Zalo notification service (template-based) | Out; In (delivery status) | Reminders and notifications | Pre-approved templates; mapping of users to phone numbers; consent rules. **Commercial and technical terms NEED VALIDATION** (OQ-16). | R2 | NEED VALIDATION |
| EXT-05 | OAuth provider (Google) | Out / In | Social sign-in | Authorization-code flow with PKCE; no automatic account linking (FR-AUTH-004) | R1 (SHOULD) | PROPOSED |
| EXT-06 | Map and geocoding service | Out | Branch location, distance search | API key restricted by origin; cache geocodes; graceful degradation to a text address | R1 (SHOULD) | PROPOSED |
| EXT-07 | Object storage | Out / In | Documents and images | Private buckets; signed URLs; server-side encryption; lifecycle rules | R1 | PROPOSED |
| EXT-08 | External laboratory systems | In | Structured results | **DEFERRED.** Manual entry and PDF attachment in R2 (FR-LAB-009). | R4 | DEFERRED |
| EXT-09 | E-invoice provider (licensed in Vietnam) | Out / In | Legal e-invoices | Per-organization contract and credentials; issuance, adjustment and replacement flows. **NEED VALIDATION** (BR-FIN-015). | R2 | NEED VALIDATION |
| EXT-10 | Calendar (Google Calendar or ICS) | Out | Owner adds appointments to a personal calendar | An ICS file attachment in emails is sufficient (COULD). Two-way sync is WONT. | R4 | DEFERRED |

## 4. Integration principles

1. **Adapters:** each provider sits behind an interface (NFR-INT-01).
2. **Outbound reliability:** outgoing calls are queued with retries and backoff. Domain state is never rolled back because a provider is down (NFR-AVL-03).
3. **Inbound security:** every webhook is authenticated (signature or secret) and processed idempotently (BR-DAT-007). The raw payload is stored for audit with secrets redacted.
4. **Tenant credentials:** organization-level credentials are isolated per tenant and never shared across tenants (NFR-SEC-10).
5. **No personal data in URLs or query strings** sent to third parties, beyond what each provider strictly requires.

## 5. Payment integration – detailed requirements

| # | Requirement |
|---|---|
| P1 | A payment intent records: organization, target (deposit or invoice), amount computed on the server, currency VND, expiry, idempotency key. |
| P2 | A redirect or return page shows the status as "processing" until the server confirms. It never confirms on the client signal alone. |
| P3 | Callback handling order: verify the signature → look up the intent by reference → compare the amount and currency → check whether the gateway transaction ID was already processed → apply the state change and side effects in one transaction → acknowledge. |
| P4 | If no callback arrives within N minutes (PROPOSED 15), the status is polled. Intents still `PENDING` after expiry are marked `EXPIRED` and reconciled daily. |
| P5 | Success after the hold expired: apply BR-FIN-008. |
| P6 | Refund: call the gateway refund API with an idempotency key. Record the provider refund ID. Handle asynchronous refund results. |
| P7 | Reconciliation: import the daily settlement and match by gateway transaction ID (FR-PAY-013). |

## 6. Notification integration – detailed requirements

| # | Requirement |
|---|---|
| N1 | Channel selection: recipient preference ∩ channels allowed for the category ∩ channels configured by the organization. |
| N2 | Critical categories have a fallback order (e.g. Zalo → SMS → email) and a "call the owner" list on total failure (FR-NOT-005). |
| N3 | Message content follows NFR-PRV-06: no clinical details, and a link to the authenticated portal. |
| N4 | Quiet hours are respected for reminders and marketing, not for critical messages. |
| N5 | Delivery events are stored per message for 90 days (PROPOSED) for support. |
