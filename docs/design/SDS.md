# Software Design Specification (Backend) – PHSMS

The [approved backend decision index](../requirements/backend-decisions.md) links the 70 product owner decisions to their detailed specifications.

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS |
| Version | 0.1.0 |
| Status | Product owner baseline Q01–Q70 approved; outstanding external validation tracked separately |
| Last Updated | 2026-12-11 |
| Source of truth | [SRS 0.1.0](../requirements/SRS.md) (requirements win on any conflict) |
| Scope | Backend repository only. The frontend is a separate repository that integrates through the REST API. |

## 1. Purpose and scope

This SDS describes how the PHSMS backend realises the SRS. It covers the server, database, integrations and operations. It does not cover UI design or frontend code.

- **Integration contract:** [openapi.yaml](../../src/main/resources/openapi/openapi.yaml) (OpenAPI 3.1). Owned by this repository and consumed by the frontend repository.
- **Requirement IDs** (FR, BR, NFR, SM, DEC, OQ, RSK, ASM, EXT, UC) are the SRS IDs, unchanged. The SDS adds its own IDs only for design items (ADR, DA, OD, TR, J, E).
- **Not restated:** business meaning, workflows and state machines stay in the SRS. This SDS links to them and adds only technical detail.

## 2. Document map

| # | Document | Content |
|---|---|---|
| 01 | [Architecture](01-architecture.md) | Context, constraints, style, tech stack, runtime view, cross-cutting concerns |
| 02 | [Domain and modules](02-domain-modules.md) | Module catalogue, dependency rules, domain events, class diagrams |
| 03 | [Data model](03-data-model.md) | Conventions, ERDs, schema, constraints, indexes, data dictionary |
| 04 | [API design](04-api-design.md) | REST conventions, CORS, auth integration, errors, endpoint catalogue |
| – | [openapi.yaml](../../src/main/resources/openapi/openapi.yaml) | OpenAPI 3.1 contract (R1 core; extended per module) |
| 05 | [Business logic](05-business-logic.md) | Command pipeline, validation, state machines, algorithms, sequence diagrams, error catalogue |
| 06 | [Security](06-security.md) | Authentication, authorization, tenant isolation, CORS/CSRF, files, secrets, audit, threats |
| 07 | [Transactions and concurrency](07-transactions-concurrency.md) | Transaction boundaries, locking, idempotency, outbox |
| 08 | [Notifications and jobs](08-notifications-jobs.md) | Notification pipeline, scheduler, job catalogue, async work |
| 09 | [NFRs, deployment and operations](09-nfr-deployment-ops.md) | NFR realisation, free-tier deployment, CI/CD, monitoring, backup/DR |
| 10 | [Traceability](10-traceability.md) | FR → module → API matrix (generated), BR/SM/DEC mapping |
| 11 | [Risks, ADRs and open items](11-risks-decisions.md) | Technical risks, ADRs, design assumptions, open decisions |
| 12 | [Readiness review](12-readiness-review.md) | Implementation readiness verdict, fixes, SRS issues, blockers |

Where each requested diagram type lives:

| Diagram | Location |
|---|---|
| System context, containers, layering | [01 §1, §5](01-architecture.md) |
| Module dependencies, class diagrams | [02 §2, §5](02-domain-modules.md) |
| ERD | [03 §4](03-data-model.md) |
| Sequence diagrams | [05 §6](05-business-logic.md), [06 §2](06-security.md) |
| State diagrams (technical) | [07 §4–5](07-transactions-concurrency.md), [08 §2](08-notifications-jobs.md); business state machines stay in [SRS 11](../requirements/11-state-machines.md) |
| Deployment and CI/CD | [09 §3–4](09-nfr-deployment-ops.md) |

## 3. Design baseline

| Item | Baseline |
|---|---|
| Requirements | 222 FR, 132 BR, 64 NFR, 21 SM, 19 DEC (all PROPOSED in the SRS) |
| Release focus | R1 (149 FRs) is designed in detail. R2–R4 are designed at table and endpoint level, so that R1 needs no rework. |
| Existing technical decisions | Java 25, Maven (`pom.xml`, `.mvn/`), Docker (`Dockerfile`, `docker-compose.yml`, both still empty), modular monolith (DEC-11), shared multi-tenant database (DEC-01, [SRS 17 §2](../requirements/17-security-and-privacy.md#2-multi-tenancy-model-dec-01)) |
| Repository | Backend only. No application code exists yet. |

## 4. Status labels used in this SDS

| Label | Meaning |
|---|---|
| **DECIDED** | Follows an SRS decision (DEC-xx) or an existing repository fact |
| **PROPOSED** | A new design choice, recorded as an ADR in [11](11-risks-decisions.md#2-architecture-decision-records) |
| **ASSUMPTION** | DA-xx, taken as true without confirmation ([11 §3](11-risks-decisions.md#3-design-assumptions)) |
| **OPEN** | OD-xx, needs a decision before the affected work starts ([11 §4](11-risks-decisions.md#4-open-design-decisions)) |

## 5. Key design decisions (summary)

| ADR | Decision |
|---|---|
| ADR-001 | Modular monolith on Spring Boot 4 + Spring Modulith; one deployable, one database |
| ADR-003 | PostgreSQL 17, schema per module, `org_id` tenant key, composite tenant FKs and row-level security as defence in depth |
| ADR-004 | Contract-first OpenAPI 3.1 in this repository; frontend generates its client from tagged versions |
| ADR-005 | In-house authentication: 5-minute JWT access token + rotating refresh token in an HttpOnly cookie |
| ADR-007 / 008 | No message broker or Redis: transactional outbox (Modulith event registry) and DB-backed jobs with ShedLock |
| ADR-009 | Pessimistic lock per resource for capacity; optimistic `version` + `If-Match` for editable records |
| ADR-014 | Free-tier reference deployment: one always-free VM with Docker Compose, Cloudflare R2, WAL-G backups |

## 6. Blocking open decisions

These must be closed before the affected work starts. The full list is in [11 §4](11-risks-decisions.md#4-open-design-decisions).

| ID | Decision | Blocks |
|---|---|---|
| OD-01 | Hosting location under the PDP law (OQ-14) | Production go-live |
| OD-02 | Payment provider(s) (OQ-15) | FR-PAY-006, FR-PAY-007 provider adapter |
| OD-05 | Retention periods (OQ-10) | Purge and anonymisation jobs |
| OD-12 | Free tier vs NFR-AVL-01 / NFR-BKP-01 / NFR-DR-01 | Production SLA |
| OD-16 | SM-01/SM-19 vs BR-FIN-008 late-payment gap in the SRS | R1 build commitment |
