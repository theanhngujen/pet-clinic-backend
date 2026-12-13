# 00 – Executive Summary

| Field | Value |
|---|---|
| Document ID | PHSMS-00 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [SRS](SRS.md), [README](README.md), [20 Roadmap](20-mvp-and-release-roadmap.md), [22 Review Report](22-requirements-review-report.md) |

## What PHSMS is

PHSMS is a multi-tenant platform for veterinary clinics, veterinary hospitals and pet-care centres in Vietnam. Each organization runs its branches on the platform. Pet owners use one account to book services, receive reminders, pay, and keep a health record for each pet. The owner decides who can see that record.

It covers six service groups:

- vaccination
- medical examination
- spa/grooming
- pet hotel/boarding
- laboratory
- advanced surgery

All six use one shared order, inventory and billing model.

## Key design choices

See the [decision register](19-assumptions-and-open-questions.md) for the status of each original proposal and the [backend decision index](backend-decisions.md) for the approved scope.

| Decision | Choice | Why |
|---|---|---|
| Tenancy (DEC-01) | Tenant = Organization; Branch = sub-scope | Fits single clinics and chains |
| Pet identity (DEC-02) | Platform-level pet; organization-owned clinical records; consent-based sharing | Continuity for owners without leaking one clinic's data to another |
| Money (DEC-03) | Each organization is the merchant of record | Avoids holding customer funds, which needs an intermediary payment licence |
| Visits (DEC-04) | Appointment → ServiceOrder → items, staff assignments, resource reservations | One model for multi-service visits, walk-ins and unplanned work |
| Surgery boundary (DEC-05) | Recovery and discharge are inside the surgery case; general inpatient care is out of scope | Makes "surgery in scope, inpatient out" consistent |
| Releases (DEC-07, DEC-19) | R1 = core + exam, vaccination, prescription; laboratory in R2 | A clinic needs clinical records on day one; R1 is kept feasible |
| Architecture direction (DEC-11) | Modular monolith | No microservices for their own sake |

## Size of the requirement set

The original inventory was counted on 2026-12-08. Release totals were refreshed on 2026-12-11.

| Item | Count |
|---|---|
| Actors | 25 (16 human, 9 system) |
| Business objectives / business requirements | 9 / 18 |
| Modules | 20 |
| Functional requirements | 222 (MUST 160, SHOULD 52, COULD 9, WONT 1) |
| Acceptance criteria at FR level | 251 |
| Business rules | 132 |
| Non-functional requirements | 64 |
| Use cases | 45 (30 detailed) |
| Workflows / state machines | 14 / 21 |
| Scenarios | 37 (30 required + 7 additional) |
| Risks / decisions / open questions / assumptions | 18 / 19 / 16 / 12 |

## Releases

| Release | Content | FRs |
|---|---|---|
| R1 – MVP | Core platform, exam, vaccination, prescription, basic inventory, billing, notifications, reports | 149 |
| R2 | Grooming, boarding, laboratory, customer experience, Zalo, e-invoice, custom roles | 50 |
| R3 | Advanced surgery | 18 |
| R4 | Enhancements | 5 |

The roadmap contains no time or cost estimates; the pilot has one backend developer working with AI agents.

## What must happen before development commitment

1. **Field validation.** Problem statements and market claims are hypotheses (OQ-01, RRI-25).
2. **Legal review** of:
   - personal data protection and hosting (OQ-14);
   - drug rules (OQ-09);
   - rabies reporting (OQ-08);
   - retention (OQ-10);
   - surgical consent validity (OQ-04);
   - unclaimed animals (OQ-07).
3. **Provider choices** for payment (OQ-15) and Zalo (OQ-16).
4. **Stakeholder review** of the 19 decisions and the 26 review findings (7 open).

The quality gate passed for stakeholder review only. Nothing in this set is Approved.
