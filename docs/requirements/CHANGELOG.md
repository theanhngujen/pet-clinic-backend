# Changelog

| Field | Value |
|---|---|
| Document ID | PHSMS-CHANGELOG |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [README](README.md), [WORK_LOG](WORK_LOG.md) |

## 2026-12-11 — Backend decision baseline

Product owner approved [Q01–Q70](backend-decisions.md). Updated the owning requirement chapters, designs, acceptance cases, local tickets and agent workflow. R2 now includes FR-AUTH-013. Implementation differences are in the [readiness review](../design/12-readiness-review.md).

## [0.1.0] – 2026-12-08

### Added

- The initial requirement set, written from scratch. The workspace previously held only an empty `docs/srs.md`, which was left unchanged.
- Documents 00–22, SRS.md, README.md, WORK_LOG.md and this changelog. Their content:
  - 25 actors;
  - 9 business objectives and 18 business requirements;
  - 222 functional requirements with 251 acceptance criteria;
  - 132 business rules;
  - 64 non-functional requirements;
  - 45 use cases, 30 of them detailed;
  - 14 workflows and 21 state machines;
  - 37 scenarios;
  - 18 risks, 12 assumptions, 19 decisions and 16 open questions;
  - 26 review issues.

### Changed during the quality gate

- BR-DAT-008 was linked from FR-ORG-003 and FR-HTL-002. BR-VAC-008 was linked from FR-VAC-005 and FR-VAC-010. Before this change, these two rules were not enforced by any FR.
- Assumptions ASM-01 to ASM-05 were realigned to problem statements PRB-01 to PRB-07.
- DEC-19 was added: laboratory moves to R2.
