# 12 – Implementation Readiness Review

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-12 |
| Version | 0.1.0 |
| Last reviewed | 2026-12-11 |
| Inputs | [SRS 0.1.0](../requirements/SRS.md), SDS 0.1.0 ([SDS.md](SDS.md)) |
| Review scope | Original design review on December 10, reconciled with the approved backend baseline on December 11. |

## 1. Verdict

The product owner approved [Q01–Q70](../requirements/backend-decisions.md) on 2026-12-11. Implement approved slices in dependency order. Diagnosis coding, regulatory rules, hosting, retention and provider selection still have named owners and release gates. The December 10 review below is historical.

| Area | Status | Basis |
|---|---|---|
| Requirement coverage | Ready | 222/222 FRs mapped to a module and an API entry ([10](10-traceability.md)); 64/64 NFRs mapped ([09 §1](09-nfr-deployment-ops.md#1-nfr-realisation)); 21/21 SMs mapped ([05 §4](05-business-logic.md#4-state-machine-implementation)) |
| Business rules | Ready for R1 with conditions | All R1 MUST rules have a named mechanism (after §2 fixes). 29 R2/R3 rules (LAB, SUR, GRM, HTL) are only covered by category |
| ERD / schema | Ready for R1 | Constraints map to BRs ([03 §6](03-data-model.md#6-key-constraints-mapped-to-business-rules)); R2/R3 tables are key-column level |
| API contract | Conditional | Conventions, errors, auth and CORS are complete; `openapi.yaml` covers 41 core operations. Each module's paths must be added to the contract and reviewed before that module is built |
| Security | Ready with conditions | Design complete; 2FA scope now matches BR-SEC-010; pen test and ASVS review are pre-go-live gates |
| Transactions / concurrency | Ready | Lock order, idempotency, outbox and integrity checks defined; late-payment gap resolved in design (§3) |
| Deployment | Feasible for pilot only | Free-tier VM works for pilot load; does not meet NFR-AVL-01 / NFR-BKP-01 / NFR-DR-01 guarantees (OD-12); hosting location open (OD-01) |

## 2. Design inconsistencies fixed in this review

| # | Issue | Fix | File |
|---|---|---|---|
| F-01 | Module cycles: `notification` listened to events of modules it could not depend on; `billing` listened to `booking` events while `booking` depends on `billing`; `identity` needed SMS for OTP but channels lived in `notification` | `notification` moved to the top of the graph; deposit outcome and invoice drafting are synchronous downward calls; new low-level `messaging` module for channel adapters; graph re-verified acyclic | [02](02-domain-modules.md) |
| F-02 | Cycles in role grants, org registration and break-glass (`identity` ↔ `staff`/`platform`) | `staff` orchestrates grants via `identity.RoleAssignments`; owner employee created by a same-transaction listener on `OrganizationRegistered`; `BreakGlassGrant` owned by `identity` (`iam` schema), workflow stays in `platform` | [02](02-domain-modules.md), [03](03-data-model.md) |
| F-03 | RLS bypass depended on a session variable any connection could set; owner/sharing/break-glass reads and webhook tenant lookup had no valid DB path | Role-based policies (`phsms_app` tenant-only, fail closed; `phsms_jobs`, new `phsms_xread` read-only role) with separate pools | [03 §1–2](03-data-model.md#2-database-roles), [06 §4](06-security.md#4-tenant-isolation) |
| F-04 | Audit hash chain by `seq` would skip rows committed out of order; partitioned table PK lacked the partition key | Batch sealing by transaction horizon (`xact_id`); PK `(seq, occurred_at)` | [03](03-data-model.md), [06 §8](06-security.md#8-audit-trail) |
| F-05 | `invoice_line.charge_line_id` unique blocked re-billing after an invoice void (SM-18 "charges back to unbilled") | Unique removed; current link kept on `charge_line.invoice_line_id` | [03 §5.8](03-data-model.md#58-billing) |
| F-06 | Diagnosis status `RESOLVED` not in BR-MED-004 (SDS and contract) | Removed; diagnoses immutable after finalize, later status on the episode | [03](03-data-model.md), [openapi](../../src/main/resources/openapi/openapi.yaml) |
| F-07 | 2FA made mandatory for BRANCH_MANAGER/CASHIER, wider than BR-SEC-010 | Mandatory for PLATFORM_*, ORG_OWNER and org-flagged roles only | [06 §2.1](06-security.md#21-mechanisms-adr-005) |
| F-08 | `/me/**` declared owner-only but also held staff and account endpoints; 2FA disable used `DELETE`, which CORS does not allow | Account vs owner `/me` endpoints defined; staff schedule moved to `/staff-schedule`; `POST /me/2fa/totp/disable` | [04](04-api-design.md), [06 §2.4](06-security.md#24-context-switching-fr-auth-012-br-sec-003) |
| F-09 | BR-VAC-007 due window had no data source | `reminder_offset_days`, `grace_days` on protocol step and planned dose | [03](03-data-model.md) |
| F-10 | R1 rules without explicit mechanism: BR-FIN-001, BR-INV-003, BR-INV-007, BR-MED-003, BR-VAC-004, BR-VAC-006, BR-RX-004 | Enforcement table; new job J23 for overdue drafts | [05 §5.10](05-business-logic.md#510-explicit-enforcement-of-other-r1-rules), [08](08-notifications-jobs.md) |
| F-11 | `unaccent()` is not immutable, so the generated search column would fail | Immutable wrapper function | [03 §1](03-data-model.md#1-physical-conventions) |
| F-12 | ARM free-tier VM needs arm64 images | buildx arm64 build; verify third-party images | [09](09-nfr-deployment-ops.md) |

## 3. SRS findings and current disposition

| ID | Finding at review | Current disposition | Owner or decision |
|---|---|---|---|
| SRS-G1 | SM-01 makes `EXPIRED` terminal, but BR-FIN-008 requires re-holding and confirming after a late payment | Re-hold as a **new** appointment linked by `rebooked_from_id` ([05 §5.9](05-business-logic.md#59-late-payment-and-intent-expiry-br-fin-008-srs-08-5-p4p5)) | Resolved under Q36 |
| SRS-G2 | SM-19 makes payment `EXPIRED` terminal, but P4/P5 allow success after expiry | Query gateway before expiring; residual case = reconciliation item | Resolved under Q36 |
| SRS-G3 | The December 10 review preceded product owner approval | Q01–Q70 are approved. Validate remaining items at the gates below. | [Decision index](../requirements/backend-decisions.md) |
| SRS-G4 | No acceptance scenarios for core flows UC-MED-01, UC-RX-01, UC-INV-01 (RRI-20) | FR ACs used as test basis | BA |
| SRS-G5 | Manufacturer recalls across organizations cannot be coordinated (RRI-12) | Per-organization recall only | Product Owner |
| SRS-G6 | BR-RX-004, BR-VAC-008 and retention depend on unresearched law (OQ-08..10, RRI-24) | Configurable flags; nothing purged | Legal |

## 4. Blockers

| When | Blocker | Ref |
|---|---|---|
| ~~Before sprint 0~~ | ~~Frontend/API domain topology (cookie strategy, CORS origins)~~ (resolved 2026-12-10: same-site subdomains) | OD-03 |
| ~~Before sprint 0~~ | ~~Real Maven `groupId`/root package~~ (resolved 2026-12-10: `vn.phsms`) | OD-15 |
| Before remaining affected slices | Validate requirements outside the signed decision scope and review RRI-20 scenarios | SRS-G4 |
| Resolved 2026-12-11 | Q36 accepted linked rebooking and reconciliation | SRS-G1, SRS-G2 |
| Before MED/VAC/RX build | Diagnosis coding; rabies reporting; Rx drug rules | OQ-06, OQ-08, OQ-09 |
| Before PAY online build | Payment provider and refund API | OD-02, OQ-15 |
| Before pilot go-live | Hosting location / cross-border transfer; retention; legal review; pen test | OD-01, OD-05, RRI-24, NFR-SEC-03 |
| Before commercial launch | Paid infrastructure for availability and recovery targets | OD-12 |

## 5. Unresolved decisions

The [design decision register](11-risks-decisions.md#4-open-design-decisions) tracks OD-01 through OD-17, including resolved entries. OD-16 was resolved by Q36.

## 6. Sprint-0 verification spikes

1. Spring Boot 4 + Spring Modulith + ShedLock + openapi-generator on Java 25 (TR-04).
2. RLS with three Hikari pools and `SET LOCAL` per transaction with JdbcClient.
3. NFR-CON-01 test (50 parallel bookings → 1 success) on the real schema.
4. arm64 images (app, PostgreSQL, ClamAV, Caddy, WAL-G) on the target VM; WAL-G restore drill.
5. Refresh-cookie flow end to end with the frontend on the chosen domains.

## Implementation differences at baseline (2026-12-11)

| Area | Evidence in the checkout | Delivery work |
|---|---|---|
| Identity | PHS-01 through PHS-03 delivered. Password login starts an OWNER session. Strict refresh rotation is tested. | PHS-04 adds 2FA and recovery. PHS-05 adds context switching. PHS-07 adds authoritative grant/version checks and employment periods. |
| Database | Flyway has IAM, audit and infrastructure migrations. Since 2026-12-12 identity purges its own expired rows (`iam.purge_expired`, Q12); `infra.run_technical_purge` keeps only audit partitions. | Introduce approved business tables by slice, each with its own purge where needed. |
| Messaging | Identity sends certain messages via in-process after-commit callbacks. | Deliver durable publications, retry and recovery under PHS-13. |
| Domain errors | Since 2026-12-12 the shared `DomainException` types carry a code and rule only; `ProblemAdvice` maps each type to its HTTP status (Q64). ArchitectureTest keeps HTTP and servlet types in `web` packages. | New slices throw the shared domain failures and map nothing in use cases. |
| Build and release | Maven verify, Modulith, Testcontainers and a CI workflow exist. Coverage goals, pre-tag contract comparison, registry and deployment are incomplete. | PHS-33 owns pipeline changes, PHS-32 collects pilot release evidence. No production SLA is implied by the planning targets. |

Open items include OD-01 hosting, OD-02 gateway/provider support, OD-05 retention, OD-06/07 messaging providers, OD-08 password-list source, OD-09/10/11 jurisdiction- or clinic-specific data, and OD-13 legal review of external sharing. Apply Q47 to OD-04 and Q36 to OD-16. Clinical/legal review remains with its assigned owner.
