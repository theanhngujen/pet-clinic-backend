# 17 – Security and Privacy

| Field | Value |
|---|---|
| Document ID | PHSMS-17 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [03 Actors §6](03-stakeholders-and-actors.md#6-rolepermission-matrix-role-templates), [Global Rules](06-business-rules/global-business-rules.md), [07 NFR](07-non-functional-requirements.md), [18 Risks](18-risk-register.md) |

## 1. Data classification

| Class | Examples | Owner (controller) | Protection |
|---|---|---|---|
| C1 – Credentials and secrets | Password hashes, OTP seeds, gateway keys | Platform / Organization | NFR-SEC-01, NFR-SEC-10; never displayed or logged |
| C2 – Clinical | Encounters, diagnoses, prescriptions, lab results, surgery, anaesthesia | Organization that created it | BR-SEC-004, BR-DAT-001, audited reads outside the organization |
| C3 – Personal data | Owner and staff names, phones, addresses, identity documents | Platform (account), Organization (customer file) | BR-DAT-010, NFR-PRV-* |
| C4 – Financial | Invoices, payments, refunds | Organization | BR-DAT-011 |
| C5 – Operational | Appointments, stays, grooming records, photos | Organization | BR-SEC-001, BR-GRM-005 |
| C6 – Public | Branch profiles, published reviews | Organization / Platform | Moderation |

## 2. Multi-tenancy model (DEC-01)

- **Tenant = Organization.** Branches are sub-scopes inside a tenant.
- **Shared platform data:** User identities, Pet identity (the platform-level Pet with its primary owner), reference data and the permission catalogue.
- **Tenant data:** customer files, all clinical, operational, financial and inventory records, policies, price lists, templates and tenant-specific provider credentials.
- **Cross-tenant flows** are limited to three paths:
  - owner-consented sharing (BR-PET-005);
  - the owner portal's aggregated view of owner-visible items;
  - break-glass support (BR-SEC-005).
- *(Technical design suggestion)* Shared database with a mandatory tenant key on every tenant-owned record, enforced by a central data-access layer and, where the chosen database supports it, row-level security as defence in depth. A database per tenant is not required for the planned scale (NFR-SCAL-02).

## 3. Threats and required controls

| ID | Threat | Example in PHSMS | Controls (requirements) | Test |
|---|---|---|---|---|
| THR-01 | Broken access control | A receptionist opens SOAP notes; a groomer edits a prescription | FR-AUTH-010, BR-SEC-002, BR-SEC-004, deny by default | Role × endpoint negative test matrix (NFR-SEC-03) |
| THR-02 | IDOR | Changing an invoice ID in a URL shows another clinic's invoice | BR-SEC-012 (opaque IDs) + BR-SEC-001 object check | Automated ID-swap tests on every endpoint |
| THR-03 | Cross-tenant data leakage | Search by phone returns a customer of another clinic; report aggregates across tenants; cache keys without the tenant | BR-SEC-001, BR-PET-006, FR-AUTH-012; tenant in cache keys; per-tenant export scoping | Multi-tenant fixture tests; review of caches, search indexes and background jobs |
| THR-04 | Unauthorized medical record access or modification | A manager reads full notes; an admin edits a diagnosis; edits after finalization | BR-SEC-004, BR-MED-002, BR-DAT-001, BR-DAT-002 (read audit), FR-ADM-003 owner access trail | Tests; audit review |
| THR-05 | Privilege escalation | A Branch Manager grants themselves ORG_OWNER; a user adds a role through mass assignment | FR-AUTH-009 constraints, server-side allow-lists of updatable fields, BR-SEC-010 step-up for role grants | Escalation test cases |
| THR-06 | Payment manipulation | A client changes the amount; a forged callback; callback replay; a race on concurrent payments | NFR-SEC-08, BR-FIN-003, BR-FIN-004, NFR-CON-03, [08 §5](08-external-interface-requirements.md#5-payment-integration--detailed-requirements) | Tampered and replayed callback tests; concurrency tests |
| THR-07 | File upload vulnerabilities | Malware PDF; SVG with script; huge file; path traversal | NFR-SEC-07 | Malicious sample suite |
| THR-08 | QR code data exposure | A QR code contains a pet ID or owner phone; a lost passport is scanned | FR-PET-014, NFR-SEC-09, BR-SEC-012 | Decode test; revocation test |
| THR-09 | Race conditions and double booking | Two owners take the last slot; double extension | BR-SCH-001, NFR-CON-01 | Parallel request tests |
| THR-10 | Lost updates | Two vets edit the same draft | BR-DAT-006, NFR-CON-02 | Concurrent edit test |
| THR-11 | Double payment or double deduction | A retry after a timeout | BR-DAT-007, BR-INV-002, NFR-REL-01 | Fault injection |
| THR-12 | Account takeover and SMS pumping | Brute force; OTP abuse | NFR-SEC-02, NFR-SEC-06, FR-AUTH-003 lockout | Abuse tests |
| THR-13 | Insider misuse by platform staff | A support agent browses clinic data | BR-SEC-005, FR-ADM-004, FR-ADM-006 | Audit review |
| THR-14 | Data leakage through notifications | Diagnosis in an SMS | NFR-PRV-06 | Template review |
| THR-15 | Exposure through exports | Mass export of customer phone numbers | FR-RPT-007 audit, FR-ADM-006 mass-export detection, BR-SEC-010 step-up | Test |

## 4. Medical record access policy (summary)

| Actor | Own organization's records | Other organizations' records | Write |
|---|---|---|---|
| Veterinarian | Full read (branch scope; organization-wide by default, narrowing by organization policy approved in Q47) | Owner-visible categories under consent | Own encounters; addenda |
| Veterinary Technician | Read; write vitals, observations, administrations | Under consent, read | Limited |
| Lab Technician | Lab orders and results; minimal patient context | – | Lab results |
| Groomer, Boarding Staff, Receptionist, Cashier | Alerts, allergies, care instructions, identifiers | – | – |
| Branch Manager, Organization Owner | Administrative summaries; full read only if enabled (audited) | – | – |
| Pet Owner, Caregiver (view scope) | Owner-visible items for their pets from all organizations | – | Owner-provided entries only |
| Platform Administrator | None | None | None |
| Platform Support | Break-glass read only | Break-glass read only | None |

## 5. Consent management

| Consent type | Given by | Bound to | Withdrawal effect | Requirement |
|---|---|---|---|---|
| Privacy notice / terms | User | Notice version | Account closure path | FR-AUTH-001, BR-DAT-010 |
| Marketing communications | User | Channel, organization | Immediate stop | FR-NOT-004 |
| Cross-organization record sharing | Pet owner | Recipient, categories, period | Future access stops | FR-PET-011, BR-PET-005 |
| Photo publication | Pet owner | Photo or blanket | Unpublish | BR-GRM-005 |
| Surgical consent | Owner or caregiver with scope | Plan version, quotation version, template version | Case on hold (before start) | FR-SUR-005, FR-SUR-006 |
| Emergency-care consent (boarding) | Owner | Stay, limit | Contact the owner first | FR-HTL-005, BR-HTL-006 |
| Euthanasia consent | Owner | Encounter | – | FR-MED-013 |

All consents are versioned, time-stamped and kept as evidence (NFR-PRV-02).

## 6. Audit trail scope

See BR-DAT-002. Additional rules:
- Owners can view the access trail for their pets' records involving sharing and break-glass (FR-ADM-003).
- Audit queries are themselves audited.

## Approved backend decisions

### Q04

**Clinical scope.** The organization configures cross-branch clinical reading. Q47 defines the initial policy and the separate manager and practitioner privileges.

### Q47

**Clinical access defaults.** Veterinarians read organization-wide by default. Organizations can narrow reading to assigned branches. Technicians read within branch and assignment. Administrative owners/managers see summaries unless audited full reading is enabled. Reception, cashiers and groomers receive task-specific fields. Owners see released content and their own entries. Platform Admin has no clinical rights. Clinical writing requires the appropriate clinical role, assignment and qualification.
