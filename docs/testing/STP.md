# PHSMS Backend – Software Test Plan (STP)

| Field | Value |
|---|---|
| Document ID | PHSMS-STP |
| Version | 0.1.0 |
| Status | Test plan aligned with the approved Q01–Q70 baseline. External pilot gates remain open. |
| Date | 2026-12-11 |
| Inputs | [SRS 0.1.0](../requirements/SRS.md), [RTM](../requirements/16-traceability-matrix.md), [AC framework](../requirements/15-acceptance-criteria.md), [SDS 0.1.0](../design/SDS.md), [Readiness review](../design/12-readiness-review.md) |
| Test design | [STD.md](STD.md) |

## 1. Purpose and scope

This plan covers the **backend repository only**: the REST API (`/api/v1`), domain logic, PostgreSQL schema, background jobs, the outbox and the provider adapters. The frontend repository tests its UI against the same OpenAPI contract and owns the UI-only NFRs.

| In scope | Out of scope (owner) |
|---|---|
| R1 (MVP) functional requirements: 149 FRs (114 MUST, 35 SHOULD) | UI, usability, accessibility, PWA (frontend): NFR-USA-01..04, NFR-ACC-01, NFR-LOC-01/02 display formatting |
| R1 business rules, SM-01..07, SM-14, SM-17..20 | R2/R3/R4 FRs and rules (LAB, SUR, GRM, HTL, CX, packages): designed per release (§10 G-01) |
| Security suites TS-01..TS-05 ([15 §5](../requirements/15-acceptance-criteria.md)) | Provider-side behaviour (gateway, SMS, email): stubbed |
| Transactions, concurrency, idempotency, outbox, jobs J01..J19, J22, J23 | Legal sufficiency of retention, rabies reporting and Rx rules (legal review) |
| Backend NFRs: performance, reliability, audit, observability, backup/restore, deployment | Pen test execution (external vendor, pre-go-live gate) |
| R1 end-to-end scenarios from AC-REL-02 | Pilot day (AC-REL-03, business sign-off) |

## 2. Test basis and traceability

The SRS is the source of truth. The plan **reuses** the existing artefacts and does not restate them:

| Artefact | Reused as | Test ID convention |
|---|---|---|
| FR acceptance criteria (251, in [05](../requirements/05-functional-requirements/README.md)) | API acceptance tests. Expected result = the AC text | `AT-<FR-ID>.ACn` (e.g. `AT-FR-APT-003.AC1`) |
| RTM ([16](../requirements/16-traceability-matrix.md)) | FR → BR → UC → SC links; coverage is computed against it | – |
| Scenarios SC-01..37 ([14](../requirements/14-business-scenarios.md)) | End-to-end tests | `E2E-SC-nn` |
| NFR acceptance column ([07](../requirements/07-non-functional-requirements.md)) | NFR verification | `TC-NFR-…` in STD |
| Security suites TS-01..05 ([15 §5](../requirements/15-acceptance-criteria.md)) | Security test suites | `TC-SEC-…` grouped by suite |
| SDS error catalogue, lock catalogue, job catalogue | Expected error codes, concurrency and job tests | – |

The STD adds **explicit test cases (`TC-…`) only where an AC does not already specify the behaviour**: boundaries, negative paths, state-transition guards, database constraints, concurrency, idempotency, jobs and recovery. Coverage per requirement is in [std/10-traceability.md](std/10-traceability.md).

## 3. Test strategy

### 3.1 Test levels

| Level | Purpose | Scope | Runs in | Share of tests |
|---|---|---|---|---|
| L1 Unit (domain) | Business rules, calculators, state machines, without Spring or DB | Aggregates, value objects, `PriceEngine`, availability, due-status, refund routing | Every build | ~50% |
| L2 Module integration | One module with real PostgreSQL, Flyway schema, transactions, RLS | Repositories, ports, locks, outbox, jobs | Every build | ~25% |
| L3 Architecture | Module boundaries and acyclic graph ([02 §2](../design/02-domain-modules.md#2-module-dependencies)) | Spring Modulith `verify()`, ArchUnit layer rules | Every build | – |
| L4 API / contract | HTTP behaviour against `openapi.yaml`: status, problem codes, headers, auth, pagination | Full app + DB + stubbed providers | Every build | ~15% |
| L5 End-to-end (API) | Cross-module scenarios through the API only | SC-xx, deposit and payment flows | Nightly + release | ~5% |
| L6 Non-functional | Performance, concurrency, resilience, backup/restore, security scans | Staging-like stack | Nightly / weekly / release | – |

### 3.2 Techniques

| Technique | Used for |
|---|---|
| Equivalence classes and boundary values | Configurable thresholds: `min_lead_time`, `max_advance`, `hold_duration`, `free_cancel_window`, `no_show_grace`, `max_reschedules`, `rx_validity_days`, `weight_validity_days`, `finalize_within`, refund thresholds, discount limits, OTP limits. Each is tested at value −1, value, value +1 (time units of the rule) |
| State-transition testing | Every allowed transition once, and every forbidden transition from each state returns `409 INVALID_STATE_TRANSITION` (generated table test) |
| Decision tables | Deposit outcomes (initiator × window × policy), refund routing, owner-approval exceptions (BR-MED-008), RLS role × path |
| Pairwise | Booking set: service types × confirmation mode × deposit policy × channel |
| Fault injection | Kill/rollback between domain write and side effects; provider timeouts; duplicate delivery |
| Concurrency (parallel N) | Capacity, stock, allocation, voucher, idempotency races |
| Contract testing | Schema validation of every response against `openapi.yaml`; `oasdiff` breaking-change gate |

### 3.3 Priority

| Priority | Meaning | Gate |
|---|---|---|
| P1 | MVP critical flow or data-integrity / security / money rule (R1 MUST on booking, check-in, clinical record, vaccination, dispensing, stock, invoice, payment, refund, tenancy, auth) | Must pass for every merge to `main` |
| P2 | Other R1 MUST behaviour | Must pass for release |
| P3 | R1 SHOULD, diagnostics, non-blocking NFRs | Pass or documented deferral by Product Owner (AC-REL-01) |

### 3.4 Test data

- **Seed set `pilot-small`:** 2 organizations (Org A verified, Org B verified), Org A with 2 branches (HCM, HN time zone same), 1 suspended Org C; roles: one user per role template; one user who is staff in Org A and owner of a pet (SC-31/32); one vet employed in Org A and Org B.
- **Catalogue:** exam 20 min, vaccination 15 min (prerequisite screening), grooming 60 min (sequential), deposit policy, `AUTO` and `MANUAL` confirmation services.
- **Inventory:** vaccine item with batches B1 (expires D+30), B2 (expires D+90), B3 expired, B4 quarantined; rx-only drug; multi-dose vial product.
- **Volume set `planning-load`:** generated per SRS 07 §1 planning volumes for performance tests (synthetic, no real personal data).
- Personal data in fixtures is synthetic. Production data is never copied to test environments (NFR-PRV-01).
- Clock: all time-dependent tests use an injectable `Clock`; job tests advance the clock instead of sleeping.

## 4. Environments

| Env | Purpose | Stack | Data |
|---|---|---|---|
| Local / CI | L1–L5 | Testcontainers: PostgreSQL 17 (same extensions, same Flyway scripts, app roles `phsms_app`, `phsms_jobs`, `phsms_xread`, `phsms_report`), WireMock for gateway/SMS/email/OIDC, MinIO for object storage, ClamAV stub (EICAR test file) | Seeded per test class; DB reset by transaction rollback (L2) or schema truncate (L4) |
| Staging | L5–L6, frontend integration | Same Docker Compose as production on the free-tier ARM VM, provider sandboxes | `pilot-small` + `planning-load` |
| Production | Smoke only | – | Synthetic smoke tenant |

Staging and production differ only in configuration (12-factor). The CI image is the image deployed ([09](../design/09-nfr-deployment-ops.md)).

## 5. Tools

| Need | Tool |
|---|---|
| Unit and integration | JUnit 5, AssertJ, Spring Boot Test, Spring Modulith test (`ApplicationModuleTest`, `Scenario` for events), Testcontainers |
| Architecture | Spring Modulith `ApplicationModules.verify()`, ArchUnit |
| API and contract | REST Assured or MockMvc with an OpenAPI response validator; Spectral (lint); oasdiff (breaking changes) |
| Provider stubs | WireMock (gateway callbacks, SMS, email, Google OIDC) |
| Concurrency | JUnit parallel executors with a start barrier; repeated runs (×20) for flaky-race detection |
| Performance | k6 (scripts in the repo, run against staging) |
| Security | OWASP ZAP baseline (API scan with the OpenAPI file), OWASP Dependency-Check or Trivy (SCA), Trivy image scan, gitleaks; ASVS L2 checklist |
| Coverage | JaCoCo, introduced for new business code: ≥ 90% domain, ≥ 80% application. Classify by responsibility within feature packages. Report infrastructure, exclude generated code. |
| Mutation (P1 rules only) | PIT on pricing, refund routing, capacity and due-status calculators |
| Reporting | JUnit XML + Allure; each test tagged with requirement IDs (`@Tag("BR-SCH-001")`) so the CI report proves NFR-MNT-03 |

## 6. Entry and exit criteria

| Stage | Entry | Exit |
|---|---|---|
| Module test (per sprint) | FR meets Definition of Ready ([15 §3.1](../requirements/15-acceptance-criteria.md)); module's paths are in `openapi.yaml` (OD-17) | All P1 and P2 TCs of the module pass; every MUST BR of the module has ≥ 1 passing test (NFR-MNT-03) |
| System test (R1) | All R1 modules merged; staging deployed | AC-REL-01: all `AT-*` of R1 MUST FRs pass; SHOULD passed or deferred |
| E2E / release | System test exit | AC-REL-02 scenarios pass; AC-REL-04: TS-01..05 pass and no open High security finding; NFR P1 tests pass |
| Go-live | Release exit | Restore drill passed (NFR-BKP-02); AC-REL-05 legal items answered |

Suspension: any P1 failure in tenant isolation, money or stock integrity stops the release pipeline until fixed.

## 7. Defect management

| Severity | Definition | Release rule |
|---|---|---|
| S1 Critical | Cross-tenant data exposure, lost/duplicated money or stock, clinical record loss, auth bypass | Blocks release |
| S2 High | P1 behaviour wrong with a workaround; security High | Blocks release |
| S3 Medium | P2 behaviour wrong | Release only with Product Owner acceptance |
| S4 Low | Cosmetic, P3 | Backlog |

Each defect references the failing TC/AT ID and the requirement ID.

## 8. Roles

| Role | Responsibility |
|---|---|
| Backend developers | L1–L4 tests with each change; tags with requirement IDs |
| QA engineer | STD upkeep, L5 scenarios, regression suite, coverage report |
| Architect | L3 rules, concurrency and recovery design review |
| Security reviewer | TS-01..05, ASVS checklist, scans triage |
| Product Owner / BA | AC changes, SHOULD deferrals, SRS-G1/G2 decision |
| Frontend lead | Contract consumer checks against `openapi.yaml` |

## 9. Schedule (by release)

| Phase | Tests |
|---|---|
| Sprint 0 | Test harness, Testcontainers, seed sets, contract validator, CI gates; readiness spikes ([12 §6](../design/12-readiness-review.md#6-sprint-0-verification-spikes)) as executable tests (TC-CON-001, TC-DB-001..004) |
| Per R1 module sprint | Module L1–L4 tests in contract order (OD-17) |
| R1 hardening | L5 scenarios, performance, resilience, restore drill, security suites |
| R2/R3 | STD extension for LAB, SUR, GRM, HTL, packages (G-01) |

## 10. Gaps, risks and blockers

| ID | Type | Description | Impact on testing | Action / owner |
|---|---|---|---|---|
| B-01 | Updated | Product owner approved Q01–Q70 | Use the signed decisions for covered behavior | Review remaining external questions individually |
| B-02 | Resolved Q36 | Linked rebooking, 24 h alternative/refund window and reconciliation | TC-CON-030..034 and E2E-SC-24 | Accepted |
| B-03 | Blocker | Payment provider not chosen (OD-02) | Gateway tests run against a generic WireMock stub; provider-specific signature/refund tests cannot be written | Product Owner |
| B-04 | Blocker | Only 41 operations in `openapi.yaml` | Contract tests exist only for those paths; other modules are tested at L2 until their paths are added (OD-17) | Both repo owners |
| B-05 | Blocker (go-live) | Retention, rabies reporting, Rx-only list, DSR deadline unknown (OQ-08..10, NFR-PRV-03) | Purge/anonymisation, BR-RX-004, BR-VAC-008 export and DSR deadline tests use placeholder configuration | Legal |
| G-01 | Gap | R2/R3 rules (29 LAB/SUR/GRM/HTL BRs, SM-08..13, 15, 16, 21) have no detailed design | Not designed in this STD; only acceptance tests via ACs are listed | Extend per release |
| G-02 | Gap | No scenario-level acceptance for UC-MED-01, UC-RX-01, UC-INV-01 (RRI-20) | Covered by E2E-R1-01 (added in STD, flagged as STD-defined, needs BA review) | BA |
| G-03 | Open evidence | Q40 approves pilot/commercial SLOs. Legal retention and privacy guidance are outstanding. | Benchmark each deployment and run restore drills | PHS-32 and PHS-33 |
| G-04 | Gap | Planning volumes are estimates | Performance results valid only for the pilot sizing | Re-run after pilot |
| G-05 | Gap | Clinical parameter values come from clinic configuration (ASM-11) | Tests use neutral fixture values, not medical defaults | – |
| G-06 | Resolved 2026-12-10 | SDS 05 §5.8 refund routing aligned with BR-FIN-006 (approval only above the branch threshold; Org Owner above the org threshold) | TC-BR-106 now matches SRS and SDS | – |
| G-07 | Resolved | FR-PET-012 links BR-DAT-012 and FR-AUTH-010 links BR-SEC-003 in the FR chapters and RTM | Retain TC-BR-129, E2E-SC-37 and TC-SEC-020 | Verified in documentation |
| R-01 | Risk | Time-dependent jobs are flaky | Injectable clock; no sleeps; jobs called directly at L2 | Dev |
| R-02 | Risk | Concurrency tests on a laptop do not reproduce prod contention | Run concurrency suite on staging nightly too | QA |
| R-03 | Risk | Free-tier VM noisy neighbours distort performance results | Repeat 3 runs; report median | QA |

## Approved backend decisions

### Q66

**Quality gates.** Use JUnit and AssertJ, PostgreSQL 17 Testcontainers, Modulith and ArchUnit, HTTP contract validation, WireMock, k6 and JaCoCo. Introduce coverage gates for new domain logic at 90% and application logic at 80%. Report infrastructure separately and exclude generated code. Trace every MUST business rule to an executable test. Cover tenant isolation, denial, booking and stock contention, duplicate callbacks, rollback, idempotency, illegal transitions and monetary arithmetic.
