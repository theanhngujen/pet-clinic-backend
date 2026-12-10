# 10 – Requirements Traceability

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-10 |
| Version | 0.1.0 |
| Status | Draft – **generated**; do not edit §2 by hand |
| Related | [SRS 16 RTM](../requirements/16-traceability-matrix.md), [04 Endpoint catalogue](04-api-design.md#10-endpoint-catalogue), [02 Modules](02-domain-modules.md) |

## 1. Coverage summary

| Check | Result |
|---|---|
| FRs in the SRS | 222 (R1 149, R2 49, R3 18, R4 6) |
| FRs mapped to a design module and an API entry | 222 |
| FRs without a design mapping | none |
| Unknown FR IDs referenced by the SDS | none |

Regenerate with `node tools/gen-design-trace.js` after any change to the SRS FR files or to [04 §10](04-api-design.md#10-endpoint-catalogue). Use cases, scenarios and acceptance criteria trace to these FRs through [SRS 16](../requirements/16-traceability-matrix.md).

## 2. FR → module → API

| FR | Title | Pri | Rel | Module | API / mechanism |
|---|---|---|---|---|---|
| FR-AUTH-001 | Register user account | MUST | R1 | `identity` | POST /auth/register |
| FR-AUTH-002 | Verify contact channel | MUST | R1 | `identity` | POST /auth/verifications · /auth/verifications/{id}/confirm |
| FR-AUTH-003 | Sign in with credentials | MUST | R1 | `identity` | POST /auth/login |
| FR-AUTH-004 | Sign in with OAuth provider | SHOULD | R1 | `identity` | POST /auth/oauth/google |
| FR-AUTH-005 | Recover password | MUST | R1 | `identity` | POST /auth/password-resets · /auth/password-resets/confirm |
| FR-AUTH-006 | Two-factor authentication | MUST | R1 | `identity` | POST /auth/login/2fa · /auth/step-up<br/>POST /me/2fa/totp · /me/2fa/totp/confirm · /me/2fa/totp/disable |
| FR-AUTH-007 | Manage sessions | SHOULD | R1 | `identity` | POST /auth/refresh · /auth/logout<br/>GET, POST /me/sessions · /me/sessions/{id}/revoke |
| FR-AUTH-008 | Provide role templates and permission catalogue | MUST | R1 | `identity` | GET /permissions · /role-templates |
| FR-AUTH-009 | Assign scoped roles to a membership | MUST | R1 | `identity` | GET, POST /employees/{id}/role-assignments · /role-assignments/{id}/revoke |
| FR-AUTH-010 | Enforce tenant-, branch- and object-level authorization | MUST | R1 | `identity` | (all endpoints) |
| FR-AUTH-011 | Revoke access immediately | MUST | R1 | `identity` | POST /employees/{id}/revoke-access |
| FR-AUTH-012 | Switch active organization/branch context | MUST | R1 | `identity` | GET, POST /me/contexts · /auth/context |
| FR-AUTH-013 | Custom organization roles | COULD | R4 | `identity` | GET, POST, PATCH /roles · /roles/{id} |
| FR-ORG-001 | Register organization | MUST | R1 | `organization` | POST /organizations |
| FR-ORG-002 | Verify organization | MUST | R1 | `organization` | POST /organization/verification-requests · /platform/organizations/{id}/verify · /platform/organizations/{id}/reject |
| FR-ORG-003 | Manage branches | MUST | R1 | `organization` | GET, POST, PATCH /branches · /branches/{id} |
| FR-ORG-004 | Manage operating hours and closures | MUST | R1 | `organization` | PUT, POST /branches/{id}/opening-hours · /branches/{id}/closures |
| FR-ORG-005 | Configure booking policy | MUST | R1 | `organization` | GET, POST /branches/{id}/policies/BOOKING |
| FR-ORG-006 | Configure cancellation and no-show policy | MUST | R1 | `organization` | GET, POST /branches/{id}/policies/CANCELLATION |
| FR-ORG-007 | Configure deposit policy | SHOULD | R1 | `organization` | GET, POST /branches/{id}/policies/DEPOSIT |
| FR-ORG-008 | Configure boarding policy | MUST | R2 | `organization` | GET, POST /branches/{id}/policies/BOARDING |
| FR-ORG-009 | Manage organization and branch operational status | MUST | R1 | `organization` | POST /branches/{id}/status-changes · /organization/status-changes |
| FR-ORG-010 | Publish branch public profile | SHOULD | R1 | `organization` | PUT, GET /branches/{id}/public-profile · /public/branches/{id} |
| FR-PET-001 | Create pet profile (owner) | MUST | R1 | `pet` | GET, POST, PATCH /me/pets · /me/pets/{id} |
| FR-PET-002 | Register walk-in customer and pet (staff) | MUST | R1 | `pet` | POST /walk-in-registrations · /me/pet-claims |
| FR-PET-003 | Maintain organization customer file | MUST | R1 | `pet` | GET, POST, PATCH /customers · /customers/{id} · /customers?q= |
| FR-PET-004 | Record pet measurements | MUST | R1 | `pet` | GET, POST /pets/{id}/measurements |
| FR-PET-005 | Record allergies and alerts | MUST | R1 | `pet` | GET, POST, PATCH /pets/{id}/alerts · /pet-alerts/{id} |
| FR-PET-006 | Record identifiers (microchip) | SHOULD | R1 | `pet` | POST /pets/{id}/identifiers |
| FR-PET-007 | Manage authorized caregivers | SHOULD | R1 | `pet` | GET, POST /me/pets/{id}/caregivers · /me/caregiver-delegations/{id}/revoke |
| FR-PET-008 | Transfer pet ownership | SHOULD | R1 | `pet` | POST /me/pets/{id}/ownership-transfers · /me/ownership-transfers/{id}/accept |
| FR-PET-009 | Record pet death | MUST | R1 | `pet` | POST /pets/{id}/death · /me/pets/{id}/death |
| FR-PET-010 | Record owner-provided health history | SHOULD | R1 | `pet` | GET, POST /me/pets/{id}/health-entries |
| FR-PET-011 | Grant and revoke cross-organization sharing | SHOULD | R2 | `pet` | GET, POST /me/pets/{id}/sharing-consents · /me/sharing-consents/{id}/withdraw |
| FR-PET-012 | Merge duplicate customers or pets within an organization | SHOULD | R1 | `pet` | POST /customers/merges · /pets/merges |
| FR-PET-013 | View pet health timeline (owner portal) | MUST | R1 | `records` | GET /me/pets/{id}/timeline |
| FR-PET-014 | QR pet passport | COULD | R4 | `pet` | POST, GET /me/pets/{id}/passport-tokens · /public/passports/{token} |
| FR-STF-001 | Invite employee and create membership | MUST | R1 | `staff` | POST /employees/invitations · /me/invitations/{token}/accept |
| FR-STF-002 | Manage qualifications and licences | MUST | R1 | `staff` | GET, POST /employees/{id}/qualifications · /qualifications/{id}/verify |
| FR-STF-003 | Assign employee to branches | MUST | R1 | `staff` | PUT /employees/{id}/branches |
| FR-STF-004 | Manage rosters and shifts | MUST | R1 | `staff` | GET, POST, PATCH /shifts · /shifts/{id} |
| FR-STF-005 | Record leave and unavailability | MUST | R1 | `staff` | POST /employees/{id}/unavailabilities |
| FR-STF-006 | Define service capabilities | MUST | R1 | `staff` | PUT /employees/{id}/capabilities |
| FR-STF-007 | Reassign work from an unavailable employee | MUST | R1 | `staff` | GET, POST /staff-assignments?needsReassignment=true · /staff-assignments/{id}/reassign |
| FR-STF-008 | Offboard employee | MUST | R1 | `staff` | POST /employees/{id}/offboard |
| FR-RES-001 | Manage resources | MUST | R1 | `resource` | GET, POST, PATCH /resources · /resources/{id} |
| FR-RES-002 | Define resource requirements per service | MUST | R1 | `resource` | PUT /offerings/{id}/resource-requirements |
| FR-RES-003 | Reserve resource capacity for an interval | MUST | R1 | `resource` | POST /resources/{id}/reservations |
| FR-RES-004 | Manage resource operational status | MUST | R1 | `resource` | POST /resources/{id}/status-changes |
| FR-RES-005 | View resource calendar and occupancy | SHOULD | R1 | `resource` | GET /resources/calendar?branchId=&from=&to= |
| FR-SVC-001 | Manage service catalogue | MUST | R1 | `catalog` | GET, POST, PATCH /services · /services/{id} |
| FR-SVC-002 | Configure branch service offering | MUST | R1 | `catalog` | GET, POST, PATCH /branches/{id}/offerings · /offerings/{id} |
| FR-SVC-003 | Define price lists and pricing models | MUST | R1 | `catalog` | GET, POST /price-lists · /price-lists/{id} |
| FR-SVC-004 | Version prices with effective dates | MUST | R1 | `catalog` | POST /price-lists/{id}/versions · /price-versions/{id}/publish |
| FR-SVC-005 | Define surcharges | SHOULD | R1 | `catalog` | GET, POST /price-versions/{id}/surcharges |
| FR-SVC-006 | Define service packages | SHOULD | R2 | `catalog` | GET, POST /packages · /customers/{id}/package-purchases |
| FR-SVC-007 | Manage promotions and vouchers | COULD | R4 | `catalog` | GET, POST /promotions · /vouchers |
| FR-SVC-008 | Calculate price estimate | MUST | R1 | `catalog` | POST /price-estimates · /public/price-estimates |
| FR-SVC-009 | Define service prerequisites and sequencing | SHOULD | R1 | `catalog` | PUT /offerings/{id}/prerequisites |
| FR-APT-001 | Search branches and services | SHOULD | R1 | `booking` | GET /public/branches?near=&service=&date= |
| FR-APT-002 | Query availability for a set of services | MUST | R1 | `booking` | POST /availability-queries · /me/availability-queries |
| FR-APT-003 | Create multi-service appointment | MUST | R1 | `booking` | POST /appointments · /me/appointments |
| FR-APT-004 | Hold slots temporarily | MUST | R1 | `booking` | (part of create; job J01) |
| FR-APT-005 | Confirm or reject appointment | MUST | R1 | `booking` | POST /appointments/{id}/confirm · /appointments/{id}/reject |
| FR-APT-006 | Reschedule appointment | MUST | R1 | `booking` | POST /appointments/{id}/reschedule · /me/appointments/{id}/reschedule |
| FR-APT-007 | Cancel appointment | MUST | R1 | `booking` | POST /appointments/{id}/cancel · /me/appointments/{id}/cancel |
| FR-APT-008 | Register walk-in visit | MUST | R1 | `booking` | POST /service-orders |
| FR-APT-009 | Check in and open service order | MUST | R1 | `booking` | POST /appointments/{id}/check-in |
| FR-APT-010 | Manage visit queue | MUST | R1 | `booking` | GET, POST /branches/{id}/queue · /service-orders/{id}/priority |
| FR-APT-011 | Assign staff and resources to items | MUST | R1 | `booking` | PUT /service-order-items/{id}/assignments |
| FR-APT-012 | Add, change or remove items during a visit | MUST | R1 | `booking` | POST, PATCH /service-orders/{id}/items · /service-order-items/{id} · /service-order-items/{id}/remove |
| FR-APT-013 | Track item progress | MUST | R1 | `booking` | POST /service-order-items/{id}/start · pause · resume · complete · abort |
| FR-APT-014 | Mark no-show | MUST | R1 | `booking` | POST /appointments/{id}/no-show |
| FR-APT-015 | Handle overrun and delay | SHOULD | R1 | `booking` | GET /branches/{id}/overruns |
| FR-APT-016 | Complete and close service order | MUST | R1 | `booking` | POST /service-orders/{id}/complete |
| FR-APT-017 | Group booking for several pets | COULD | R2 | `booking` | POST /appointment-groups · /me/appointment-groups |
| FR-APT-018 | Staff day schedule | MUST | R1 | `booking` | GET /staff-schedule?date= · /branches/{id}/schedule?date= |
| FR-VAC-001 | Manage vaccine products | MUST | R1 | `vaccination` | GET, POST, PATCH /vaccine-products · /vaccine-products/{id} |
| FR-VAC-002 | Manage vaccination protocol templates | MUST | R1 | `vaccination` | GET, POST /vaccination-protocols · /vaccination-protocols/{id}/approve · /retire |
| FR-VAC-003 | Create personal vaccination plan | MUST | R1 | `vaccination` | POST /pets/{id}/vaccination-plans · /vaccination-plans/{id}/approve |
| FR-VAC-004 | Screen and decide eligibility | MUST | R1 | `vaccination` | POST /service-order-items/{id}/screening-decision |
| FR-VAC-005 | Record vaccine administration | MUST | R1 | `vaccination` | POST /service-order-items/{id}/vaccinations |
| FR-VAC-006 | Record external or historical vaccination | MUST | R1 | `vaccination` | POST /pets/{id}/vaccination-records · /me/pets/{id}/vaccination-records · /vaccination-records/{id}/verify |
| FR-VAC-007 | Calculate due/overdue status and schedule reminders | MUST | R1 | `vaccination` | GET, POST /pets/{id}/planned-doses · /planned-doses/{id}/postpone · /skip |
| FR-VAC-008 | Record post-vaccination observation and adverse reactions | MUST | R1 | `vaccination` | POST /vaccination-records/{id}/observations · /adverse-reactions |
| FR-VAC-009 | Trace and act on a recalled vaccine batch | MUST | R1 | `vaccination` | GET, POST /inventory-batches/{id}/vaccination-trace · /batch-recalls/{id}/owner-notifications |
| FR-VAC-010 | Export electronic vaccination booklet | SHOULD | R1 | `vaccination` | GET /me/pets/{id}/vaccination-booklet · /pets/{id}/vaccination-booklet |
| FR-VAC-011 | Record parasite prevention | SHOULD | R1 | `vaccination` | POST /service-order-items/{id}/parasite-preventions |
| FR-VAC-012 | Manage multi-dose vials | SHOULD | R1 | `vaccination` | POST /open-vials · /open-vials/{id}/draws · /open-vials/{id}/close |
| FR-MED-001 | Intake and triage | MUST | R1 | `medical` | POST /service-orders/{id}/triage |
| FR-MED-002 | Open medical encounter | MUST | R1 | `medical` | POST /service-order-items/{id}/encounter |
| FR-MED-003 | Record SOAP clinical notes | MUST | R1 | `medical` | GET, PATCH /encounters/{id} · /encounters/{id}/draft |
| FR-MED-004 | Record diagnoses | MUST | R1 | `medical` | POST, PATCH /encounters/{id}/diagnoses · /diagnoses/{id} |
| FR-MED-005 | Record procedures and outpatient treatments | MUST | R1 | `medical` | POST /encounters/{id}/procedures |
| FR-MED-006 | Manage treatment episodes | SHOULD | R1 | `medical` | GET, POST, PATCH /treatment-episodes · /treatment-episodes/{id} |
| FR-MED-007 | Schedule follow-up | MUST | R1 | `medical` | POST /encounters/{id}/follow-ups |
| FR-MED-008 | Refer or transfer the patient | SHOULD | R1 | `medical` | POST /encounters/{id}/referrals |
| FR-MED-009 | Manage medical documents and images | MUST | R1 | `medical` | POST, GET /encounters/{id}/documents · /files/{id}/download-url |
| FR-MED-010 | Finalize encounter | MUST | R1 | `medical` | POST /encounters/{id}/finalize |
| FR-MED-011 | Amend a finalized record (addendum) | MUST | R1 | `medical` | POST, GET /encounters/{id}/addenda · /encounters/{id}/versions |
| FR-MED-012 | View clinical history | MUST | R1 | `records` | GET /pets/{id}/clinical-history |
| FR-MED-013 | Record death or euthanasia clinically | MUST | R1 | `medical` | POST /encounters/{id}/death-record |
| FR-RX-001 | Create prescription | MUST | R1 | `prescription` | POST, PATCH /encounters/{id}/prescriptions · /prescriptions/{id} |
| FR-RX-002 | Warn about recorded allergies | SHOULD | R1 | `prescription` | POST /prescriptions/{id}/allergy-acknowledgements |
| FR-RX-003 | Issue, cancel and replace prescription | MUST | R1 | `prescription` | POST /prescriptions/{id}/issue · cancel · replace |
| FR-RX-004 | Dispense medication (full or partial) | MUST | R1 | `prescription` | POST /prescriptions/{id}/dispenses |
| FR-RX-005 | Record in-clinic administration | SHOULD | R1 | `prescription` | POST /prescriptions/{id}/administrations |
| FR-RX-006 | Print or share prescription and instructions | MUST | R1 | `prescription` | GET /prescriptions/{id}/document · /me/prescriptions/{id}/document |
| FR-RX-007 | Return dispensed medication to stock | COULD | R2 | `prescription` | POST /dispenses/{id}/returns |
| FR-GRM-001 | Pre-grooming assessment | MUST | R2 | `grooming` | POST /service-order-items/{id}/grooming-record |
| FR-GRM-002 | Confirm final price after assessment | MUST | R2 | `grooming` | POST /grooming-records/{id}/price-confirmation |
| FR-GRM-003 | Grooming checklist | SHOULD | R2 | `grooming` | PATCH /grooming-records/{id}/checklist |
| FR-GRM-004 | Propose add-on or surcharge | MUST | R2 | `grooming` | POST /grooming-records/{id}/add-on-requests · /me/add-on-approvals/{id}/decision |
| FR-GRM-005 | Record completion with photos | MUST | R2 | `grooming` | POST /grooming-records/{id}/complete |
| FR-GRM-006 | Record incident and escalate to a vet | MUST | R2 | `grooming` | POST /incidents |
| FR-GRM-007 | Stop service for non-cooperation | MUST | R2 | `grooming` | POST /grooming-records/{id}/stop |
| FR-GRM-008 | Hand over the pet to the owner | MUST | R2 | `grooming` | POST /service-orders/{id}/handover |
| FR-GRM-009 | Grooming history and preferences | SHOULD | R2 | `grooming` | GET, PUT /pets/{id}/grooming-history · /pets/{id}/grooming-preferences |
| FR-HTL-001 | Manage kennel types and kennels | MUST | R2 | `boarding` | GET, POST, PATCH /kennel-types · /kennels |
| FR-HTL-002 | Check availability over a date range | MUST | R2 | `boarding` | POST /boarding-availability-queries · /me/boarding-availability-queries |
| FR-HTL-003 | Create boarding reservation | MUST | R2 | `boarding` | POST /boarding-reservations · /me/boarding-reservations |
| FR-HTL-004 | Check pre-stay eligibility | MUST | R2 | `boarding` | GET /boarding-reservations/{id}/eligibility |
| FR-HTL-005 | Check in for boarding | MUST | R2 | `boarding` | POST /boarding-reservations/{id}/check-in |
| FR-HTL-006 | Care plan and daily care log | MUST | R2 | `boarding` | GET, POST /boarding-stays/{id}/care-tasks · /boarding-stays/{id}/care-logs |
| FR-HTL-007 | Send owner updates | SHOULD | R2 | `boarding` | POST /boarding-stays/{id}/owner-updates |
| FR-HTL-008 | Escalate a health concern during a stay | MUST | R2 | `boarding` | POST /boarding-stays/{id}/escalations |
| FR-HTL-009 | Change kennel during a stay | MUST | R2 | `boarding` | POST /boarding-stays/{id}/kennel-moves |
| FR-HTL-010 | Extend a stay | MUST | R2 | `boarding` | POST /boarding-stays/{id}/extensions |
| FR-HTL-011 | Handle early or late check-in and check-out | SHOULD | R2 | `boarding` | POST /boarding-stays/{id}/departure-changes |
| FR-HTL-012 | Check out from boarding | MUST | R2 | `boarding` | POST /boarding-stays/{id}/check-out |
| FR-HTL-013 | Handle overdue pick-up (unclaimed pet) | MUST | R2 | `boarding` | GET, POST /boarding-stays?overdue=true · /boarding-stays/{id}/overdue-actions |
| FR-HTL-014 | Manage kennel housekeeping status | MUST | R2 | `boarding` | POST /kennels/{id}/housekeeping-status |
| FR-LAB-001 | Manage test catalogue, parameters and reference ranges | MUST | R2 | `laboratory` | GET, POST /lab-tests · /lab-tests/{id}/parameters · /parameters/{id}/reference-ranges |
| FR-LAB-002 | Create laboratory order | MUST | R2 | `laboratory` | POST /lab-orders |
| FR-LAB-003 | Collect and label samples | MUST | R2 | `laboratory` | POST /lab-orders/{id}/samples |
| FR-LAB-004 | Receive, accept or reject a sample | MUST | R2 | `laboratory` | POST /samples/{id}/receive · /samples/{id}/reject |
| FR-LAB-005 | Enter results | MUST | R2 | `laboratory` | POST /lab-order-items/{id}/results |
| FR-LAB-006 | Repeat a test | SHOULD | R2 | `laboratory` | POST /lab-order-items/{id}/repeats |
| FR-LAB-007 | Verify and release results | MUST | R2 | `laboratory` | POST /lab-results/{id}/release |
| FR-LAB-008 | Correct a released result | MUST | R2 | `laboratory` | POST /lab-results/{id}/corrections |
| FR-LAB-009 | Record external laboratory results | MUST | R2 | `laboratory` | POST /lab-orders/external-results |
| FR-LAB-010 | Compare results over time | COULD | R4 | `laboratory` | GET /pets/{id}/lab-trends |
| FR-LAB-011 | Produce lab report | SHOULD | R2 | `laboratory` | GET /lab-orders/{id}/report |
| FR-LAB-012 | Cancel lab order or items | MUST | R2 | `laboratory` | POST /lab-orders/{id}/cancel · /lab-order-items/{id}/cancel |
| FR-SUR-001 | Create surgery request | MUST | R3 | `surgery` | POST /surgery-cases |
| FR-SUR-002 | Pre-operative assessment | MUST | R3 | `surgery` | POST /surgery-cases/{id}/assessments |
| FR-SUR-003 | Create surgical and anaesthesia plan | MUST | R3 | `surgery` | POST /surgery-cases/{id}/plans |
| FR-SUR-004 | Approve surgery | MUST | R3 | `surgery` | POST /surgery-cases/{id}/approve |
| FR-SUR-005 | Record owner consent | MUST | R3 | `surgery` | POST /surgery-cases/{id}/consents · /me/surgery-consents/{id}/sign |
| FR-SUR-006 | Withdraw or amend consent | MUST | R3 | `surgery` | POST /consents/{id}/withdraw · /consents/{id}/amend |
| FR-SUR-007 | Schedule surgery | MUST | R3 | `surgery` | POST /surgery-cases/{id}/schedule |
| FR-SUR-008 | Readiness (pre-surgery safety) checklist | MUST | R3 | `surgery` | PUT, POST /surgery-cases/{id}/readiness-checklist · /surgery-cases/{id}/start |
| FR-SUR-009 | Anaesthesia record | MUST | R3 | `surgery` | POST /surgery-cases/{id}/anesthesia-entries |
| FR-SUR-010 | Operation record | MUST | R3 | `surgery` | PUT /surgery-cases/{id}/operation-record |
| FR-SUR-011 | Record consumables and drugs actually used | MUST | R3 | `surgery` | POST /surgery-cases/{id}/consumptions |
| FR-SUR-012 | Handle intra-operative plan changes | MUST | R3 | `surgery` | POST /surgery-cases/{id}/intraop-changes |
| FR-SUR-013 | Postpone or cancel surgery | MUST | R3 | `surgery` | POST /surgery-cases/{id}/postpone · /surgery-cases/{id}/cancel |
| FR-SUR-014 | Monitor recovery | MUST | R3 | `surgery` | POST /surgery-cases/{id}/recovery-entries |
| FR-SUR-015 | Approve discharge and hand over | MUST | R3 | `surgery` | POST /surgery-cases/{id}/discharge |
| FR-SUR-016 | Transition to continued care | MUST | R3 | `surgery` | POST /surgery-cases/{id}/transfer |
| FR-SUR-017 | Record serious adverse event or death | MUST | R3 | `surgery` | POST /surgery-cases/{id}/adverse-events |
| FR-SUR-018 | Surgery report and owner summary | SHOULD | R3 | `surgery` | GET /surgery-cases/{id}/report · /me/surgery-cases/{id}/summary |
| FR-INV-001 | Manage item catalogue | MUST | R1 | `inventory` | GET, POST, PATCH /inventory-items · /inventory-items/{id} · /inventory-items/{id}/unit-conversions |
| FR-INV-002 | Manage warehouses | MUST | R1 | `inventory` | GET, POST, PATCH /warehouses · /warehouses/{id} |
| FR-INV-003 | Manage suppliers | SHOULD | R1 | `inventory` | GET, POST, PATCH /suppliers · /suppliers/{id} |
| FR-INV-004 | Receive goods | MUST | R1 | `inventory` | POST /goods-receipts |
| FR-INV-005 | Consume stock from a source document | MUST | R1 | `inventory` | POST /stock-consumptions |
| FR-INV-006 | Reserve stock for planned services | SHOULD | R1 | `inventory` | POST /stock-reservations · /stock-reservations/{id}/release |
| FR-INV-007 | Transfer stock between warehouses | SHOULD | R1 | `inventory` | POST /stock-transfers · /stock-transfers/{id}/receive |
| FR-INV-008 | Stock count and adjustment | MUST | R1 | `inventory` | POST /stock-counts · /stock-counts/{id}/submit · /approve |
| FR-INV-009 | Record wastage and write-off | MUST | R1 | `inventory` | POST /stock-write-offs |
| FR-INV-010 | Suggest batch by FEFO | MUST | R1 | `inventory` | GET /inventory-items/{id}/batch-suggestions?warehouseId=&quantity= |
| FR-INV-011 | Low-stock and expiry alerts | MUST | R1 | `inventory` | GET /inventory-alerts · /stock-balances |
| FR-INV-012 | Quarantine or recall a batch | MUST | R1 | `inventory` | POST /inventory-batches/{id}/quarantine · recall · release |
| FR-INV-013 | Trace batch usage | MUST | R1 | `inventory` | GET /inventory-batches/{id}/usage-trace |
| FR-INV-014 | Return to supplier | COULD | R2 | `inventory` | POST /supplier-returns |
| FR-INV-015 | Return unused items to stock (reversal) | MUST | R1 | `inventory` | POST /stock-returns |
| FR-PAY-001 | Create quotation | MUST | R1 | `billing` | POST /quotations · /quotations/{id}/versions · /quotations/{id}/send |
| FR-PAY-002 | Accept or decline quotation | MUST | R1 | `billing` | POST /me/quotations/{id}/accept · /me/quotations/{id}/decline · /quotations/{id}/record-acceptance |
| FR-PAY-003 | Generate invoice | MUST | R1 | `billing` | POST /service-orders/{id}/invoice · /invoices/{id}/issue |
| FR-PAY-004 | Apply discounts and entitlements | SHOULD | R1 | `billing` | POST /invoices/{id}/discounts · /invoices/{id}/entitlement-redemptions |
| FR-PAY-005 | Record offline payment | MUST | R1 | `billing` | POST /payments |
| FR-PAY-006 | Pay online through a gateway | SHOULD | R1 | `billing` | POST, GET /payment-intents · /me/payment-intents · /payment-intents/{id} |
| FR-PAY-007 | Process gateway callbacks idempotently | MUST | R1 | `billing` | POST /webhooks/payments/{provider}/{webhookKey} |
| FR-PAY-008 | Record and apply deposit | MUST | R1 | `billing` | GET, POST /deposit-requirements/{id} · /deposit-requirements/{id}/waive |
| FR-PAY-009 | Accept multiple payments and methods per invoice | MUST | R1 | `billing` | POST /payments/{id}/allocations |
| FR-PAY-010 | Process refund | MUST | R1 | `billing` | POST /refunds · /refunds/{id}/approve · reject · execute |
| FR-PAY-011 | Adjust or void an invoice | MUST | R1 | `billing` | POST /invoices/{id}/adjustments · /invoices/{id}/void |
| FR-PAY-012 | Close cash shift | SHOULD | R1 | `billing` | POST /cash-shifts · /cash-shifts/{id}/close |
| FR-PAY-013 | Reconcile gateway transactions | SHOULD | R2 | `billing` | POST, GET /settlement-imports · /reconciliation-items |
| FR-PAY-014 | Issue payment receipt | MUST | R1 | `billing` | GET /payments/{id}/receipt · /me/payments/{id}/receipt |
| FR-PAY-015 | Integrate with an e-invoice provider | SHOULD | R2 | `billing` | POST /invoices/{id}/e-invoices |
| FR-PAY-016 | Track customer balances | SHOULD | R1 | `billing` | GET /customers/{id}/balance |
| FR-NOT-001 | Send event notifications | MUST | R1 | `notification` | (outbox consumers, [08](08-notifications-jobs.md)) |
| FR-NOT-002 | Schedule reminders | MUST | R1 | `notification` | (reminder_schedule + job J04) |
| FR-NOT-003 | Manage templates | SHOULD | R1 | `notification` | GET, POST /notification-templates · /notification-templates/{id}/versions |
| FR-NOT-004 | Manage notification preferences and consent | MUST | R1 | `notification` | GET, PUT /me/notification-preferences · /me/consents |
| FR-NOT-005 | Track delivery and retry | SHOULD | R1 | `notification` | GET, POST /notifications?status=FAILED · /notifications/{id}/retry · /webhooks/messaging/{provider} |
| FR-NOT-006 | In-app notification centre | MUST | R1 | `notification` | GET, POST /me/notifications · /me/notifications/{id}/read |
| FR-NOT-007 | Staff operational alerts | MUST | R1 | `notification` | GET, POST /alerts · /alerts/{id}/acknowledge · /alerts/{id}/resolve |
| FR-CX-001 | Rate and review a completed visit | SHOULD | R2 | `experience` | POST /me/reviews |
| FR-CX-002 | Respond to and moderate reviews | SHOULD | R2 | `experience` | POST /reviews/{id}/responses · /reviews/{id}/moderation |
| FR-CX-003 | Handle complaints | SHOULD | R2 | `experience` | GET, POST, PATCH /complaints · /me/complaints |
| FR-CX-004 | Favourite branches | COULD | R2 | `experience` | GET, PUT /me/favourite-branches |
| FR-CX-005 | Loyalty points | COULD | R4 | `experience` | GET /me/loyalty |
| FR-CX-006 | Membership tiers | WONT | R4 | `experience` | not designed (WONT) |
| FR-RPT-001 | Revenue and collections report | MUST | R1 | `reporting` | GET /reports/revenue |
| FR-RPT-002 | Appointment statistics | MUST | R1 | `reporting` | GET /reports/appointments |
| FR-RPT-003 | Clinical and service activity statistics | SHOULD | R1 | `reporting` | GET /reports/clinical-activity |
| FR-RPT-004 | Boarding occupancy report | SHOULD | R2 | `reporting` | GET /reports/boarding-occupancy |
| FR-RPT-005 | Inventory movement, valuation and wastage report | MUST | R1 | `reporting` | GET /reports/inventory-movements |
| FR-RPT-006 | Staff workload report | SHOULD | R1 | `reporting` | GET /reports/staff-workload |
| FR-RPT-007 | Export reports | SHOULD | R1 | `reporting` | POST, GET /report-exports · /report-exports/{id} |
| FR-RPT-008 | Organization-level dashboard | SHOULD | R1 | `reporting` | GET /dashboards/organization |
| FR-ADM-001 | Manage tenant lifecycle | MUST | R1 | `platform` | POST /platform/organizations/{id}/lifecycle-actions |
| FR-ADM-002 | Manage platform reference data | MUST | R1 | `platform` | GET, POST, PATCH /platform/reference-data/{type} |
| FR-ADM-003 | Record and query the audit log | MUST | R1 | `audit` | GET /audit-events · /platform/audit-events · /me/pets/{id}/access-trail |
| FR-ADM-004 | Break-glass support access | MUST | R1 | `platform` | POST /platform/break-glass-requests · /break-glass-requests/{id}/approve · /platform/break-glass-grants/{id}/revoke |
| FR-ADM-005 | Platform and tenant configuration | SHOULD | R1 | `platform` | GET, PATCH /platform/settings · /organization/settings |
| FR-ADM-006 | Detect anomalous activity | SHOULD | R2 | `platform` | GET /platform/security-events |
| FR-ADM-007 | Tenant data export and offboarding | SHOULD | R2 | `platform` | POST, GET /organization/data-exports · /organization/data-exports/{id} |
| FR-ADM-008 | Handle data subject requests | MUST | R1 | `platform` | POST, GET /me/data-subject-requests · /platform/data-subject-requests/{id}/complete |

## 3. Business rules → enforcement

Individual DB-enforced rules are listed in [03 §6](03-data-model.md#6-key-constraints-mapped-to-business-rules). By category:

| Category | Enforced in | Mechanism |
|---|---|---|
| BR-SEC-* | `identity` AuthorizationService, filters, RLS | [06 §4–5](06-security.md#4-tenant-isolation) |
| BR-DAT-* | Shared kernel, DB triggers, idempotency store, audit writer | [03 §1](03-data-model.md#1-physical-conventions), [07 §4](07-transactions-concurrency.md#4-idempotency) |
| BR-ORG-* | `organization` policies (versioned + snapshot), `catalog` offering guard | [05 §2](05-business-logic.md#2-application-service-conventions) |
| BR-SCH-* | `resource` CapacityService, `booking` guards, jobs J01/J06/J18/J19 | [07 §3](07-transactions-concurrency.md#3-concurrency-control) |
| BR-MED-*, BR-VAC-*, BR-RX-*, BR-LAB-*, BR-SUR-* | Clinical module aggregates and state machines; `QualifiedStaffQuery` | [05 §4–5](05-business-logic.md#4-state-machine-implementation) |
| BR-PET-*, BR-GRM-*, BR-HTL-* | `pet`, `grooming`, `boarding` aggregates; DB uniques | [03 §5](03-data-model.md#5-table-specifications-data-dictionary) |
| BR-INV-* | `inventory` StockIssuer, ledger constraints | [05 §5.5](05-business-logic.md#55-stock-issue-br-inv-001006-nfr-di-01) |
| BR-FIN-* | `billing` aggregates, locks, gateway callback handler | [07 §2–3](07-transactions-concurrency.md#2-transaction-boundaries) |

Each MUST rule gets ≥ 1 test tagged with its ID (NFR-MNT-03).

## 4. Other SRS artefacts

| Artefact | Traced in |
|---|---|
| NFR-* (64) | [09 §1](09-nfr-deployment-ops.md#1-nfr-realisation) |
| SM-01..SM-21 | [05 §4](05-business-logic.md#4-state-machine-implementation) |
| DEC-01..DEC-19 | [11 §5](11-risks-decisions.md#5-compliance-with-srs-decisions) |
| THR-01..THR-15 | [06 §10](06-security.md#10-threat--control-mapping) |
| EXT-01..EXT-10 | [01 §1](01-architecture.md#1-system-context), [04 §9](04-api-design.md#9-webhooks) |
| RSK-* | [11 §1](11-risks-decisions.md#1-technical-risks) |
| OQ-* | [11 §4](11-risks-decisions.md#4-open-design-decisions) |
