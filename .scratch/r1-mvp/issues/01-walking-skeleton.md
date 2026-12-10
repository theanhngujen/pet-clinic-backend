# PHS-01 Walking skeleton

Status: ready-for-agent
Delivery: done
Priority: P1
Blocked by: –
Open decisions: –

## Scope

Spring Boot 4 / Modulith app on Java 25 (groupId `vn.phsms`, OD-15), Maven Wrapper, PostgreSQL 17 + Flyway baseline, database roles, management-port health, Dockerfile, docker-compose, CI workflow (verify, Spectral, oasdiff, gitleaks, arm64 build, Trivy).

## Requirements

NFR-MNT-01..04, NFR-OBS-01. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-001, TC-API-004, TC-API-005, TC-DB-001, TC-DB-003, TC-DB-051, TC-NFR-023

## Acceptance criteria

- `./mvnw verify` green with PostgreSQL Testcontainers tests
- Flyway baseline creates extensions and `f_unaccent_lower`; the 5 roles come from `deploy/postgres/initdb` (Flyway role cannot create roles, SDS 03 §2)
- Health `UP` on the management port, 404 on the public port
- arm64 image builds and starts; Trivy finds no fixable critical/high CVE
- Moved: TC-API-002/TC-NFR-044 CI run and VM deployment → PHS-33; TC-API-003, TC-NFR-024 → PHS-02; TC-DB-004 → PHS-11; TC-DB-002 → PHS-32
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments

- 2026-12-10: Local work verified: `./mvnw clean verify` 9 tests green (PostgreSQL 17 Testcontainers), Spectral 0 errors, gitleaks clean, arm64 image smoke and Trivy clean. Closed by user decision; CI run and VM deployment moved to PHS-33.
