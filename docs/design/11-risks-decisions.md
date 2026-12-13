# 11 – Risks, Architecture Decisions and Open Items

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-11 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 18 Risk Register](../requirements/18-risk-register.md), [SRS 19 Decisions & Open Questions](../requirements/19-assumptions-and-open-questions.md) |

## 1. Technical risks

| ID | Risk | SRS link | Likelihood / Impact | Mitigation in this design |
|---|---|---|---|---|
| TR-01 | A native SQL query, report or job forgets the tenant filter | RSK-04, THR-03 | M / H | RLS as a second layer; composite tenant FKs; cross-tenant test fixture for every endpoint; report role restricted to views |
| TR-02 | Free-tier VM is reclaimed, throttled or fails; single point of failure | RSK-18 | M / H | Off-site WAL-G backups, scripted rebuild (RTO ≤ 8 h), uptime alert; paid tier before commercial launch (OD-12) |
| TR-03 | Lock contention on hot resources during reminder-driven booking bursts | RSK-06 | L / M | Per-resource locks, short transactions, availability search lock-free |
| TR-04 | Spring Boot 4 / Java 25 library gaps (generators, Modulith, ShedLock versions) | – | M / M | Pin versions in a BOM; spike in sprint 0; fallback to the previous Boot line on Java 21 is possible without design change |
| TR-05 | OpenAPI drift between repositories | C-02 | M / H | Contract-first generation, response validation in tests, oasdiff gate, tagged contract releases |
| TR-06 | Refresh cookie blocked when frontend and API are on different sites | – | M / H | Same-site domains or reverse-proxy fallback (OD-03) |
| TR-07 | Payment callbacks lost or late after hold expiry | RSK-08 | M / H | Polling J02, expiry J03, BR-FIN-008 flow, daily reconciliation (R2) |
| TR-08 | R1 size (149 FRs) vs a small team | RSK-03 | H / H | Modules map 1:1 to SRS modules; SHOULD items deferrable; R2/R3 tables not created until needed |
| TR-09 | Stock drift between ledger and balance projection | RSK-09 | L / M | Balance updated in the same tx as the ledger; J09 recomputes and alerts |
| TR-10 | Audit sealing lag or gap weakens tamper evidence | NFR-AUD-01 | L / M | J10 every minute, lag alert, external daily head export |
| TR-11 | SMS cost and pumping | RSK-13, THR-12 | M / M | SMS only for critical/OTP in R1 (DEC-12), per-org daily budget, rate limits |
| TR-12 | JSONB snapshots evolve and old documents become unreadable | BR-DAT-003 | M / L | Snapshot schema version field; readers support all versions |
| TR-13 | Data hosted abroad violates PDP cross-border rules | RSK-05 | M / H | Region configurable; legal decision before go-live (OD-01) |

## 2. Architecture Decision Records

Format: context → decision → consequences. Q01–Q70 confirm the decisions identified below. Remaining proposals retain their review status.

| ADR | Title | Decision | Alternatives rejected | Consequences | Traces |
|---|---|---|---|---|---|
| ADR-001 | Modular monolith with Spring Modulith | One deployable; module = top-level package + schema; boundaries verified in CI | Microservices (DEC-11); plain packages without verification | Simple ops; boundary discipline enforced by tests | DEC-11, NFR-MNT-01 |
| ADR-002 | Java 25 + Spring Boot 4 + Maven | Use the existing Java 25/Maven setup; Spring Boot 4.x, Spring MVC with virtual threads | Quarkus/Micronaut (smaller ecosystem for this team); WebFlux (complexity) | Mainstream libraries; TR-04 | `pom.xml` |
| ADR-003 | PostgreSQL, shared schema per module, tenant key + RLS | One PostgreSQL 17 database; schema per module; `org_id` + composite FKs + RLS | DB per tenant; schema per tenant | Cheap onboarding (NFR-SCAL-02); RLS requires `SET LOCAL` discipline | DEC-01, SRS 17 §2 |
| ADR-004 | Contract-first OpenAPI in the backend repo | `openapi.yaml` is the source; server interfaces generated; frontend consumes tagged releases | Code-first springdoc generation; separate contract repo | Contract review before code; CI gates for breaking changes | C-02, NFR-MNT-04 |
| ADR-005 | In-house authentication with JWT + rotating refresh cookie | 5-min ES256 access token in memory; HttpOnly refresh cookie; per-request session check | Keycloak (heavy for free tier), hosted auth SaaS (MAU limits, phone OTP gaps, data residency), server sessions with CSRF tokens | Must implement OTP/TOTP/lockout carefully; ASVS L2 review | NFR-SEC-01/02/12 |
| ADR-006 | Context in session, permissions resolved server-side | Context-bound token, authoritative revocation/version check each request; versioned permissions cached ≤ 30 s | Permissions in JWT | Fast revocation (BR-SEC-006); small tokens | BR-SEC-003 |
| ADR-007 | Outbox via Spring Modulith event publication registry | Events persisted in the producer tx; idempotent listeners | Kafka/RabbitMQ; custom outbox table | No broker to host; at-least-once semantics | NFR-REL-02 |
| ADR-008 | DB-backed jobs with ShedLock | `@Scheduled` + ShedLock + `SKIP LOCKED` batches + markers | Quartz cluster; external cron; Redis queues | Requires an always-on process | NFR-REL-03 |
| ADR-009 | Pessimistic locks for capacity, optimistic for edits | Row locks per resource/employee/pet; `version` + `If-Match` | Exclusion constraints only (cannot express capacity > 1); serializable isolation (retry storms) | Deterministic lock order required | NFR-CON-01/02 |
| ADR-010 | Idempotency-Key store in PostgreSQL | Table with request hash and stored response; natural unique keys as backstop | Client-side dedupe only | Safe retries without offline mode | BR-DAT-007, ASM-09 |
| ADR-011 | Polling instead of push for live status | ETag polling ≤ 5 s | WebSocket/SSE | Simpler hosting; small extra load | NFR-PERF-04 |
| ADR-012 | UUIDv7 identifiers | App-generated UUIDv7 PKs; separate human document numbers | Sequential IDs; UUIDv4 (index locality) | Non-sequential public IDs; sortable | BR-SEC-012 |
| ADR-013 | Integer VND money, half-up per line | `bigint` VND, `Money` value type | Decimal with scale | Exact totals | NFR-DI-02 |
| ADR-014 | Free-tier reference deployment | One always-free VM + Docker Compose + Caddy + R2 + WAL-G | Sleeping PaaS free tiers; Kubernetes | Near-zero cost for pilot; not production-grade availability (OD-12) | C-07 |
| ADR-015 | Tamper-evident audit by hash-chain sealing | Insert-only table + per-minute chain sealing + external head export | Per-row chain in the write path (contention); WORM storage (not on free tier) | Tamper detection with ≤ 1 min window | NFR-AUD-01 |
| ADR-016 | Consent records split by scope | Platform consents in `iam.consent_record`; tenant consents (surgical, emergency, euthanasia) in `medical.consent_record`; one shared consent policy component | One table with nullable `org_id` (weakens RLS) | Physical deviation from SRS 12's single ConsentRecord concept; behaviour unchanged | NFR-PRV-02, SRS 12 |
| ADR-017 | Uploads through the API, downloads by signed URL | Validate and scan server-side; private bucket; ≤ 10 min signed URLs | Direct browser upload with presigned PUT (bypasses content checks) | Upload bandwidth passes through the VM | NFR-SEC-07 |
| ADR-018 | RFC 9457 problem details with stable codes | Error catalogue in 05 §7 | Ad-hoc error bodies | Frontend maps codes to UI messages | NFR-USA-04 |
| ADR-019 | Synchronous in-tx calls only for atomic invariants | Stock + charge + source record in one tx via ports; everything else via events | Saga/compensation across modules | Simple correctness for NFR-DI-01 | NFR-DI-01 |
| ADR-020 | Rich models and explicit SQL | Keep features together; use JdbcClient, module ports and PostgreSQL constraints (Q07–Q13) | Spring Data JPA per aggregate | SQL, tenancy and lock order remain explicit | Q08–Q12 |
| ADR-021 | Global schedule conflicts | Check stable pet and vet identities across tenants through a dedicated conflict-only interface | Per-membership checks | No disclosure of the other clinic or service | Q33, Q48 |

## 3. Design assumptions

| ID | Assumption | Impact if wrong |
|---|---|---|
| DA-01 | Spring Boot 4 and Spring Modulith are in pom.xml and retained (Q07) | Re-plan stack; module design still holds |
| DA-02 | Frontend and API will be served from the same registrable domain in staging and production | Use the reverse-proxy fallback (06 §3) |
| DA-03 | One API instance serves the ASM-06 pilot load; in-process caches and rate limits are acceptable | Switch to PostgreSQL-backed rate limits and shorter TTLs |
| DA-04 | All branches are in Vietnam (default zone Asia/Ho_Chi_Minh) but zone is stored per branch | – |
| DA-05 | SMS provider is chosen later; non-production uses a logging stub | OTP via email only until chosen |
| DA-06 | R1 includes offline settlement and one online gateway (Q36) | Provider selection and credentials remain dependencies |
| DA-07 | Tax categories are stored per line; VAT rules are configured, not coded (OD-10) | Invoice recomputation logic changes |
| DA-08 | Until OQ-10 is answered, clinical, financial and audit data are never purged | Storage grows; acceptable for pilot |
| DA-09 | The VM can host ClamAV (~1.5 GB RAM) | Use an external scanning API or restrict upload types |
| DA-10 | Pilot data stays within free-tier storage limits (DB on VM disk; files ≤ 10 GB) | Paid object storage earlier |

## 4. Open design decisions

| ID | Decision needed | Options | Recommendation | Owner | Needed before | SRS link |
|---|---|---|---|---|---|---|
| OD-01 | Hosting location and cross-border transfer | VN provider; Singapore with PDP transfer dossier | Decide with legal; design is region-agnostic | Legal + Architect | Production go-live | OQ-14, NFR-PRV-05 |
| OD-02 | Payment provider(s) and refund API support | Providers operating in VN | Pick one with per-merchant credentials and refund API | Product Owner | FR-PAY-006 build | OQ-15, EXT-01 |
| OD-03 | Domain topology for frontend and API | Same-site subdomains; reverse proxy; cross-site | **Resolved 2026-12-10:** same-site subdomains of one registrable domain (`app.<domain>`, `api.<domain>`); refresh cookie `SameSite=Strict`, exact-origin CORS allow-list | Both repo owners | First integrated staging | – |
| OD-04 | Default vet clinical read scope across branches | Branch only; organization-wide | Resolved Q47: organization-wide default for veterinarians, configurable | Pilot clinics | R1 build of MED-012 | OQ-03 |
| OD-05 | Retention periods and purge rules | – | Keep everything until decided (DA-08) | Legal | Before purge jobs | OQ-10, BR-DAT-009 |
| OD-06 | SMS provider and brand-name registration | – | Choose before R1 pilot if SMS OTP is required | Product Owner | R1 pilot | EXT-03 |
| OD-07 | Email provider | Free-tier transactional APIs | Any with bounce webhooks and VN deliverability | Architect | Staging | EXT-02 |
| OD-08 | Breached-password check source | Local top-N list; k-anonymity API | Local list (no external call) | Architect | AUTH build | NFR-SEC-01 |
| OD-09 | Diagnosis coding | Free text; clinic list; standard | Free text + optional code columns | Veterinary advisor | MED build | OQ-06 |
| OD-10 | Tax rules on invoice lines | – | Configurable tax categories per line | Finance/legal | PAY build | BR-FIN-015 |
| OD-11 | Administrative address source after 2025 changes | – | Import into `reference_data`; update without release | Business Analyst | ORG/PET build | OQ-11, NFR-LOC-03 |
| OD-12 | Production SLA vs free tier | Free VM; managed DB + 2 instances | Free tier for pilot only; paid managed DB before commercial launch | Sponsor | Commercial launch | NFR-AVL-01, NFR-BKP-01, NFR-DR-01 |
| OD-13 | Originating-clinic agreement for sharing | Owner consent only; both | Model supports both via policy flag | Legal | R2 (FR-PET-011) | OQ-02 |
| OD-14 | Default policy values (hold minutes, thresholds, token lifetimes) | – | Use the approved Q34, Q42 and Q51–Q59 defaults, with overrides limited to the scope of each policy | Product Owner | R1 build | NFR-SEC-06, NFR-SEC-12 |
| OD-15 | Maven `groupId` / root package | – | **Resolved 2026-12-10:** `groupId` and Java package root `vn.phsms` | Team lead | Sprint 0 | – |
| OD-16 | SM-01 / SM-19 vs BR-FIN-008 late payment ([12 §3](12-readiness-review.md#3-srs-issues-requirements-unchanged--need-an-srs-decision)) | Accept design workaround; add SRS transitions | Resolved Q36: adopt the linked rebooking and reconciliation rules ([05 §5.9](05-business-logic.md#59-late-payment-and-intent-expiry-br-fin-008-srs-08-5-p4p5)) and record it in the SRS | Business Analyst | R1 build commitment | BR-FIN-008, SM-01, SM-19 |
| OD-17 | Order in which R1 module paths are added to `openapi.yaml` | – | AUTH → ORG/STF → PET → SVC/RES → APT → MED/VAC/RX → INV → PAY → NOT/RPT/ADM; each before its module build | Both repo owners | Sprint 0 | NFR-MNT-04 |

## 5. Compliance with SRS decisions

| DEC | How the design complies |
|---|---|
| DEC-01 | Tenant key, RLS, context in session ([06 §4](06-security.md#4-tenant-isolation)) |
| DEC-02 | `pet.pet` is platform-level; tenant access via `customer_pet`; claim and merge endpoints |
| DEC-03 | `org.merchant_account` per organization; no platform wallet |
| DEC-04 | `booking` schema mirrors Appointment/Item → ServiceOrder/Item + StaffAssignment + ResourceReservation |
| DEC-05 | SurgeryCase covers recovery and discharge (R3); no inpatient module |
| DEC-06 | Owner endpoints limited to booking, records, payments in R1 |
| DEC-07, DEC-19 | R1 includes MED/VAC/RX; LAB tables and endpoints are R2; R1 lab reports are encounter documents |
| DEC-08 | Append-only ledger, base units, deduct on use, soft reservations, no automatic return |
| DEC-09 | Deposit = Payment `purpose = DEPOSIT` + `deposit_requirement` |
| DEC-10 | `encounter_version` immutable, addenda |
| DEC-11 | ADR-001 |
| DEC-12 | R1 channels: in-app, email, SMS critical only; Zalo adapter R2 |
| DEC-13 | No AI endpoints; nothing computes clinical decisions |
| DEC-14 | Surgery offerings not bookable in owner context |
| DEC-15 | `verification_status` on owner/external records; UI label is FE |
| DEC-16 | No ServiceTask table |
| DEC-17 | Kennel-type capacity is a hard limit through `CapacityService` |
| DEC-18 | SURGERY qualification on the vet; checked by `QualifiedStaffQuery` |
