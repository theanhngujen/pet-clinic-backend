# PHS-33 CI run and VM deployment (PHS-01 follow-up)

Status: needs-info
Delivery: open
Priority: P1
Blocked by: 01
Open decisions: GitHub repository and remote; VM (OD-01 hosting, OD-03 domains)

## Scope

Run the existing `.github/workflows/ci.yml` on GitHub, push the arm64 image to GHCR, deploy to the VM with Docker Compose. Split from PHS-01 on 2026-12-10.

## Requirements

NFR-MNT-04, NFR-SEC-11. Every `AT-<FR>.ACn` of these FRs applies (STD §3).

## Tests

TC-API-002, TC-NFR-044, TC-NFR-045

## Acceptance criteria

- Every CI gate runs and fails on a seeded violation
- CI-built arm64 image serves health on the VM
- Shared definition of done: slice paths added to `src/main/resources/openapi/openapi.yaml` first (OD-17); Flyway migration, RLS policy, grants and audit in the slice; listed tests automated and green; module boundaries verified.

## Comments
