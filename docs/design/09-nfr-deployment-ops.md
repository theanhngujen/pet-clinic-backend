# 09 – NFRs, Deployment, CI/CD and Monitoring

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-09 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SRS 07 NFR](../requirements/07-non-functional-requirements.md), [06 Security](06-security.md), [11 ADR-014](11-risks-decisions.md#2-architecture-decision-records) |

## 1. NFR realisation

"FE" marks requirements owned mainly by the frontend repository; the backend part is listed.

| NFR | Design response | Where |
|---|---|---|
| NFR-SEC-01 | Argon2id, password policy, breached-list check | [06 §2.1](06-security.md#21-mechanisms-adr-005) |
| NFR-SEC-02 | TOTP / OTP 2FA, mandatory for privileged roles | 06 §2.1 |
| NFR-SEC-03 | Server-side checks on every endpoint; generated cross-tenant/IDOR negative suite in CI; pen test pre-go-live | 06 §4, §4 below |
| NFR-SEC-04 | TLS at Caddy (auto certificates), HSTS, security headers | 06 §3 |
| NFR-SEC-05 | Encrypted volumes, storage, backups; field-level AES-GCM for C1 | 06 §6 |
| NFR-SEC-06 | Bucket4j limits, OTP rules, SMS budget | 06 §9 |
| NFR-SEC-07 | Upload pipeline, ClamAV, private bucket, signed URLs ≤ 10 min | 06 §7 |
| NFR-SEC-08 | Server-side amounts, callback verification order, idempotency, gateway-hosted pages | [05 §6.1](05-business-logic.md#61-book-with-deposit-and-online-payment-fr-apt-003-fr-pay-006007-br-fin-008), [07](07-transactions-concurrency.md) |
| NFR-SEC-09 | Opaque ≥ 128-bit tokens (R4 passport) | 03 §5.10 |
| NFR-SEC-10 | Secrets from environment/secret store, masked, rotatable `kid`/`key_id` | 06 §6 |
| NFR-SEC-11 | ASVS L2 checklist; Dependabot + OWASP dependency-check + Trivy in CI | §4 |
| NFR-SEC-12 | 5-min access token, authoritative per-request session and permission-version check, refresh rotation, staff idle 30 min | 06 §2.2 |
| NFR-PRV-01 | Personal-data inventory | [03 §7](03-data-model.md#7-personal-data-inventory-anonymisation-targets-br-dat-009) |
| NFR-PRV-02 | Versioned consent records | 03 §5.1, §5.6 |
| NFR-PRV-03 | DSR workflow + deadline job J17 (deadline value open) | [08 §3](08-notifications-jobs.md#3-job-catalogue) |
| NFR-PRV-04 | Reporting is tenant-scoped; no cross-tenant identifiable analytics; platform metrics are aggregate counts | 06 §4 |
| NFR-PRV-05 | Region is configuration; **OD-01** | §3 |
| NFR-PRV-06 | Template lint, non-clinical payloads | 08 §1 |
| NFR-PERF-01 | In-memory slot search over pre-loaded day data, no locks; indexes in 03 | [05 §5.1](05-business-logic.md#51-availability-fr-apt-002-nfr-perf-01) |
| NFR-PERF-02 | Short transactions, tenant-leading indexes, virtual threads, Hikari pool sizing | 01 §4 |
| NFR-PERF-03 | Async export J14 above 10,000 rows or 1 year; statement timeout 30 s on report role | 08 §3 |
| NFR-PERF-04 | ETag polling ≤ 5 s | ADR-011 |
| NFR-PERF-05 | Dispatcher every 10 s; metric on event-to-send latency | 08 §1 |
| NFR-SCAL-01 | Stateless web tier; `web`/`worker` profiles; DB-backed limits when > 1 instance | 01 §5 |
| NFR-SCAL-02 | Shared schema with `org_id`; tenant created by API only | 03 §1 |
| NFR-SCAL-03 | Object storage separate from DB | 01 §1 |
| NFR-AVL-01 | 99% pilot and 99.5% commercial targets; verify each on the target deployment (**OD-12**) | §3 |
| NFR-AVL-02 | Deploys outside 07:00–21:00 ICT; rolling restart < 30 s; announced maintenance | §4 |
| NFR-AVL-03 | Providers behind adapters, outbox and retry; offline payment recording always available | 07 §1 |
| NFR-REL-01 | Idempotency keys + natural unique keys | 07 §4 |
| NFR-REL-02 | Modulith event registry (outbox) | 07 §5 |
| NFR-REL-03 | ShedLock + guards + markers | 08 §2 |
| NFR-USA-01 (FE) | Backend: check-in and walk-in are single calls; p95 ≤ 1 s | 04 §10.6 |
| NFR-USA-02 | Localized error messages; data language-agnostic | 05 §7 |
| NFR-USA-03 (FE) | Backend: compact responses, pagination | 04 §3 |
| NFR-USA-04 | Problem details with actionable `detail`; never technical details | 04 §6 |
| NFR-ACC-01 (FE) | Not applicable to the backend | – |
| NFR-MNT-01 | Spring Modulith verification + ArchUnit in CI | 02 §2 |
| NFR-MNT-02 | Policies, protocols, ranges, templates, prices are tenant data | 01 §6 |
| NFR-MNT-03 | `@Tag("BR-…")` tests; CI report lists MUST rules without tests | §4 |
| NFR-MNT-04 | `/api/v1`, oasdiff breaking check, Deprecation/Sunset | 04 §1 |
| NFR-INT-01 | Ports/SPIs per provider | 02 §3 |
| NFR-INT-02 | CSV (UTF-8 with BOM for Excel), XLSX, JSON exports | 01 §4 |
| NFR-INT-03 | Diagnosis `code`/`code_system` columns optional (OD-09) | 03 §5.6 |
| NFR-DI-01 | Single transaction for source + stock + charge | 07 §2 |
| NFR-DI-02 | `bigint` VND, half-up per line | 05 §5.3 |
| NFR-DI-03 | J09 integrity check | 07 §6 |
| NFR-CON-01 | Resource row lock + peak check; parallel test | 07 §3 |
| NFR-CON-02 | `version` + `If-Match` | 07 §3 |
| NFR-CON-03 | Invoice and voucher serialisation | 07 §3 |
| NFR-AUD-01 | Insert-only + hash chain sealing | 06 §8 |
| NFR-AUD-02 | Audit kept ≥ related records; no purge until OQ-10 | 03 §7 |
| NFR-AUD-03 | Audit indexes; monthly partitions | 03 §5.9 |
| NFR-OBS-01 | JSON logs, request ID, masking | §5 |
| NFR-OBS-02 | Metrics and alerts | §5 |
| NFR-OBS-03 | OpenTelemetry spans around provider calls | §5 |
| NFR-BKP-01 | WAL-G continuous archiving (≤ 60 s segments) + daily base backup to separate storage account; RPO ≤ 15 min pilot / 5 min commercial | §6 |
| NFR-BKP-02 | Quarterly pilot / monthly commercial restore drill to a scratch VM | §6 |
| NFR-DR-01 | Runbook: new VM + compose + restore; RTO target ≤ 8 h pilot / 2 h commercial | §6 |
| NFR-DR-02 (R2) | Single-tenant logical restore: restore PITR copy, export the tenant's rows by `org_id`, import with conflict review | §6 |
| NFR-LOC-01 | `vi-VN` default, `en-US` bundles | 01 §6 |
| NFR-LOC-02 | UTC storage, branch zone, ISO formats in API (formatting in FE) | 04 §3 |
| NFR-LOC-03 | `platform.reference_data` admin units, updatable via API (source OQ-11) | 03 §5.9 |
| NFR-LOC-04 | `unaccent` + `pg_trgm` search columns | 03 §1 |

## 2. Environments

| Environment | Purpose | Data | Deploy trigger |
|---|---|---|---|
| Local | Development | Seed fixtures | `docker compose up` (app, PostgreSQL, MinIO, Mailpit, ClamAV optional) |
| CI | Tests | Testcontainers, ephemeral | Every push / PR |
| Staging | Integration with the frontend's staging; provider sandboxes | Synthetic only (no real personal data) | Merge to `main` |
| Production | Pilot clinics | Real | Tag `vX.Y.Z` + manual approval |

## 3. Deployment

### 3.1 Reference free-tier topology (ADR-014, PROPOSED)

```mermaid
flowchart TB
  subgraph VM["Always-free ARM VM (e.g. Oracle Cloud A1, 4 OCPU / 24 GB, Singapore region)"]
    CADDY["caddy: TLS, HTTP/2, 20 MB body limit"]
    APP["phsms-api container<br/>(JRE 25, -XX:MaxRAMPercentage=60)"]
    PGC[("postgres:17<br/>+ WAL-G archiving")]
    AV["clamav (clamd)"]
    CADDY --> APP --> PGC
    APP --> AV
  end
  APP --> R2[("Cloudflare R2<br/>private bucket: files")]
  PGC --> R2B[("Separate R2 account/bucket:<br/>encrypted backups")]
  APP --> MAIL["Email API (free tier)"]
  APP --> OBS["Grafana Cloud free<br/>(metrics, logs) + Sentry free"]
  UPT["Uptime monitor (free)"] --> CADDY
  FE["Frontend (separate repo)<br/>static hosting, own CI/CD"] --> CADDY
```

| Component | Free-tier choice (PROPOSED) | Limit to watch |
|---|---|---|
| Compute + DB | One always-free ARM VM running Docker Compose (app, PostgreSQL, Caddy, ClamAV) | Single point of failure; provider may reclaim idle free VMs; Vietnam region not available (OD-01) |
| Object storage | Cloudflare R2 (S3 API, no egress fees) | 10 GB free; NFR sizing estimates 2 TB in year 1 → paid tier needed at scale |
| Backups | WAL-G to a second R2 bucket under a different account/credentials | Same 10 GB pool if not separated |
| Email | Free transactional tier of an email API (OD-07) | Daily send caps |
| SMS | No free tier; stub adapter in non-production (DA-05) | Cost per message |
| TLS / DNS | Caddy + Let's Encrypt; DNS at a free DNS provider | Custom domain required (OD-03) |
| Observability | Grafana Cloud free, Sentry developer, free uptime checks | Retention and volume caps |
| CI/CD + registry | GitHub Actions + GHCR | Minutes quota for private repos |

**Alternative (demo only):** PaaS free web service + free serverless PostgreSQL. Rejected for pilot use: instances sleep (jobs J01/J11 stall, cold starts break NFR-PERF), and small DB quotas.

**Scale-up path (no redesign):** managed PostgreSQL with PITR → 2 app instances behind a load balancer (`web` profile) + 1 `worker` → PostgreSQL-backed rate limits and shorter cache TTLs.

### 3.2 Container and configuration

- Images must be `linux/arm64` for the ARM VM (CI builds with buildx; verify arm64 availability of every third-party image, e.g. ClamAV, in sprint 0).
- `Dockerfile`: multi-stage (Maven build with dependency cache → `eclipse-temurin:25-jre` runtime), non-root user, `HEALTHCHECK` on `/actuator/health/liveness`.
- `docker-compose.yml`: services `api`, `postgres`, `caddy`, `clamav`; local overrides add `minio` and `mailpit`.
- Configuration by environment variables only (12-factor): `PHSMS_DB_*`, `PHSMS_CORS_ORIGINS`, `PHSMS_HASH_PEPPER`, `PHSMS_JWT_SIGNING_JWK`, `PHSMS_FIELD_ENCRYPTION_KEYS` (key-encryption keys, `keyId:base64`, first one active; SDS 06 §6), `PHSMS_MESSAGING_CHANNEL`, `PHSMS_STORAGE_*`, `PHSMS_MAIL_*`, `PHSMS_SMS_*`. Secrets live in GitHub Environments and are written to the VM's root-only `.env` by the deploy job.
- Flyway migrations run on application start (single instance); with > 1 instance, a one-off migration job runs before rollout.

## 4. CI/CD

```mermaid
flowchart LR
  PR["Pull request"] --> B["mvn -B verify<br/>unit + Testcontainers ITs"]
  B --> Q["Module verify (Modulith/ArchUnit)<br/>BR-tag coverage report"]
  Q --> C["OpenAPI: Spectral lint<br/>oasdiff vs last API tag or initial PR base<br/>contract tests"]
  C --> S["Security: dependency-check,<br/>gitleaks, CodeQL (if available)"]
  S --> M["Merge to main"]
  M --> IMG["Build linux/arm64 image (buildx, sha tag)<br/>Trivy scan → GHCR"]
  IMG --> STG["Deploy staging (SSH: compose pull/up)<br/>smoke tests"]
  STG --> TAG["Tag vX.Y.Z<br/>+ api-vX.Y.Z contract release"]
  TAG --> APR["Manual approval<br/>(GitHub Environment)"]
  APR --> PRD["Deploy production<br/>outside 07:00–21:00 ICT"]
  PRD --> HC["Health + smoke checks<br/>auto-rollback to previous tag"]
```

| Gate | Fails the build when |
|---|---|
| Tests | Any failing test; authorization negative suite missing an endpoint from the OpenAPI file (NFR-SEC-03) |
| Concurrency suite | NFR-CON-01 parallel booking test does not yield exactly one success |
| Architecture | Module cycle or forbidden dependency (NFR-MNT-01) |
| Contract | Lint errors; breaking change without major version; response not matching schema |
| Security | Critical/high CVE with a fix available (NFR-SEC-11); secret detected |
| Rules | MUST business rule without a tagged test (report; blocking from R1 feature freeze) |

The contract release (`api-vX.Y.Z` tag with `openapi.yaml` attached) is what the frontend repository consumes.

## 5. Monitoring and alerting

| Signal | Source | Alert (PROPOSED) | NFR |
|---|---|---|---|
| Availability | External uptime check on `/actuator/health/readiness` | 2 consecutive failures | NFR-AVL-01 |
| HTTP error rate | Micrometer `http.server.requests` | 5xx > 2 % over 5 min | NFR-OBS-02 |
| Latency | Same, by route | p95 > 1 s (staff routes) or > 2 s (availability) for 10 min | NFR-PERF-01/02 |
| Job lag | Custom gauge per job | Lag > 2× interval | NFR-OBS-02, NFR-REL-03 |
| Outbox | Incomplete publications count / age | > 100 or oldest > 10 min | NFR-REL-02 |
| Notifications | Failure rate per channel | > 10 % over 30 min | NFR-OBS-02 |
| Payments | Callback signature failures; `PENDING` > 30 min | Any signature failure; > 5 stale | NFR-SEC-08 |
| Security | Cross-tenant 404 rate, login failures, OTP volume | Spikes vs baseline | FR-ADM-006 |
| Database | Connections, slow queries (`pg_stat_statements`), disk | Disk > 80 %, slow > 1 s | – |
| Backups | WAL-G last archive age, base backup success | Archive age > 15 min | NFR-BKP-01 |

Logs: JSON to stdout, shipped by the Grafana agent; fields `timestamp, level, requestId, traceId, orgId, userId, route, status, durationMs`; no personal or clinical values (NFR-OBS-01). Traces: OpenTelemetry with spans around gateway, email, SMS and storage calls (NFR-OBS-03).

## 6. Backup and disaster recovery

| Item | Design | NFR |
|---|---|---|
| Database | WAL-G continuous WAL archiving (`archive_timeout = 60 s`) + nightly base backup, encrypted (libsodium), to a separate bucket/account; 35-day retention (PROPOSED) | NFR-BKP-01 |
| Files | Object versioning or daily copy to the backup bucket | NFR-BKP-01 |
| Restore test | Quarterly: restore to a scratch VM, run integrity job J09, record the result | NFR-BKP-02 |
| DR runbook | 1) provision VM from script, 2) `docker compose` from Git, 3) WAL-G PITR restore, 4) DNS switch, 5) verify J09 and audit chain. Target RTO ≤ 8 h pilot / 2 h commercial | NFR-DR-01 |
| Tenant restore (R2) | PITR to a temporary instance → export rows by `org_id` → reviewed import | NFR-DR-02 |

## Approved backend decisions

### Q38

**Caching.** Use Caffeine for catalog and public branch data (5 minutes), reference data (30 minutes) and versioned permissions (at most 30 seconds with invalidation). Recheck revocation in the database on every request. Read transactional availability, stock, payments and editable medical state from PostgreSQL. Evaluate Redis when measurements justify it.
