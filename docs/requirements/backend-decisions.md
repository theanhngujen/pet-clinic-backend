# Approved backend decisions

Product owner baseline, 2026-12-11. Each decision links to its owning specification. The [readiness review](../design/12-readiness-review.md) distinguishes intended behavior, implementation and outstanding external decisions.

## Product and delivery

- [Q01 — Product goal](01-project-vision-and-scope.md#q01)
- [Q02 — Customers and marketplace](01-project-vision-and-scope.md#q02)
- [Q03 — Pet identity](12-conceptual-domain-model.md#q03)
- [Q04 — Clinical scope](17-security-and-privacy.md#q04)
- [Q05 — First working slice](20-mvp-and-release-roadmap.md#q05)
- [Q06 — Delivery constraints](01-project-vision-and-scope.md#q06)

## Software architecture

- [Q07 — Deployment and architecture](../design/01-architecture.md#q07)
- [Q08 — Packages by feature](../design/01-architecture.md#q08)
- [Q09 — Rich Domain Model](../design/02-domain-modules.md#q09)
- [Q10 — Persistence](../design/01-architecture.md#q10)
- [Q11 — Atomic work and events](../design/07-transactions-concurrency.md#q11)
- [Q12 — Data ownership](../design/02-domain-modules.md#q12)
- [Q13 — Architecture governance](../design/02-domain-modules.md#q13)

## Core identities and ERD

- [Q14 — One person, one account](12-conceptual-domain-model.md#q14)
- [Q15 — Walk-in ownership](05-functional-requirements/customer-pet-management.md#q15)
- [Q16 — Shared or reassigned phone](05-functional-requirements/customer-pet-management.md#q16)
- [Q17 — Rehire](05-functional-requirements/staff-resource-management.md#q17)
- [Q18 — Delegation and liability](05-functional-requirements/customer-pet-management.md#q18)
- [Q19 — Transfer to another owner](05-functional-requirements/customer-pet-management.md#q19)
- [Q20 — References across schemas](../design/03-data-model.md#q20)
- [Q21 — Record lifecycle](13-data-dictionary.md#q21)

## Visit, stock and billing

- [Q22 — Booked and performed work](05-functional-requirements/appointment-service-order.md#q22)
- [Q23 — Multiple clinicians](05-functional-requirements/medical-examination-treatment.md#q23)
- [Q24 — Episodes across visits](05-functional-requirements/medical-examination-treatment.md#q24)
- [Q25 — One stock model](05-functional-requirements/inventory-management.md#q25)
- [Q26 — Multi-batch dispensing](05-functional-requirements/prescription-management.md#q26)
- [Q27 — Later pickup](05-functional-requirements/billing-payment.md#q27)
- [Q28 — Settlement allocation](05-functional-requirements/billing-payment.md#q28)
- [Q29 — Partial visit deposit](06-business-rules/inventory-financial-rules.md#q29)
- [Q30 — Independent clinical and financial states](05-functional-requirements/billing-payment.md#q30)

## System design

- [Q31 — Sizing targets](07-non-functional-requirements.md#q31)
- [Q32 — Concurrency](../design/07-transactions-concurrency.md#q32)
- [Q33 — Cross-tenant schedules](../design/07-transactions-concurrency.md#q33)
- [Q34 — Holds](06-business-rules/scheduling-business-rules.md#q34)
- [Q35 — Idempotent commands](../design/07-transactions-concurrency.md#q35)
- [Q36 — Online payment and late capture](../design/05-business-logic.md#q36)
- [Q37 — Outbox](../design/07-transactions-concurrency.md#q37)
- [Q38 — Caching](../design/09-nfr-deployment-ops.md#q38)
- [Q39 — Job execution](../design/08-notifications-jobs.md#q39)
- [Q40 — Pilot and commercial objectives](07-non-functional-requirements.md#q40)

## Authentication and authorization

- [Q41 — Sign-in methods](05-functional-requirements/authentication-authorization.md#q41)
- [Q42 — Session lifecycle](../design/06-security.md#q42)
- [Q43 — Active context](../design/06-security.md#q43)
- [Q44 — RBAC and object policy](../design/06-security.md#q44)
- [Q45 — Role catalogue](05-functional-requirements/authentication-authorization.md#q45)
- [Q46 — Two-factor authentication](05-functional-requirements/authentication-authorization.md#q46)
- [Q47 — Clinical access defaults](17-security-and-privacy.md#q47)
- [Q48 — Tenant isolation](../design/06-security.md#q48)
- [Q49 — Immediate revocation](../design/06-security.md#q49)
- [Q50 — Temporary support access](05-functional-requirements/system-administration.md#q50)

## Clinic policies

- [Q51 — Cancellation policy defaults](06-business-rules/scheduling-business-rules.md#q51)
- [Q52 — Repeated no-shows](06-business-rules/scheduling-business-rules.md#q52)
- [Q53 — Price changes](06-business-rules/inventory-financial-rules.md#q53)
- [Q54 — Approval of additional work](06-business-rules/medical-business-rules.md#q54)
- [Q55 — Interrupted service](05-functional-requirements/appointment-service-order.md#q55)
- [Q56 — Approval matrix](06-business-rules/inventory-financial-rules.md#q56)
- [Q57 — Receivables](05-functional-requirements/billing-payment.md#q57)
- [Q58 — Transfer discrepancy](05-functional-requirements/inventory-management.md#q58)
- [Q59 — Batch lifecycle and recall](05-functional-requirements/inventory-management.md#q59)
- [Q60 — Organization wind-down](05-functional-requirements/organization-management.md#q60)

## Engineering and agent workflow

- [Q61 — Java conventions](../agents/coding-standards.md#q61)
- [Q62 — Use case structure](../agents/coding-standards.md#q62)
- [Q63 — Interfaces and injection](../agents/coding-standards.md#q63)
- [Q64 — HTTP representation](../agents/coding-standards.md#q64)
- [Q65 — Behavior-first delivery](../agents/development-workflow.md#q65)
- [Q66 — Quality gates](../testing/STP.md#q66)
- [Q67 — Flyway evolution](../design/03-data-model.md#q67)
- [Q68 — Git and delivery](../agents/development-workflow.md#q68)
- [Q69 — Agent authority](../agents/development-workflow.md#q69)
- [Q70 — Ticket completion](../agents/definition-of-done.md#q70)
