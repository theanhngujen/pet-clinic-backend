# STD 08 – Performance, Operations and Deployment

Level L6 on staging (same image and Compose stack as production, [SDS 09](../../design/09-nfr-deployment-ops.md)). Load model: SRS 07 §1 planning volumes (`planning-load` seed). Each performance test runs 3 times; the median is reported (STP R-03). Targets marked NEED VALIDATION are measured and reported, not gated (STP G-03).

## 1. Performance and scalability

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NFR-001 | NFR-PERF-01 | P1 | L6 | Branch with full roster, 30 days of bookings | k6: availability queries, 1–3 services, planned peak rate, 15 min | Run | p95 ≤ 2 s; error rate < 1% |
| TC-NFR-002 | NFR-PERF-02 | P1 | L6 | Same | Mix: open pet, check-in, save draft, record payment | Run | Server p95 ≤ 1 s in pilot and ≤ 500 ms commercially |
| TC-NFR-003 | NFR-PERF-03 | P2 | L6 | 1 year of data | Interactive report; report > 10,000 rows | Run | Interactive p95 ≤ 5 s; large report → `202`, completes via J14, notification sent; no synchronous timeout |
| TC-NFR-004 | NFR-PERF-04 | P2 | L6 | Two staff clients polling | Item status change | Measure | Visible to the other client ≤ 5 s |
| TC-NFR-005 | NFR-SCAL-01 | P3 | L6 | 2× planning load | Run TC-NFR-001/002 profile | Run | Report results; on the single free-tier VM this is informational (OD-12) |
| TC-NFR-007 | NFR-AUD-03 | P2 | L6 | 1 year audit of one org | Audit searches | Run | ≤ 5 s |
| TC-NFR-008 | Soak | P2 | L6 | Planning load | 4 h soak | Run | No memory growth trend; no connection pool exhaustion (≤ 30 connections); stable p95 |

## 2. Observability and operations

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NFR-020 | NFR-OBS-01 | P1 | L4 | – | Any request | Inspect log line | JSON structured; `requestId`, `orgId`, `userId` as IDs; see TC-SEC-073 for PII |
| TC-NFR-021 | NFR-OBS-02 | P2 | L6 | Monitoring stack | Induce: 5xx burst, slow endpoint, job lag, notification failures, callback failures | Run | Each alert rule fires and resolves |
| TC-NFR-022 | NFR-OBS-03 | P3 | L4 | – | Request calling gateway stub | Trace | One trace with outbound span and same trace ID in logs |
| TC-NFR-023 | NFR-MNT-01 | P1 | L3 | – | `ApplicationModules.verify()` | Build | No cycles; no access to non-published types of other modules |
| TC-NFR-024 | NFR-MNT-03 | P1 | CI | Test report | Map `@Tag` BR IDs to the MUST rules of the release | Report | Each MUST BR of the release has ≥ 1 passing test |
| TC-NFR-025 | NFR-INT-02 | P2 | L4 | Data with Vietnamese diacritics | CSV/XLSX export | Export | UTF-8 (CSV with BOM for Excel); diacritics preserved; documented columns |
| TC-NFR-026 | NFR-SCAL-02 | P2 | L4 | – | Onboard a new tenant via API only | Flow | No code/schema change; tenant usable |

## 3. Backup, restore and deployment

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-NFR-040 | NFR-BKP-01 | P1 | L6 | WAL-G to R2 enabled | Write marker rows each minute; stop at T | Restore to T−1 min into a fresh VM | Rows up to T−1 min present (RPO measured against 15 min pilot / 5 min commercial); backups encrypted |
| TC-NFR-041 | NFR-BKP-02 | P1 | L6 | Quarterly pilot / monthly commercial | Full restore drill | Runbook | Report exists; app passes `smoke` on the restored DB |
| TC-NFR-042 | NFR-DR-01 | P3 | L6 | – | Rebuild from scratch (new VM, IaC/Compose, restore) | Drill | Time measured against RTO 8 h pilot / 2 h commercial |
| TC-NFR-043 | NFR-BKP-01 | P1 | L6 | – | Object storage files | Restore check | Files referenced by `stored_file` exist after restore (or versioning recovers them) |
| TC-NFR-044 | SDS 09 CI/CD | P1 | CI | Tag build | Build `linux/arm64` image; deploy to staging; Flyway runs; smoke | Pipeline | Image runs on ARM VM; migration applied once; smoke passes; rollback to previous tag works with expand/contract schema |
| TC-NFR-045 | SDS 09 | P2 | L6 | Third-party images | Pull PostgreSQL, ClamAV, Caddy, WAL-G for arm64 | Pull | All available for arm64 (readiness spike) |
| TC-NFR-046 | NFR-AVL-01 | P3 | Prod | Uptime monitor | Monthly | Report | Availability reported (target 99% pilot / 99.5% commercial) |
| TC-NFR-047 | NFR-AVL-02 | P3 | Process | Maintenance | Planned deploy | Check | Outside 07:00–21:00 local, announced ≥ 48 h |
| TC-NFR-048 | NFR-PRV-05 | P2 | Review | OD-01 | Hosting region | Review | Region recorded; cross-border obligations decided (blocker B-05/OD-01) |
