# 01 – Architecture, Constraints and Technology Stack

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-01 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [SDS](SDS.md), [02 Modules](02-domain-modules.md), [09 Deployment](09-nfr-deployment-ops.md), [11 ADRs](11-risks-decisions.md) |

## 1. System context

```mermaid
flowchart LR
  subgraph FE["Frontend repository (separate)"]
    OP["Owner portal SPA/PWA (UI-01)"]
    SC["Staff consoles SPA (UI-02..UI-05)"]
  end
  subgraph BE["This repository"]
    API["PHSMS Backend API<br/>Spring Boot modular monolith"]
    DB[("PostgreSQL 17")]
  end
  OBJ[("Object storage<br/>S3-compatible (EXT-07)")]
  PG["Payment gateways (EXT-01)"]
  EM["Email provider (EXT-02)"]
  SMS["SMS provider (EXT-03)"]
  ZL["Zalo ZNS (EXT-04, R2)"]
  GO["Google OIDC (EXT-05)"]
  MAP["Maps/geocoding (EXT-06)"]
  EI["E-invoice provider (EXT-09, R2)"]
  OP -- "HTTPS REST/JSON (OpenAPI)" --> API
  SC -- "HTTPS REST/JSON (OpenAPI)" --> API
  API --> DB
  API -- "upload / signed URL" --> OBJ
  OP -.->|GET signed URL| OBJ
  API <--> PG
  API --> EM
  API --> SMS
  API --> ZL
  API <--> GO
  API --> MAP
  API <--> EI
```

- The browser talks only to the API and, for downloads, to short-lived signed object URLs (NFR-SEC-07).
- Gateways and providers call back through `/api/v1/webhooks/**` (see [04](04-api-design.md#9-webhooks)).
- EXT-08 (external labs) and EXT-10 (calendar sync) are DEFERRED. An ICS attachment in email covers EXT-10 (COULD).

## 2. Architectural constraints

| ID | Constraint | Source | Design consequence |
|---|---|---|---|
| C-01 | Backend and frontend are separate Git repositories | Brief | The API is the only integration surface. No server-side rendering of UI. |
| C-02 | REST API; OpenAPI is the shared contract | Brief | Contract-first ([ADR-004](11-risks-decisions.md#2-architecture-decision-records)); breaking-change checks in CI |
| C-03 | Java 25, Maven | `pom.xml`, `.mvn/`, `.idea/misc.xml` | Stack in §4 |
| C-04 | Modular monolith, no microservices | DEC-11, NFR-MNT-01 | One deployable; module rules enforced by tests |
| C-05 | Tenant = Organization; shared database with tenant key | DEC-01, NFR-SCAL-02 | `org_id` on every tenant row; RLS defence in depth |
| C-06 | Organization is merchant of record | DEC-03, BR-FIN-009 | Per-organization gateway credentials; no platform wallet |
| C-07 | Prefer free-tier deployment; avoid over-engineering | Brief | No broker, no Redis, no Kubernetes ([09](09-nfr-deployment-ops.md)) |
| C-08 | Vietnamese locale, VND, Asia/Ho_Chi_Minh | NFR-LOC-01..04, BR-DAT-008 | Integer VND; UTC instants; branch-local business dates |
| C-09 | PDP law; hosting location open | NFR-PRV-05, OQ-14 | Region is configuration; OD-01 blocks production |
| C-10 | No built-in medical parameters | ASM-11, BR-MED-005 | Protocols, ranges, prices are tenant data (NFR-MNT-02) |
| C-11 | No offline mode; retries must not duplicate | ASM-09, NFR-REL-01 | `Idempotency-Key` on commands |

## 3. Architectural style

Each feature owns its domain and use cases under the module. The diagram describes responsibilities within a feature, not folders: a feature package such as `booking/internal/appointment` holds its controller-facing use case, aggregate and persistence adapter side by side (Q08). Web adapters sit in a `web` package of the module.

**Modular monolith with ports and adapters per module** (DECIDED: DEC-11; tooling PROPOSED: ADR-001).

```mermaid
flowchart TB
  subgraph Module["Each business module (e.g. booking)"]
    WEB["web: controllers implementing generated OpenAPI interfaces, DTO mapping"]
    APP["use cases: command/query services, transactions, authorization checks"]
    DOM["domain: aggregates, state machines, policies, domain events"]
    PERS["persistence adapters: concrete JdbcClient classes, SQL, row locks"]
    PORT["ports (interfaces): external providers such as payment, messaging, storage"]
    PROV["provider adapters: implement the ports"]
    API_["api (published): interfaces + DTOs other modules may call"]
    WEB --> APP --> DOM
    APP --> PERS
    PERS --> DOM
    APP --> PORT
    PROV -.->|implements| PORT
    APP -.->|implements| API_
  end
  OTHER["Other modules"] -->|"call published api only"| API_
  OTHER -.->|"consume published events"| API_
```

Interfaces exist only at real boundaries (Q63): the published module API and external providers. Persistence adapters are concrete classes inside the feature, because PostgreSQL is the only store and the integration tests run against it. A repository interface is added only where a second implementation or independence is actually needed.

Rules:

1. A module owns its tables (one PostgreSQL schema). No other module writes them (NFR-MNT-01).
2. Cross-module calls go through the target module's `api` package or through domain events. Repositories and entities are module-internal.
3. Synchronous in-transaction calls are allowed only where the SRS requires atomicity across modules (NFR-DI-01: source record + stock issue + charge line). See [07 §2](07-transactions-concurrency.md#2-transaction-boundaries).
4. Everything else that crosses modules (notifications, reminders, reporting projections) is asynchronous via the outbox.
5. The module dependency graph is acyclic and verified in CI (Spring Modulith `verify()`). ArchUnit checks the shape inside modules: HTTP and servlet types only in `web` packages, nothing outside `web` depends on it, and aggregates and value types never touch JDBC (`ArchitectureTest`).

## 4. Technology stack

| Concern | Choice | Status | Notes |
|---|---|---|---|
| Language / runtime | Java 25 (LTS), virtual threads enabled | DECIDED (pom) | `spring.threads.virtual.enabled=true` |
| Build | Maven with wrapper | DECIDED (.mvn) | Multi-module Maven is not needed; one artifact with packages per module |
| Framework | Spring Boot 4.x (latest GA), Spring MVC | PROPOSED ADR-002 | Blocking MVC + virtual threads; WebFlux not needed |
| Module boundaries | Spring Modulith 2.x | PROPOSED ADR-001 | `ApplicationModules.verify()`, event publication registry, module docs |
| Persistence | Spring JdbcClient for aggregate writes, queries, locks and jobs | Accepted Q10 | PostgreSQL 17 and Flyway |
| Database | PostgreSQL 17 with `pg_trgm`, `unaccent`, `btree_gist`, `citext` | PROPOSED ADR-003 | RLS available (SRS 17 §2) |
| Migrations | Flyway, one folder per module, expand/contract | PROPOSED | Runs at startup in each environment |
| API contract | OpenAPI 3.1 YAML; `openapi-generator` (spring, interfaces only) | PROPOSED ADR-004 | Controllers implement generated interfaces |
| Validation | Jakarta Bean Validation (syntax) + domain guards (semantics) | PROPOSED | See [05 §3](05-business-logic.md#3-validation-layers) |
| Security | Spring Security 7, OAuth2 resource server (Nimbus JOSE, ES256), Argon2id | PROPOSED ADR-005 | No external IdP |
| 2FA | TOTP (RFC 6238); OTP via SMS/email | PROPOSED | NFR-SEC-02 |
| Caching | Caffeine (in-process) | PROPOSED | Tenant ID in every key (THR-03) |
| Rate limiting | Bucket4j (in-process; PostgreSQL backend when > 1 instance) | PROPOSED | NFR-SEC-06 |
| Jobs | Spring `@Scheduled` + ShedLock (JDBC) | PROPOSED ADR-008 | [08](08-notifications-jobs.md) |
| Outbox | Spring Modulith event publication registry (JDBC) | PROPOSED ADR-007 | NFR-REL-02 |
| Documents | OpenHTMLtoPDF (PDF), FastExcel (XLSX), Commons CSV | PROPOSED | UI-06, NFR-INT-02 |
| Object storage client | AWS SDK v2 S3 client | PROPOSED | Works with Cloudflare R2 / MinIO |
| File scanning | Apache Tika (type detection) + ClamAV sidecar | PROPOSED | NFR-SEC-07; DA-09 |
| Observability | Micrometer, OpenTelemetry, Logback JSON | PROPOSED | NFR-OBS-01..03 |
| Testing | JUnit 5, Testcontainers (PostgreSQL), RestAssured, OpenAPI request/response validator, ArchUnit | PROPOSED | [09 §4](09-nfr-deployment-ops.md#4-cicd) |
| Packaging | Multi-stage `Dockerfile` (Temurin 25 JRE), `docker-compose.yml` for local and VM | DECIDED (files exist) | Content defined in [09](09-nfr-deployment-ops.md) |

Deliberately **not** used (over-engineering for the planned scale, ASM-06): Kafka/RabbitMQ, Redis, Kubernetes, service mesh, GraphQL, CQRS with separate stores, event sourcing, Keycloak.

## 5. Runtime view

```mermaid
flowchart LR
  subgraph Process["phsms-api (one JVM)"]
    HTTP["HTTP layer<br/>filters: request-id, rate limit, auth, tenant context"]
    MODS["Business modules"]
    OUTBOX["Event publication registry<br/>(after-commit listeners)"]
    SCHED["Scheduler + ShedLock<br/>(jobs J01..J23)"]
    DISP["Notification dispatcher"]
  end
  HTTP --> MODS
  MODS -->|"same tx"| DB[("PostgreSQL")]
  MODS --> OUTBOX --> MODS
  SCHED --> MODS
  DISP --> EXT["Providers"]
```

- One process serves HTTP and runs jobs. A Spring profile (`worker` / `web`) can split them into two containers later without code changes (NFR-SCAL-01).
- The stateless HTTP tier scales horizontally. In-process caches and rate limits then switch to their PostgreSQL-backed variants ([11 DA-03](11-risks-decisions.md#3-design-assumptions)).

## 6. Cross-cutting concerns

| Concern | Design | Requirement |
|---|---|---|
| Request context | Filter builds `RequestContext` (user, session, active context, org, branch scope, locale, request ID) from the access token; stored in a scoped value for the request thread | BR-SEC-001, BR-SEC-003 |
| Tenant context in DB | Each transaction runs `SET LOCAL app.org_id = …` (and `app.bypass_rls` only for platform jobs) | [06 §4](06-security.md#4-tenant-isolation) |
| Identifiers | UUIDv7 generated in the application; never sequential numbers in URLs | BR-SEC-012, ADR-012 |
| Human-readable numbers | Invoice, receipt, quotation and sample numbers from `document_sequence` per branch, type and year | FR-PAY-014, FR-LAB-003 |
| Money | `long` VND in Java, `bigint` in DB, `Money` value type; half-up rounding per line | NFR-DI-02, ADR-013 |
| Time | `Instant` (UTC) for events; `LocalDate` + branch `ZoneId` for business dates; injectable `Clock` | BR-DAT-008, NFR-LOC-02 |
| Localization | `Accept-Language` (vi-VN default, en-US) selects error-message language; data stays in its own language | NFR-LOC-01, NFR-USA-02 |
| Configuration | Clinic policies and thresholds are tenant data; platform settings in `platform.setting`; secrets in environment | NFR-MNT-02, NFR-SEC-10 |
| Audit | Synchronous audit write in the same transaction | BR-DAT-002 |
| Errors | RFC 9457 problem details with stable codes | [05 §7](05-business-logic.md#7-error-handling) |

## Approved backend decisions

### Q07

**Deployment and architecture.** Deploy one Spring Modulith application. Organize business modules with hexagonal boundaries and one PostgreSQL database. Keep domain state and external adapters inside their owning modules.

### Q08

**Packages by feature.** Give each module a published API and internal feature packages, for example booking/internal/appointment and booking/internal/availability. Keep code for a use case together.

### Q10

**Persistence.** Use Spring JdbcClient for reads and writes, explicit SQL for row locking and Flyway for schema evolution. Keep SQL in the owning module.
