# 04 – REST API Design and Contracts

| Field | Value |
|---|---|
| Document ID | PHSMS-SDS-04 |
| Version | 0.1.0 |
| Status | Draft |
| Related | [openapi.yaml](../../src/main/resources/openapi/openapi.yaml), [06 Security](06-security.md), [05 Error catalogue](05-business-logic.md#7-error-handling), [SRS 08](../requirements/08-external-interface-requirements.md) |

## 1. Contract governance (ADR-004)

| Item | Rule |
|---|---|
| Source of truth | `src/main/resources/openapi/openapi.yaml` (OpenAPI 3.1), moved from `docs/design/api/` when code started (PHS-02). |
| Direction | Contract-first. Server interfaces and DTOs are generated (`openapi-generator`, `interfaceOnly=true`). Controllers implement them. |
| Frontend use | The frontend repository pins a released contract version (`api-vX.Y.Z` Git tag + CI artifact) and generates its typed client from it. It never reads unreleased `main`. |
| Change process | A contract PR is reviewed by both repositories' owners. CI runs Spectral lint and `oasdiff breaking` against the latest api-v* release, or the PR target before the first release; a breaking change fails unless the major version changes (NFR-MNT-04). |
| Versioning | URL major version `/api/v1`. Additive changes only within v1. Deprecation via `Deprecation` and `Sunset` headers, ≥ 1 release before removal. |
| Conformance | Integration tests validate every request and response against the contract (swagger-request-validator). |

## 2. URL structure and audiences

| Prefix | Audience | Auth | Tenant context |
|---|---|---|---|
| `/api/v1/public/**` | Guests | None (rate-limited) | None; only ACTIVE organizations (BR-ORG-001) |
| `/api/v1/auth/**` | Anyone signing in | Credentials / refresh cookie | – |
| `/api/v1/me/**` | Account endpoints: any context. Owner endpoints (pets, bookings, payments, approvals, timeline): OWNER context only ([06 §2.4](06-security.md#24-context-switching-fr-auth-012-br-sec-003)) | Bearer | Platform-level; caregiver scopes (BR-SEC-008) |
| `/api/v1/**` (other) | Staff in STAFF context | Bearer | Active organization from the token; branch scope checked per record |
| `/api/v1/platform/**` | Platform admin/support | Bearer, PLATFORM context, 2FA | Platform; tenant data only via break-glass |
| `/api/v1/webhooks/**` | Providers | Signature / secret | Resolved from `merchant_account.webhook_key` |

The organization is never taken from the URL or body (BR-SEC-001). A branch is given as `branchId` where the operation is branch-specific and is checked against the caller's scope.

## 3. Representation conventions

| Topic | Convention |
|---|---|
| Format | `application/json; charset=utf-8`, camelCase properties, `null` omitted |
| IDs | UUID strings (UUIDv7). Document numbers (`invoiceNumber`) are separate display fields. |
| Money | Integer VND, property suffix `Vnd` (`totalVnd: 350000`). No decimals (NFR-DI-02). |
| Instants | RFC 3339 UTC (`2026-12-10T02:30:00Z`). Business dates `YYYY-MM-DD`. Each branch exposes `timeZone`. Formatting for display is the frontend's job (NFR-LOC-02). |
| Enums | UPPER_SNAKE strings, equal to SRS state names. Clients must tolerate unknown values (additive evolution). |
| Commands | State transitions are `POST /{resource}/{id}/{action}` (e.g. `/appointments/{id}/cancel`). Plain CRUD uses `POST`, `GET`, `PATCH` (JSON Merge Patch). No `DELETE` on business records; deactivation is an action. |
| Collections | Cursor pagination: `?limit=` (default 20, max 100) `&cursor=`; response `{ "items": [...], "nextCursor": "..." }`. Filters as query parameters; `sort=field,-field2` from an allow-list. |
| Language | `Accept-Language: vi-VN` (default) or `en-US` selects the language of `title`/`detail` in errors and of generated documents. |
| Warnings | Non-blocking issues (allergy match, price variance) are returned as `warnings: [{code, message, ruleId}]` and may need an explicit acknowledgement on the next call (BR-MED-006). |
| Field visibility | Responses omit fields the caller may not see (BR-SEC-004 field classes). A missing field never implies absence of data. |

## 4. Standard headers

| Header | Direction | Use |
|---|---|---|
| `Authorization: Bearer <jwt>` | Request | All non-public endpoints |
| `Idempotency-Key` | Request | **Required** on the commands listed in [07 §4](07-transactions-concurrency.md#4-idempotency) (BR-DAT-007); optional on other POSTs. UUID or 16–64 chars. |
| `If-Match: "<version>"` | Request | **Required** on `PATCH` and on commands that modify editable records (BR-DAT-006). Missing → `428`; stale → `412`. |
| `ETag: "<version>"` | Response | On single-resource `GET` and on modification responses |
| `X-Request-Id` | Both | Correlation ID; generated if absent (NFR-OBS-01) |
| `Location` | Response | On `201 Created` |
| `Retry-After`, `RateLimit-Limit/Remaining/Reset` | Response | On `429` and rate-limited endpoints (NFR-SEC-06) |
| `Cache-Control: no-store` | Response | All authenticated responses |
| `Deprecation`, `Sunset` | Response | Deprecated operations |

## 5. Status codes

| Code | Use |
|---|---|
| 200 / 201 / 202 / 204 | OK / created (with `Location`) / accepted async job (with job resource) / no content |
| 400 | Malformed request, bean-validation failure (`errors[]` with field paths) |
| 401 | Missing, invalid or expired access token |
| 403 | Authenticated but not permitted, step-up required, or 2FA enrolment required |
| 404 | Not found **or not visible to the caller** (cross-tenant and IDOR attempts look the same, BR-SEC-001) |
| 409 | Business conflict: invalid state transition, capacity taken, duplicate, idempotency key in progress |
| 412 / 428 | Stale `If-Match` / `If-Match` required |
| 422 | Semantically invalid: business rule violation (`ruleId` set), idempotency key reused with a different body |
| 429 | Rate limit |
| 503 | Dependency unavailable for an operation that cannot degrade (e.g. online payment intent while the gateway is down, NFR-AVL-03) |

## 6. Error model

RFC 9457 `application/problem+json`, with stable machine codes. The catalogue is in [05 §7](05-business-logic.md#7-error-handling).

```json
{
  "type": "https://errors.phsms.vn/capacity-unavailable",
  "title": "Khung giờ không còn trống",
  "status": 409,
  "code": "CAPACITY_UNAVAILABLE",
  "detail": "Phòng khám 2 đã được đặt trong khung giờ này.",
  "ruleId": "BR-SCH-001",
  "requestId": "01JF6Y…",
  "errors": [ { "field": "items[0].start", "code": "SLOT_TAKEN", "message": "…" } ]
}
```

`detail` never contains personal or clinical data of other subjects, stack traces or SQL (NFR-USA-04).

## 7. Frontend authentication integration

Full design: [06 §2](06-security.md#2-authentication). What the frontend must do:

| # | Requirement |
|---|---|
| FI-01 | Call `POST /auth/login` (or `/auth/oauth/google`). On `200`, keep `accessToken` **in memory only** (no localStorage/sessionStorage). The refresh token arrives as an HttpOnly cookie and is never visible to JavaScript. |
| FI-02 | If login returns `202` with `challengeId`, show the 2FA step and call `POST /auth/login/2fa`. |
| FI-03 | Send `Authorization: Bearer` on every API call. On `401` with code `TOKEN_EXPIRED`, call `POST /auth/refresh` once (with `credentials: 'include'` and header `X-PHSMS-CSRF: 1`), then retry. Serialize concurrent refreshes (single in-flight promise). |
| FI-04 | On page load, call `POST /auth/refresh` to restore the session. `401` means signed out. |
| FI-05 | For users with several contexts, call `GET /me/contexts`, then `POST /auth/context` to switch; replace the access token with the returned one and reload context-dependent data (FR-AUTH-012). |
| FI-06 | On `403` with code `STEP_UP_REQUIRED`, run `POST /auth/step-up`, then retry the original request (BR-SEC-010). |
| FI-07 | Google sign-in: the frontend runs the authorization-code flow with PKCE against Google and posts `{code, codeVerifier, redirectUri}` to `POST /auth/oauth/google`. The backend exchanges the code; no automatic account linking (FR-AUTH-004). |
| FI-08 | Logout: `POST /auth/logout` (credentials included), then drop the in-memory token. |
| FI-09 | Generate an `Idempotency-Key` per user intent (not per retry) for the commands in [07 §4](07-transactions-concurrency.md#4-idempotency), and reuse it on retry after a timeout (ASM-09). |
| FI-10 | Send `If-Match` with the last `ETag` on edits; on `412`, show the merge view (BR-DAT-006). |
| FI-11 | Poll for live status (queue, item progress, payment status, notifications) at ≤ 5 s using `GET` with `If-None-Match` (NFR-PERF-04, ADR-011). |

## 8. CORS

| Setting | Value |
|---|---|
| Allowed origins | Exact list per environment from configuration (`PHSMS_CORS_ORIGINS`), e.g. `https://app.<domain>`, `https://staging-app.<domain>`, `http://localhost:5173` (dev only). No wildcards; no `null` origin. |
| Allowed methods | `GET, POST, PATCH, PUT, OPTIONS` |
| Allowed request headers | `Authorization, Content-Type, Accept-Language, Idempotency-Key, If-Match, If-None-Match, X-Request-Id, X-PHSMS-CSRF` |
| Exposed headers | `ETag, Location, X-Request-Id, Retry-After, RateLimit-Limit, RateLimit-Remaining, RateLimit-Reset, Deprecation, Sunset` |
| Credentials | `Access-Control-Allow-Credentials: true` (needed for the refresh cookie on `/auth/refresh` and `/auth/logout`) |
| Preflight cache | `Access-Control-Max-Age: 600` |
| Webhooks | No CORS (server-to-server); browser origins are rejected on `/webhooks/**`. |

Cookie and site topology is **OD-03** (resolved 2026-12-10: same-site subdomains): the frontend and API share a registrable domain (`app.<domain>`, `api.<domain>`), so the refresh cookie can be `SameSite=Strict`. If the frontend is hosted on a different site (for example `*.vercel.app` vs `*.onrender.com`), browsers that block third-party cookies break refresh; the fallback is a same-origin reverse-proxy rewrite (`/api` on the frontend host) — see [06 §3](06-security.md#3-browser-integration-cors-cookies-csrf).

## 9. Webhooks

| Endpoint | Provider | Processing |
|---|---|---|
| `POST /api/v1/webhooks/payments/{provider}/{webhookKey}` | Payment gateway (EXT-01) | Store raw (redacted) event → verify signature with the organization's credentials → match intent → compare amount and currency → dedupe on `gateway_txn_id` → apply in one transaction → acknowledge in the provider's format ([SRS 08 §5 P3](../requirements/08-external-interface-requirements.md#5-payment-integration--detailed-requirements)). Invalid signature → `401`, security event, alert. |
| `POST /api/v1/webhooks/messaging/{provider}` | Email bounce, SMS/Zalo delivery status (EXT-02..04) | Verify secret; update `delivery_attempt`; idempotent on provider message ID |
| `POST /api/v1/webhooks/e-invoice/{provider}/{webhookKey}` | E-invoice (R2, EXT-09) | As payments |

## 10. Endpoint catalogue

All paths are relative to `/api/v1`. "Idem" marks commands that require `Idempotency-Key`. FR IDs are the SRS IDs; [10 Traceability](10-traceability.md) is generated from this table. Owner-context variants under `/me/...` share the same schemas as their staff counterparts unless stated.

### 10.1 AUTH – Authentication and authorization

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /auth/register | Register a user account (privacy notice version) | FR-AUTH-001 |
| POST | /auth/verifications · /auth/verifications/{id}/confirm | Send and confirm OTP for phone or email | FR-AUTH-002 |
| POST | /auth/login | Password sign-in; returns token or 2FA challenge | FR-AUTH-003 |
| POST | /auth/oauth/google | Google sign-in (PKCE code exchange) | FR-AUTH-004 |
| POST | /auth/password-resets · /auth/password-resets/confirm | Recover password | FR-AUTH-005 |
| POST | /auth/login/2fa · /auth/step-up | Second factor at sign-in; re-authentication for sensitive actions | FR-AUTH-006 |
| POST | /me/2fa/totp · /me/2fa/totp/confirm · /me/2fa/totp/disable | Enrol (password again), confirm, disable TOTP (step-up to disable) | FR-AUTH-006 |
| POST | /auth/refresh · /auth/logout | Rotate refresh token; end session | FR-AUTH-007 |
| GET, POST | /me/sessions · /me/sessions/{id}/revoke | List and revoke own sessions | FR-AUTH-007 |
| GET | /permissions · /role-templates | Permission catalogue and role templates | FR-AUTH-008 |
| GET, POST | /employees/{id}/role-assignments · /role-assignments/{id}/revoke | Assign and revoke scoped roles (step-up) | FR-AUTH-009 |
| – | (all endpoints) | Tenant-, branch-, object-level authorization filter | FR-AUTH-010 |
| POST | /employees/{id}/revoke-access | Immediate revocation of all access in the org | FR-AUTH-011 |
| GET, POST | /me/contexts · /auth/context | List contexts; switch active organization/branch | FR-AUTH-012 |
| GET, POST, PATCH | /roles · /roles/{id} | Custom organization roles (R2) | FR-AUTH-013 |

### 10.2 ORG – Organization and branch

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /organizations | Register an organization (caller becomes ORG_OWNER) | FR-ORG-001 |
| POST | /organization/verification-requests · /platform/organizations/{id}/verify · /platform/organizations/{id}/reject | Submit documents; platform decision | FR-ORG-002 |
| GET, POST, PATCH | /branches · /branches/{id} | Manage branches | FR-ORG-003 |
| PUT, POST | /branches/{id}/opening-hours · /branches/{id}/closures | Hours and closures | FR-ORG-004 |
| GET, POST | /branches/{id}/policies/BOOKING | Booking policy versions | FR-ORG-005 |
| GET, POST | /branches/{id}/policies/CANCELLATION | Cancellation and no-show policy versions | FR-ORG-006 |
| GET, POST | /branches/{id}/policies/DEPOSIT | Deposit policy versions | FR-ORG-007 |
| GET, POST | /branches/{id}/policies/BOARDING | Boarding policy versions (R2) | FR-ORG-008 |
| POST | /branches/{id}/status-changes · /organization/status-changes | Operational status (closure wind-down checks) | FR-ORG-009 |
| PUT, GET | /branches/{id}/public-profile · /public/branches/{id} | Publish and read public profile | FR-ORG-010 |

### 10.3 PET – Customer and pet

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST, PATCH | /me/pets · /me/pets/{id} | Owner pet profiles | FR-PET-001 |
| POST | /walk-in-registrations · /me/pet-claims | Staff registers customer + pet; owner claims an unclaimed pet | FR-PET-002 |
| GET, POST, PATCH | /customers · /customers/{id} · /customers?q= | Organization customer file, accent-insensitive search | FR-PET-003 |
| GET, POST | /pets/{id}/measurements | Weight and body condition | FR-PET-004 |
| GET, POST, PATCH | /pets/{id}/alerts · /pet-alerts/{id} | Allergies and alerts | FR-PET-005 |
| POST | /pets/{id}/identifiers | Microchip and identifiers | FR-PET-006 |
| GET, POST | /me/pets/{id}/caregivers · /me/caregiver-delegations/{id}/revoke | Caregiver delegation | FR-PET-007 |
| POST | /me/pets/{id}/ownership-transfers · /me/ownership-transfers/{id}/accept | Transfer ownership | FR-PET-008 |
| POST | /pets/{id}/death · /me/pets/{id}/death | Record pet death | FR-PET-009 |
| GET, POST | /me/pets/{id}/health-entries | Owner-provided history (UNVERIFIED) | FR-PET-010 |
| GET, POST | /me/pets/{id}/sharing-consents · /me/sharing-consents/{id}/withdraw | Cross-organization sharing (R2) | FR-PET-011 |
| POST | /customers/merges · /pets/merges | Merge duplicates (step-up) | FR-PET-012 |
| GET | /me/pets/{id}/timeline | Owner health timeline | FR-PET-013 |
| POST, GET | /me/pets/{id}/passport-tokens · /public/passports/{token} | QR passport (R4) | FR-PET-014 |

### 10.4 STF / RES – Staff and resources

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /employees/invitations · /me/invitations/{token}/accept | Invite and create membership | FR-STF-001 |
| GET, POST | /employees/{id}/qualifications · /qualifications/{id}/verify | Qualifications and licences | FR-STF-002 |
| PUT | /employees/{id}/branches | Branch assignment | FR-STF-003 |
| GET, POST, PATCH | /shifts · /shifts/{id} | Rosters and shifts | FR-STF-004 |
| POST | /employees/{id}/unavailabilities | Leave and sudden absence | FR-STF-005 |
| PUT | /employees/{id}/capabilities | Service capabilities | FR-STF-006 |
| GET, POST | /staff-assignments?needsReassignment=true · /staff-assignments/{id}/reassign | Reassign work | FR-STF-007 |
| POST | /employees/{id}/offboard | Offboard (revokes access, keeps attribution) | FR-STF-008 |
| GET, POST, PATCH | /resources · /resources/{id} | Manage resources | FR-RES-001 |
| PUT | /offerings/{id}/resource-requirements | Resource requirements per service | FR-RES-002 |
| POST | /resources/{id}/reservations | Manual reservation or block (Idem) | FR-RES-003 |
| POST | /resources/{id}/status-changes | Out of service / maintenance | FR-RES-004 |
| GET | /resources/calendar?branchId=&from=&to= | Calendar and occupancy | FR-RES-005 |

### 10.5 SVC – Services and pricing

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST, PATCH | /services · /services/{id} | Service catalogue | FR-SVC-001 |
| GET, POST, PATCH | /branches/{id}/offerings · /offerings/{id} | Branch offering | FR-SVC-002 |
| GET, POST | /price-lists · /price-lists/{id} | Price lists and models | FR-SVC-003 |
| POST | /price-lists/{id}/versions · /price-versions/{id}/publish | Versioned prices | FR-SVC-004 |
| GET, POST | /price-versions/{id}/surcharges | Surcharges | FR-SVC-005 |
| GET, POST | /packages · /customers/{id}/package-purchases | Packages and entitlements (R2) | FR-SVC-006 |
| GET, POST | /promotions · /vouchers | Promotions and vouchers (R4) | FR-SVC-007 |
| POST | /price-estimates · /public/price-estimates | Price estimate | FR-SVC-008 |
| PUT | /offerings/{id}/prerequisites | Prerequisites and sequencing | FR-SVC-009 |

### 10.6 APT – Appointments and service orders

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET | /public/branches?near=&service=&date= | Search branches and services | FR-APT-001 |
| POST | /availability-queries · /me/availability-queries | Multi-service availability | FR-APT-002 |
| POST | /appointments · /me/appointments | Create appointment (Idem) | FR-APT-003 |
| – | (part of create; job J01) | Temporary holds with `holdUntil` | FR-APT-004 |
| POST | /appointments/{id}/confirm · /appointments/{id}/reject | Staff confirmation | FR-APT-005 |
| POST | /appointments/{id}/reschedule · /me/appointments/{id}/reschedule | Reschedule (Idem) | FR-APT-006 |
| POST | /appointments/{id}/cancel · /me/appointments/{id}/cancel | Cancel (Idem) | FR-APT-007 |
| POST | /service-orders | Walk-in visit (Idem) | FR-APT-008 |
| POST | /appointments/{id}/check-in | Check in, open service order (Idem) | FR-APT-009 |
| GET, POST | /branches/{id}/queue · /service-orders/{id}/priority | Visit queue | FR-APT-010 |
| PUT | /service-order-items/{id}/assignments | Assign staff and resources | FR-APT-011 |
| POST, PATCH | /service-orders/{id}/items · /service-order-items/{id} · /service-order-items/{id}/remove | Add, change, remove items (Idem on add) | FR-APT-012 |
| POST | /service-order-items/{id}/start · pause · resume · complete · abort | Item progress | FR-APT-013 |
| POST | /appointments/{id}/no-show | Mark no-show | FR-APT-014 |
| GET | /branches/{id}/overruns | Overruns and affected reservations | FR-APT-015 |
| POST | /service-orders/{id}/complete | Complete and close | FR-APT-016 |
| POST | /appointment-groups · /me/appointment-groups | Group booking (R2) | FR-APT-017 |
| GET | /staff-schedule?date= · /branches/{id}/schedule?date= | Staff day schedule | FR-APT-018 |

### 10.7 MED – Medical examination

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /service-orders/{id}/triage | Intake and triage | FR-MED-001 |
| POST | /service-order-items/{id}/encounter | Open encounter | FR-MED-002 |
| GET, PATCH | /encounters/{id} · /encounters/{id}/draft | Read; autosave SOAP draft (If-Match) | FR-MED-003 |
| POST, PATCH | /encounters/{id}/diagnoses · /diagnoses/{id} | Diagnoses | FR-MED-004 |
| POST | /encounters/{id}/procedures | Procedures with consumables (Idem) | FR-MED-005 |
| GET, POST, PATCH | /treatment-episodes · /treatment-episodes/{id} | Treatment episodes | FR-MED-006 |
| POST | /encounters/{id}/follow-ups | Follow-up | FR-MED-007 |
| POST | /encounters/{id}/referrals | Referral or transfer | FR-MED-008 |
| POST, GET | /encounters/{id}/documents · /files/{id}/download-url | Documents and images | FR-MED-009 |
| POST | /encounters/{id}/finalize | Finalize (sign) | FR-MED-010 |
| POST, GET | /encounters/{id}/addenda · /encounters/{id}/versions | Addendum; version history | FR-MED-011 |
| GET | /pets/{id}/clinical-history | Clinical history (staff) | FR-MED-012 |
| POST | /encounters/{id}/death-record | Death or euthanasia (with consent) | FR-MED-013 |

### 10.8 VAC – Vaccination

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST, PATCH | /vaccine-products · /vaccine-products/{id} | Vaccine products | FR-VAC-001 |
| GET, POST | /vaccination-protocols · /vaccination-protocols/{id}/approve · /retire | Protocol templates | FR-VAC-002 |
| POST | /pets/{id}/vaccination-plans · /vaccination-plans/{id}/approve | Personal plan | FR-VAC-003 |
| POST | /service-order-items/{id}/screening-decision | Screening and eligibility | FR-VAC-004 |
| POST | /service-order-items/{id}/vaccinations | Record administration (Idem) | FR-VAC-005 |
| POST | /pets/{id}/vaccination-records · /me/pets/{id}/vaccination-records · /vaccination-records/{id}/verify | External or historical record; verify | FR-VAC-006 |
| GET, POST | /pets/{id}/planned-doses · /planned-doses/{id}/postpone · /skip | Due status, reminders | FR-VAC-007 |
| POST | /vaccination-records/{id}/observations · /adverse-reactions | Post-vaccination observation | FR-VAC-008 |
| GET, POST | /inventory-batches/{id}/vaccination-trace · /batch-recalls/{id}/owner-notifications | Recall trace and action | FR-VAC-009 |
| GET | /me/pets/{id}/vaccination-booklet · /pets/{id}/vaccination-booklet | Electronic booklet (PDF) | FR-VAC-010 |
| POST | /service-order-items/{id}/parasite-preventions | Parasite prevention (Idem) | FR-VAC-011 |
| POST | /open-vials · /open-vials/{id}/draws · /open-vials/{id}/close | Multi-dose vials | FR-VAC-012 |

### 10.9 RX – Prescriptions

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST, PATCH | /encounters/{id}/prescriptions · /prescriptions/{id} | Draft prescription | FR-RX-001 |
| POST | /prescriptions/{id}/allergy-acknowledgements | Acknowledge allergy warning | FR-RX-002 |
| POST | /prescriptions/{id}/issue · cancel · replace | Issue, cancel, replace | FR-RX-003 |
| POST | /prescriptions/{id}/dispenses | Dispense full or partial (Idem) | FR-RX-004 |
| POST | /prescriptions/{id}/administrations | In-clinic administration (Idem) | FR-RX-005 |
| GET | /prescriptions/{id}/document · /me/prescriptions/{id}/document | Print or share | FR-RX-006 |
| POST | /dispenses/{id}/returns | Return to stock (R2, Idem) | FR-RX-007 |

### 10.10 INV – Inventory

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST, PATCH | /inventory-items · /inventory-items/{id} · /inventory-items/{id}/unit-conversions | Item catalogue | FR-INV-001 |
| GET, POST, PATCH | /warehouses · /warehouses/{id} | Warehouses | FR-INV-002 |
| GET, POST, PATCH | /suppliers · /suppliers/{id} | Suppliers | FR-INV-003 |
| POST | /goods-receipts | Receive goods (Idem) | FR-INV-004 |
| POST | /stock-consumptions | Consume from a source document (Idem) | FR-INV-005 |
| POST | /stock-reservations · /stock-reservations/{id}/release | Soft reservation | FR-INV-006 |
| POST | /stock-transfers · /stock-transfers/{id}/receive | Transfers (Idem) | FR-INV-007 |
| POST | /stock-counts · /stock-counts/{id}/submit · /approve | Count and adjustment | FR-INV-008 |
| POST | /stock-write-offs | Wastage and write-off (Idem) | FR-INV-009 |
| GET | /inventory-items/{id}/batch-suggestions?warehouseId=&quantity= | FEFO suggestion | FR-INV-010 |
| GET | /inventory-alerts · /stock-balances | Low-stock and expiry alerts | FR-INV-011 |
| POST | /inventory-batches/{id}/quarantine · recall · release | Quarantine or recall | FR-INV-012 |
| GET | /inventory-batches/{id}/usage-trace | Trace batch usage | FR-INV-013 |
| POST | /supplier-returns | Return to supplier (R2, Idem) | FR-INV-014 |
| POST | /stock-returns | Return unused items (Idem) | FR-INV-015 |

### 10.11 PAY – Billing and payment

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /quotations · /quotations/{id}/versions · /quotations/{id}/send | Create and revise quotation | FR-PAY-001 |
| POST | /me/quotations/{id}/accept · /me/quotations/{id}/decline · /quotations/{id}/record-acceptance | Accept or decline | FR-PAY-002 |
| POST | /service-orders/{id}/invoice · /invoices/{id}/issue | Draft and issue invoice | FR-PAY-003 |
| POST | /invoices/{id}/discounts · /invoices/{id}/entitlement-redemptions | Discounts, entitlements | FR-PAY-004 |
| POST | /payments | Offline payment (Idem) | FR-PAY-005 |
| POST, GET | /payment-intents · /me/payment-intents · /payment-intents/{id} | Online payment intent and status (Idem) | FR-PAY-006 |
| POST | /webhooks/payments/{provider}/{webhookKey} | Gateway callback | FR-PAY-007 |
| GET, POST | /deposit-requirements/{id} · /deposit-requirements/{id}/waive | Deposit status and waiver | FR-PAY-008 |
| POST | /payments/{id}/allocations | Allocate a payment to invoices (Idem) | FR-PAY-009 |
| POST | /refunds · /refunds/{id}/approve · reject · execute | Refunds (Idem) | FR-PAY-010 |
| POST | /invoices/{id}/adjustments · /invoices/{id}/void | Credit/debit note, void | FR-PAY-011 |
| POST | /cash-shifts · /cash-shifts/{id}/close | Cash shift | FR-PAY-012 |
| POST, GET | /settlement-imports · /reconciliation-items | Reconciliation (R2) | FR-PAY-013 |
| GET | /payments/{id}/receipt · /me/payments/{id}/receipt | Receipt (PDF) | FR-PAY-014 |
| POST | /invoices/{id}/e-invoices | E-invoice (R2) | FR-PAY-015 |
| GET | /customers/{id}/balance | Customer balance | FR-PAY-016 |

### 10.12 NOT – Notifications

| Method | Path | Purpose | FR |
|---|---|---|---|
| – | (outbox consumers, [08](08-notifications-jobs.md)) | Event notifications | FR-NOT-001 |
| – | (reminder_schedule + job J04) | Scheduled reminders | FR-NOT-002 |
| GET, POST | /notification-templates · /notification-templates/{id}/versions | Tenant templates | FR-NOT-003 |
| GET, PUT | /me/notification-preferences · /me/consents | Preferences and marketing consent | FR-NOT-004 |
| GET, POST | /notifications?status=FAILED · /notifications/{id}/retry · /webhooks/messaging/{provider} | Delivery tracking, retry, call list | FR-NOT-005 |
| GET, POST | /me/notifications · /me/notifications/{id}/read | In-app notification centre | FR-NOT-006 |
| GET, POST | /alerts · /alerts/{id}/acknowledge · /alerts/{id}/resolve | Staff operational alerts | FR-NOT-007 |

### 10.13 CX – Customer experience (R2/R4)

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /me/reviews | Rate and review a visit | FR-CX-001 |
| POST | /reviews/{id}/responses · /reviews/{id}/moderation | Respond and moderate | FR-CX-002 |
| GET, POST, PATCH | /complaints · /me/complaints | Complaints | FR-CX-003 |
| GET, PUT | /me/favourite-branches | Favourites | FR-CX-004 |
| GET | /me/loyalty | Loyalty points (R4) | FR-CX-005 |
| – | not designed (WONT) | Membership tiers | FR-CX-006 |

### 10.14 RPT – Reporting

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET | /reports/revenue | Revenue and collections | FR-RPT-001 |
| GET | /reports/appointments | Appointment statistics | FR-RPT-002 |
| GET | /reports/clinical-activity | Clinical activity (counts only) | FR-RPT-003 |
| GET | /reports/boarding-occupancy | Boarding occupancy (R2) | FR-RPT-004 |
| GET | /reports/inventory-movements | Inventory movement and valuation | FR-RPT-005 |
| GET | /reports/staff-workload | Staff workload | FR-RPT-006 |
| POST, GET | /report-exports · /report-exports/{id} | Async export (202), step-up | FR-RPT-007 |
| GET | /dashboards/organization | Organization dashboard | FR-RPT-008 |

### 10.15 ADM – System administration

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /platform/organizations/{id}/lifecycle-actions | Suspend, reactivate, close tenant | FR-ADM-001 |
| GET, POST, PATCH | /platform/reference-data/{type} | Reference data | FR-ADM-002 |
| GET | /audit-events · /platform/audit-events · /me/pets/{id}/access-trail | Audit query (itself audited) | FR-ADM-003 |
| POST | /platform/break-glass-requests · /break-glass-requests/{id}/approve · /platform/break-glass-grants/{id}/revoke | Break-glass access | FR-ADM-004 |
| GET, PATCH | /platform/settings · /organization/settings | Platform and tenant configuration | FR-ADM-005 |
| GET | /platform/security-events | Anomaly detection (R2) | FR-ADM-006 |
| POST, GET | /organization/data-exports · /organization/data-exports/{id} | Tenant export and offboarding (R2) | FR-ADM-007 |
| POST, GET | /me/data-subject-requests · /platform/data-subject-requests/{id}/complete | Data subject requests | FR-ADM-008 |

### 10.16 GRM – Grooming (R2)

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /service-order-items/{id}/grooming-record | Pre-grooming assessment | FR-GRM-001 |
| POST | /grooming-records/{id}/price-confirmation | Confirm final price | FR-GRM-002 |
| PATCH | /grooming-records/{id}/checklist | Checklist | FR-GRM-003 |
| POST | /grooming-records/{id}/add-on-requests · /me/add-on-approvals/{id}/decision | Propose add-on; owner decision | FR-GRM-004 |
| POST | /grooming-records/{id}/complete | Completion with photos | FR-GRM-005 |
| POST | /incidents | Incident and vet escalation | FR-GRM-006 |
| POST | /grooming-records/{id}/stop | Stop for non-cooperation | FR-GRM-007 |
| POST | /service-orders/{id}/handover | Authorised handover | FR-GRM-008 |
| GET, PUT | /pets/{id}/grooming-history · /pets/{id}/grooming-preferences | History and preferences | FR-GRM-009 |

### 10.17 HTL – Boarding (R2)

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST, PATCH | /kennel-types · /kennels | Kennel types and kennels | FR-HTL-001 |
| POST | /boarding-availability-queries · /me/boarding-availability-queries | Date-range availability | FR-HTL-002 |
| POST | /boarding-reservations · /me/boarding-reservations | Create reservation (Idem) | FR-HTL-003 |
| GET | /boarding-reservations/{id}/eligibility | Pre-stay eligibility | FR-HTL-004 |
| POST | /boarding-reservations/{id}/check-in | Check in (Idem) | FR-HTL-005 |
| GET, POST | /boarding-stays/{id}/care-tasks · /boarding-stays/{id}/care-logs | Care plan and log | FR-HTL-006 |
| POST | /boarding-stays/{id}/owner-updates | Owner updates | FR-HTL-007 |
| POST | /boarding-stays/{id}/escalations | Health concern escalation | FR-HTL-008 |
| POST | /boarding-stays/{id}/kennel-moves | Change kennel | FR-HTL-009 |
| POST | /boarding-stays/{id}/extensions | Extend stay (Idem) | FR-HTL-010 |
| POST | /boarding-stays/{id}/departure-changes | Early/late check-in or check-out | FR-HTL-011 |
| POST | /boarding-stays/{id}/check-out | Check out (Idem) | FR-HTL-012 |
| GET, POST | /boarding-stays?overdue=true · /boarding-stays/{id}/overdue-actions | Overdue pick-up | FR-HTL-013 |
| POST | /kennels/{id}/housekeeping-status | Housekeeping status | FR-HTL-014 |

### 10.18 LAB – Laboratory (R2)

| Method | Path | Purpose | FR |
|---|---|---|---|
| GET, POST | /lab-tests · /lab-tests/{id}/parameters · /parameters/{id}/reference-ranges | Catalogue and ranges | FR-LAB-001 |
| POST | /lab-orders | Create order | FR-LAB-002 |
| POST | /lab-orders/{id}/samples | Collect and label samples | FR-LAB-003 |
| POST | /samples/{id}/receive · /samples/{id}/reject | Receive or reject sample | FR-LAB-004 |
| POST | /lab-order-items/{id}/results | Enter results | FR-LAB-005 |
| POST | /lab-order-items/{id}/repeats | Repeat test | FR-LAB-006 |
| POST | /lab-results/{id}/release | Verify and release | FR-LAB-007 |
| POST | /lab-results/{id}/corrections | Correct released result | FR-LAB-008 |
| POST | /lab-orders/external-results | External results | FR-LAB-009 |
| GET | /pets/{id}/lab-trends | Trends (R4) | FR-LAB-010 |
| GET | /lab-orders/{id}/report | Lab report (PDF) | FR-LAB-011 |
| POST | /lab-orders/{id}/cancel · /lab-order-items/{id}/cancel | Cancel | FR-LAB-012 |

### 10.19 SUR – Surgery (R3)

| Method | Path | Purpose | FR |
|---|---|---|---|
| POST | /surgery-cases | Surgery request | FR-SUR-001 |
| POST | /surgery-cases/{id}/assessments | Pre-operative assessment | FR-SUR-002 |
| POST | /surgery-cases/{id}/plans | Plan version | FR-SUR-003 |
| POST | /surgery-cases/{id}/approve | Approve | FR-SUR-004 |
| POST | /surgery-cases/{id}/consents · /me/surgery-consents/{id}/sign | Consent | FR-SUR-005 |
| POST | /consents/{id}/withdraw · /consents/{id}/amend | Withdraw or amend consent | FR-SUR-006 |
| POST | /surgery-cases/{id}/schedule | Schedule (Idem) | FR-SUR-007 |
| PUT, POST | /surgery-cases/{id}/readiness-checklist · /surgery-cases/{id}/start | Readiness gate and start | FR-SUR-008 |
| POST | /surgery-cases/{id}/anesthesia-entries | Anaesthesia record | FR-SUR-009 |
| PUT | /surgery-cases/{id}/operation-record | Operation record | FR-SUR-010 |
| POST | /surgery-cases/{id}/consumptions | Consumables used (Idem) | FR-SUR-011 |
| POST | /surgery-cases/{id}/intraop-changes | Intra-operative change | FR-SUR-012 |
| POST | /surgery-cases/{id}/postpone · /surgery-cases/{id}/cancel | Postpone or cancel | FR-SUR-013 |
| POST | /surgery-cases/{id}/recovery-entries | Recovery monitoring | FR-SUR-014 |
| POST | /surgery-cases/{id}/discharge | Discharge and handover | FR-SUR-015 |
| POST | /surgery-cases/{id}/transfer | Continued care | FR-SUR-016 |
| POST | /surgery-cases/{id}/adverse-events | Adverse event or death | FR-SUR-017 |
| GET | /surgery-cases/{id}/report · /me/surgery-cases/{id}/summary | Report and owner summary | FR-SUR-018 |
