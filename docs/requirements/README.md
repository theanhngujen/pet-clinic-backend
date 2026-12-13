# PHSMS Requirements – Index

The [approved backend decision index](backend-decisions.md) links the 70 product owner decisions to their detailed specifications.

| Field | Value |
|---|---|
| Document ID | PHSMS-README |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [SRS](SRS.md), [00 Executive Summary](00-executive-summary.md), [CHANGELOG](CHANGELOG.md), [WORK_LOG](WORK_LOG.md) |

This folder holds the requirements for the **Pet Healthcare & Service Management System (PHSMS)**.

- **Start with:** the [Executive Summary](00-executive-summary.md), then the [SRS](SRS.md).
- **Language:** English. Suggested Vietnamese UI terms are in the [Glossary](21-glossary.md).
- **Status:** Q01–Q70 are approved by the product owner. Historical review dates and outstanding external validation are recorded in the relevant registers.

## Documents

| # | Document | Content |
|---|---|---|
| – | [SRS.md](SRS.md) | Entry point; summary of every area with links |
| 00 | [Executive Summary](00-executive-summary.md) | One-page overview for decision makers |
| 01 | [Project Vision & Scope](01-project-vision-and-scope.md) | Vision, problem hypotheses, business model, scope and exclusions, constraints, KPIs |
| 02 | [Business Context & Research](02-business-context-and-research.md) | Vietnamese market and legal findings with sources |
| 03 | [Stakeholders & Actors](03-stakeholders-and-actors.md) | Stakeholders, 25 actors, responsibility and role–permission matrices |
| 04 | [Business Requirements](04-business-requirements.md) | Business objectives, business requirements, service model, processes |
| 05 | [Functional Requirements](05-functional-requirements/README.md) | 222 FRs in 20 module files |
| 06 | [Business Rules](06-business-rules/README.md) | 132 BRs in 5 files |
| 07 | [Non-functional Requirements](07-non-functional-requirements.md) | 64 NFRs with proposed metrics |
| 08 | [External Interface Requirements](08-external-interface-requirements.md) | UI, hardware, external systems, payment and notification rules |
| 09 | [Business Workflows](09-business-workflows/README.md) | 14 workflows in 8 files |
| 10 | [Use Cases](10-use-cases/README.md) | Catalog of 45; 30 detailed specifications |
| 11 | [State Machines](11-state-machines.md) | 21 state machines with transition tables |
| 12 | [Conceptual Domain Model](12-conceptual-domain-model.md) | Entities, aggregates, tenant ownership, versioning |
| 13 | [Data Dictionary](13-data-dictionary.md) | Business-level attributes, scope, lifecycle, retention |
| 14 | [Business Scenarios](14-business-scenarios.md) | 37 cross-module scenarios |
| 15 | [Acceptance Criteria](15-acceptance-criteria.md) | AC conventions, DoR/DoD, release criteria, test suites |
| 16 | [Traceability Matrix](16-traceability-matrix.md) | Generated FR-level RTM with orphan checks |
| 17 | [Security & Privacy](17-security-and-privacy.md) | Data classes, multi-tenancy, threats, record access, consent, audit |
| 18 | [Risk Register](18-risk-register.md) | 18 risks |
| 19 | [Assumptions, Decisions & Open Questions](19-assumptions-and-open-questions.md) | 12 assumptions, 19 decisions, 16 open questions |
| 20 | [MVP & Release Roadmap](20-mvp-and-release-roadmap.md) | R1–R4, MoSCoW, mapping to the proposed phases |
| 21 | [Glossary](21-glossary.md) | Terms and suggested Vietnamese labels |
| 22 | [Requirements Review Report](22-requirements-review-report.md) | 26 review issues and quality gate results |
| – | [CHANGELOG](CHANGELOG.md) | Version history |
| – | [WORK_LOG](WORK_LOG.md) | How the set was produced and its completion status |

## ID conventions

| Prefix | Meaning | Defined in |
|---|---|---|
| BO, BREQ, BP | Business objective, business requirement, business process | 04 |
| ACT, SH | Actor, stakeholder | 03 |
| FR-&lt;MOD&gt;-nnn | Functional requirement | 05 |
| BR-&lt;CAT&gt;-nnn | Business rule | 06 |
| NFR-&lt;CAT&gt;-nn | Non-functional requirement | 07 |
| UI, HW, EXT | Interfaces | 08 |
| WF, SM | Workflow, state machine | 09, 11 |
| UC-&lt;MOD&gt;-nn | Use case | 10 |
| SC-nn | Scenario | 14 |
| AC-REL-nn, &lt;FR-ID&gt;.ACn | Acceptance criteria | 15, 05 |
| THR | Threat | 17 |
| RSK | Risk | 18 |
| ASM, DEC, OQ | Assumption, decision, open question | 19 |
| RRI | Review issue | 22 |

## Diagrams

- Flowcharts, state machines and class diagrams use **Mermaid**.
- Use case diagrams use **PlantUML**.
