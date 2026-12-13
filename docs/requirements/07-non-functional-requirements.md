# 07 – Non-functional Requirements

| Field | Value |
|---|---|
| Document ID | PHSMS-07 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [17 Security & Privacy](17-security-and-privacy.md), [08 External Interfaces](08-external-interface-requirements.md), [19 Assumptions](19-assumptions-and-open-questions.md) |

## 1. Sizing targets (Q31)

| Load-test profile | Organizations | Branches | Concurrent users, all roles | Appointments per day |
|---|---:|---:|---:|---:|
| Pilot | 20 | 50 | 200 | 1,000 |
| Commercial MVP | 300 | 600 | 5,000 | 20,000 |

Size the staff/owner traffic mix from pilot observations. The earlier 2 TB year-one file estimate remains an assumption.

Each NFR block below gives its category, the requirement, the rationale, the measurement or verification method, the acceptance criteria, the priority and the validation status.

## 2. Security (NFR-SEC)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-SEC-01 | Passwords are hashed with a modern adaptive algorithm. Password policy: minimum length 8 for owners and 10 for staff (PROPOSED), with a breached-password check. | Credential theft | Code review; config test | No plaintext or reversible password storage | MUST | PROPOSED |
| NFR-SEC-02 | 2FA is available for all users and enforced for privileged roles (BR-SEC-010). | Account takeover | Functional test | Privileged sign-in without a second factor fails | MUST | PROPOSED |
| NFR-SEC-03 | Every API enforces server-side authorization (tenant, branch, object). An automated suite tests IDOR and cross-tenant access for every endpoint. | Broken access control is the top web risk | Automated authorization test suite in CI; penetration test before go-live | 100% of endpoints are covered by negative tests; no critical or high pen-test findings open at release | MUST | PROPOSED |
| NFR-SEC-04 | All traffic uses TLS 1.2+ and HSTS. No mixed content. | Confidentiality | Scanner | TLS scan grade A (or equivalent) | MUST | PROPOSED |
| NFR-SEC-05 | Personal and clinical data are encrypted at rest (storage and backups). Highly sensitive fields (identity numbers, provider secrets) are additionally encrypted at field level. | Data breach impact | Config review | Encryption is enabled on all data stores and backups | MUST | PROPOSED |
| NFR-SEC-06 | Rate limiting on authentication, OTP, search and public endpoints. OTP: expiry ≤ 5 min, ≤ 5 attempts, resend cooldown (PROPOSED values). | Brute force, SMS pumping | Load and abuse tests | Limits are enforced; alerts on abuse | MUST | PROPOSED |
| NFR-SEC-07 | File uploads: type allow-list checked by content (not extension), size limit (PROPOSED 20 MB), malware scan, private storage, short-lived signed URLs (PROPOSED ≤ 10 min), image metadata stripped for owner-shared photos, never executed or served from the application origin. | File upload vulnerabilities | Security tests with malicious files | Malicious samples are rejected; no public object URLs | MUST | PROPOSED |
| NFR-SEC-08 | Payment integration: the amount is computed on the server, callback signatures are verified, the amount and currency are checked against the intent, there are no card data in PHSMS (gateway-hosted pages), and replay is protected by idempotency. | Payment manipulation | Test with tampered callbacks | Tampered or replayed callbacks have no effect and raise alerts | MUST | PROPOSED |
| NFR-SEC-09 | QR codes and verification codes contain only opaque random tokens (≥ 128 bits of entropy). Tokens are revocable and expiring. The landing page shows the minimal data chosen by the owner. | QR data exposure | Review; test | No personal data is decodable from the QR content | SHOULD | PROPOSED |
| NFR-SEC-10 | Secrets (gateway keys, provider tokens) are stored in a secrets manager or encrypted, never logged, masked in the UI, and rotatable. | Secret leakage | Review; log scan | No secrets in logs or repositories | MUST | PROPOSED |
| NFR-SEC-11 | Security testing: OWASP ASVS Level 2 is the target baseline (PROPOSED). Dependency vulnerability scanning on every build. | Systematic assurance | ASVS checklist; SCA tool | No known critical vulnerabilities at release | MUST | PROPOSED |
| NFR-SEC-12 | Five-minute access tokens, strict refresh rotation and per-context timeouts (Q42). Validate session state and current grant version against PostgreSQL on every request. | Revocation effectiveness (BR-SEC-006) | Test | The next request after commit is denied on every instance | MUST | CONFIRMED |

## 3. Privacy (NFR-PRV)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-PRV-01 | Data minimisation: each data field has a documented purpose. Optional fields stay optional. | Law 91/2025/QH15 | Data inventory review | The inventory covers 100% of personal-data fields | MUST | NEED VALIDATION |
| NFR-PRV-02 | Consents (privacy notice, marketing, sharing, photos) are versioned, timestamped and withdrawable, with proof retained. | Lawful basis evidence | Test | Every consent is retrievable with its version and time | MUST | NEED VALIDATION |
| NFR-PRV-03 | Data subject requests are fulfilled within the statutory deadline (**deadline to be confirmed**). | Legal | Process test | The workflow tracks the deadline | MUST | NEED VALIDATION |
| NFR-PRV-04 | Clinical data is never used for marketing or analytics across tenants without anonymisation and a lawful basis. | Trust; law | Review | No cross-tenant identifiable analytics | MUST | PROPOSED |
| NFR-PRV-05 | Hosting location: prefer hosting in Vietnam. If data is hosted or processed abroad, complete the cross-border transfer obligations under the PDP law. | Legal | Legal review | Decision recorded before go-live (OQ-14) | MUST | NEED VALIDATION |
| NFR-PRV-06 | Notifications contain no clinical details. Sensitive content is accessed only after authentication. | Exposure through SMS, Zalo or email | Template review | No diagnosis or result values in message bodies | MUST | PROPOSED |

## 4. Performance (NFR-PERF)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-PERF-01 | Availability search for one branch and up to 3 services returns in ≤ 2 s at p95 under the planning load. | Booking conversion | Load test | p95 ≤ 2 s at the planned peak | MUST | CONFIRMED |
| NFR-PERF-02 | Common staff interactions (open pet, check-in, save draft, record payment) respond in ≤ 1 s at pilot p95 and ≤ 500 ms at commercial p95 on the server. | Front-desk speed | Load test, APM | p95 ≤ 1 s pilot or 500 ms commercial | MUST | CONFIRMED |
| NFR-PERF-03 | Reports over 10,000 rows (PROPOSED) or 1 year run asynchronously with notification on completion. Interactive reports render in ≤ 5 s at p95. | Avoid timeouts | Test | No synchronous report > 30 s | SHOULD | PROPOSED |
| NFR-PERF-04 | In-app status updates (queue, item progress) appear to other users within 5 s (polling or push). The transport technology is a design choice. | Operational coordination | Test | ≤ 5 s propagation at p95 | SHOULD | PROPOSED |
| NFR-PERF-05 | Event notifications are dispatched to the provider within 2 min of the triggering event at p95. | Timeliness | Monitoring | p95 ≤ 2 min | SHOULD | PROPOSED |

## 5. Scalability (NFR-SCAL)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-SCAL-01 | The system supports the planning volumes in §1 with linear scaling of the stateless tier. | Growth | Load test at 2× planning load | Meets NFR-PERF at 2× | SHOULD | PROPOSED |
| NFR-SCAL-02 | Adding a tenant requires no code or schema change (shared multi-tenant model with a tenant key). | Onboarding cost | Review | A tenant is onboarded through the UI only | MUST | PROPOSED |
| NFR-SCAL-03 | File storage is separate from the transactional database. | Storage growth | Review | – | MUST | PROPOSED |

## 6. Availability (NFR-AVL)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-AVL-01 | Monthly availability ≥ 99% (pilot) or ≥ 99.5% (commercial), excluding announced maintenance. | Clinics depend on the system during opening hours | Uptime monitoring | Monthly report | MUST | CONFIRMED |
| NFR-AVL-02 | Planned maintenance falls outside 07:00–21:00 local time and is announced ≥ 48 h ahead. | Clinic hours | Process | – | SHOULD | PROPOSED |
| NFR-AVL-03 | Degraded mode: if the gateway, email or messaging provider is down, core operations continue (booking at the desk, clinical records, offline payment recording), and outbound messages are queued. | Third-party failure | Chaos test | Core flows work with providers disabled | MUST | PROPOSED |

## 7. Reliability (NFR-REL)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-REL-01 | Commands in BR-DAT-007 are idempotent. A retry after a timeout never duplicates effects. | Double payment or deduction | Fault-injection tests | Zero duplicates under retry tests | MUST | PROPOSED |
| NFR-REL-02 | A domain change and its outgoing events (notifications, stock, audit) are committed consistently. No event is lost and none is emitted for a rolled-back change. | Consistency | Design review; tests | No lost or ghost notifications in tests | MUST | PROPOSED |
| NFR-REL-03 | Scheduled jobs (hold expiry, reminders, overdue checks) are safe to run twice and resume after a failure. | Reliability | Tests | A double run produces no duplicates | MUST | PROPOSED |

## 8. Usability (NFR-USA)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-USA-01 | A trained receptionist checks in a booked pet in ≤ 30 s and registers a walk-in with a new customer in ≤ 2 min (PROPOSED). | Front-desk adoption | Usability test with pilot staff | 80% of test users meet the target | SHOULD | NEED VALIDATION |
| NFR-USA-02 | The UI is Vietnamese by default and English optional. Clinical free text is accepted in any language. | Market | Review | All UI strings are externalised | MUST | PROPOSED |
| NFR-USA-03 | Responsive layout: the owner portal works on mobile browsers (installable PWA is COULD). Staff screens work on tablets ≥ 10" and desktop. | Devices used in clinics | Device test matrix | Core flows pass on the agreed matrix | MUST | PROPOSED |
| NFR-USA-04 | Error messages explain what happened and what to do, never expose technical details, and keep entered data. | Productivity | Review | – | SHOULD | PROPOSED |

## 9. Accessibility (NFR-ACC)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-ACC-01 | Owner-facing web meets WCAG 2.1 AA (PROPOSED target). Staff UI meets the same for colour contrast and keyboard navigation of core flows. | Inclusion | Automated audit plus manual check | No AA violations in core flows | SHOULD | PROPOSED |

## 10. Maintainability (NFR-MNT)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-MNT-01 | *(Technical design suggestion)* A modular monolith whose module boundaries follow §2 of [05](05-functional-requirements/README.md), with no direct cross-module data writes. Microservices are not required (DEC-11). | Small team | Architecture review | Module dependency rules are enforced by tooling | SHOULD | PROPOSED |
| NFR-MNT-02 | Policies, thresholds, templates and clinical content are data (configuration), not code. | Per-clinic variation | Review | No clinic-specific code branches | MUST | PROPOSED |
| NFR-MNT-03 | Each business rule marked MUST has automated tests referencing its BR ID. | Regression safety | CI report | ≥ 1 test per MUST rule | MUST | PROPOSED |
| NFR-MNT-04 | External APIs are versioned. Breaking changes need a new version. | Integrations | Review | – | SHOULD | PROPOSED |

## 11. Interoperability (NFR-INT)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-INT-01 | Payment, messaging, e-invoice and storage providers are accessed through adapters, so a provider can be replaced without changing domain logic. | Vendor change | Review | – | SHOULD | PROPOSED |
| NFR-INT-02 | Data exports use documented CSV/XLSX/JSON formats with UTF-8 encoding. | Portability | Test | Vietnamese diacritics are preserved | MUST | PROPOSED |
| NFR-INT-03 | Veterinary clinical data standards are not mandated. Revisit if referral exchange grows (OQ-06). | Proportionality | – | – | COULD | PROPOSED |

## 12. Data integrity (NFR-DI)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-DI-01 | Stock issue, its source record and its charge line are committed atomically, or none of them is. | No orphan deductions | Tests | No partial outcomes under fault injection | MUST | PROPOSED |
| NFR-DI-02 | Money is stored as integer VND (no floating point). Rounding rules are documented for percentage discounts and taxes. | Accuracy | Code review; tests | Totals reconcile exactly | MUST | PROPOSED |
| NFR-DI-03 | A daily integrity job checks the ledger against on-hand, allocations against invoices, and pending payments older than N hours, and reports anomalies. | Early detection | Job report | Anomalies are alerted | SHOULD | PROPOSED |

## 13. Concurrency control (NFR-CON)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-CON-01 | Capacity reservations are serialised per resource so that concurrent requests cannot exceed capacity (BR-SCH-001). | Double booking | Concurrency test: 50 parallel requests for 1 unit | Exactly 1 success | MUST | PROPOSED |
| NFR-CON-02 | Optimistic locking on editable records (BR-DAT-006). | Lost updates | Test | A stale write is rejected | MUST | PROPOSED |
| NFR-CON-03 | Payment allocation and voucher usage are serialised per invoice and per voucher. | Double payment, over-redemption | Concurrency test | No over-allocation | MUST | PROPOSED |

## 14. Auditability (NFR-AUD)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-AUD-01 | The audit log is append-only and tamper-evident (e.g. hash-chained or write-once storage) and stored separately from the operational data permissions. | Trust, disputes | Review; test | An attempted modification is detectable | MUST | PROPOSED |
| NFR-AUD-02 | Audit retention is ≥ the retention period of the related records (OQ-10). | Legal | Policy | – | MUST | NEED VALIDATION |
| NFR-AUD-03 | The audit log is searchable by actor, target record, pet and period within the requester's scope. | Investigations | Test | Search returns within 5 s for 1 year of one organization | SHOULD | PROPOSED |

## 15. Observability (NFR-OBS)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-OBS-01 | Structured logs with correlation IDs. No personal or clinical data in logs (only IDs). | Debugging without leakage | Log review | PII scan of logs finds nothing | MUST | PROPOSED |
| NFR-OBS-02 | Metrics and alerts: error rate, latency, job lag, notification failure rate, payment callback failures, queue depth. | Operations | Dashboard review | Alerts are defined for each | MUST | PROPOSED |
| NFR-OBS-03 | Tracing across external calls (gateway, messaging). | Incident analysis | Review | – | SHOULD | PROPOSED |

## 16. Backup and recovery (NFR-BKP) and disaster recovery (NFR-DR)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-BKP-01 | Automated backups of the database and files with point-in-time recovery. **RPO ≤ 15 minutes in pilot and ≤ 5 minutes commercially**. Backups are encrypted and stored in a separate location or account. | Data loss | Restore test | RPO is met in a test | MUST | CONFIRMED |
| NFR-BKP-02 | A restore test is done quarterly in pilot and monthly commercially. | Untested backups fail | Test record | A test report exists each quarter | MUST | CONFIRMED |
| NFR-DR-01 | **RTO ≤ 8 hours in pilot and ≤ 2 hours commercially** for a full-region outage, with a documented DR runbook. | Continuity | DR drill | The drill meets the RTO | SHOULD | CONFIRMED |
| NFR-DR-02 | The ability to restore a single tenant's data to a point in time without affecting other tenants (logical restore) is a SHOULD for R2. | Tenant mistakes | Test | – | SHOULD | PROPOSED |

## 17. Localization (NFR-LOC)

| ID | Requirement | Rationale | Verification | Acceptance criteria | Priority | Status |
|---|---|---|---|---|---|---|
| NFR-LOC-01 | Locale vi-VN by default; en-US optional. | Market | Test | – | MUST | PROPOSED |
| NFR-LOC-02 | Formats: VND without decimals with Vietnamese grouping, dates dd/MM/yyyy, 24-hour clock, Asia/Ho_Chi_Minh by default (BR-DAT-008). | Market | Test | – | MUST | PROPOSED |
| NFR-LOC-03 | Addresses use the current Vietnamese administrative structure from an updatable reference source (structure changed in 2025; source NEED VALIDATION, OQ-11). | Data quality | Review | Reference data can be updated without a release | MUST | NEED VALIDATION |
| NFR-LOC-04 | Search and sorting handle Vietnamese diacritics (accent-insensitive search). | Usability | Test | Searching "Nguyen" finds "Nguyễn" | MUST | PROPOSED |

## Approved backend decisions

### Q31

**Sizing targets.** Size the initial pilot for 20 organizations, 50 branches, 200 concurrent users and 1,000 appointments/day. Design and load-test the commercial MVP for 300 organizations, 600 branches, 5,000 concurrent users and 20,000 appointments/day. These are test targets.

### Q40

**Pilot and commercial objectives.** Pilot / commercial targets respectively: monthly availability 99% / 99.5%, ordinary API p95 1 s / 500 ms, availability search p95 2 s at both stages, RPO 15 / 5 minutes, RTO 8 / 2 hours. Use daily backups plus continuous WAL and restore drills quarterly / monthly. Validate on the intended infrastructure before promising an SLA.
