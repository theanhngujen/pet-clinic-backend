# STD 04 – API Contract and Integration Tests

Basis: [SDS 04](../../design/04-api-design.md) and [openapi.yaml](../../../src/main/resources/openapi/openapi.yaml), the shared contract with the frontend repository. Level L4 unless stated.

## 1. Contract governance

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-API-001 | NFR-MNT-04, ADR (contract-first) | P1 | CI | PR changes `openapi.yaml` | Spectral ruleset | Lint | 0 errors (naming, problem responses on every operation, `operationId`, security scheme on non-public paths) |
| TC-API-002 | NFR-MNT-04 | P1 | CI | PR vs `main` | oasdiff | Compare | Breaking change fails the build unless the path is under a new version or flagged `x-unreleased` |
| TC-API-003 | SDS 04 §1 | P1 | L4 | Running app | Every operation in `openapi.yaml` | Call happy path from fixtures; validate response against schema | 100% operations exercised; every response (2xx and problem) schema-valid |
| TC-API-004 | SDS 04 §1 | P1 | L4 | Running app | Spring request mappings vs contract | Compare generated interfaces with controllers | No endpoint exists outside the contract (except actuator on the management port) |
| TC-API-005 | SDS 01 runtime | P1 | L4 | – | `GET /actuator/health` on management port; on public port | Call | Management: `UP`; public port: `404` |

## 2. Conventions, headers and errors

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-API-010 | SDS 04 errors (RFC 9457) | P1 | L4 | – | Invalid body (missing required, wrong enum, extra unknown field) | POST /appointments | `400`, `application/problem+json`, `code=VALIDATION_FAILED`, `errors[]` with JSON pointers; no stack trace or SQL text (NFR-USA-04) |
| TC-API-011 | SDS 04 errors | P1 | L4 | – | Trigger each mapped domain exception (fixtures) | Call | HTTP status and `code` equal the error catalogue ([SDS 05 §8](../../design/05-business-logic.md)); `ruleId` present for `RULE_VIOLATION` |
| TC-API-012 | BR-DAT-006, NFR-CON-02, FI-10 | P1 | L4 | Pet with ETag `"3"` | PATCH with `If-Match: "2"`; without `If-Match`; with `"3"` | Calls | `412 VERSION_STALE` with current ETag; `428 VERSION_REQUIRED`; `200` with ETag `"4"` |
| TC-API-013 | BR-DAT-007, FI-09 | P1 | L4 | Idem command (POST /payments) | No `Idempotency-Key`; malformed key | Calls | `400 VALIDATION_FAILED` (required); idempotency behaviour in TC-CON-040.. |
| TC-API-014 | NFR-OBS-01 | P2 | L4 | – | With `X-Request-Id: abc`; without | Calls | Echoed `abc`; generated value returned; same ID in logs and problem `instance` |
| TC-API-015 | SDS 04 pagination | P1 | L4 | 45 customers | `limit` absent, 20, 100, 101, 0; follow `nextCursor` | GET /customers | Default 20; 101 and 0 → `400`; pages disjoint and complete; last page without `nextCursor`; tampered cursor → `400` |
| TC-API-016 | SDS 04 pagination | P2 | L4 | Paging through list while a new row is inserted | Follow cursors | GET | No duplicates or skips of pre-existing rows (keyset) |
| TC-API-017 | NFR-LOC-02, BR-DAT-008 | P2 | L4 | – | Any resource with instants, money | GET | Instants ISO-8601 UTC with `Z`; money integer VND fields `*Vnd`; business dates `YYYY-MM-DD` |
| TC-API-018 | NFR-USA-02, NFR-LOC-01 | P3 | L4 | – | `Accept-Language: en`; `vi`; absent | Error response | `title`/`detail` localized; default `vi`; `code` unchanged |
| TC-API-019 | SDS 04 status codes | P2 | L4 | – | Create resource | POST | `201` + `Location`; async export `202` + status URL; commands on existing aggregate `200` with representation |
| TC-API-020 | FI-11, NFR-PERF-04 | P2 | L4 | Queue resource with ETag | GET with `If-None-Match` current; after change | Calls | `304` without body; `200` with new ETag after change |
| TC-API-021 | SDS 04 §3 | P2 | L4 | – | `DELETE`, `PUT` on an operation not defined | Call | `405` problem; no DELETE operation exists in the contract |
| TC-API-022 | BR-SEC-012 | P1 | L4 | – | Inspect all IDs in responses | Scan | IDs are UUIDv7 strings; no sequential numbers; document numbers (invoice no.) are display-only and not accepted as path IDs |

## 3. CORS and browser integration

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-API-030 | SDS 04 CORS | P1 | L4 | Allowed origin list = staging frontend origin | Preflight `OPTIONS` from allowed origin for POST with `Idempotency-Key, If-Match, X-PHSMS-CSRF` | Call | `Access-Control-Allow-Origin` = that origin (no `*`), `Allow-Credentials: true`, methods `GET, POST, PATCH, PUT, OPTIONS`, exposed headers include `ETag, Location, Retry-After` |
| TC-API-031 | SDS 04 CORS | P1 | L4 | – | Preflight from `https://evil.example` | Call | No CORS allow headers |
| TC-API-032 | SDS 04 CORS | P1 | L4 | – | Browser-origin request to `/webhooks/payments/...` | Call with `Origin` | Rejected; no CORS headers |
| TC-API-033 | SDS 04 CORS | P2 | L4 | – | Preflight for `DELETE` | Call | Method not allowed in response |

## 4. Authentication integration (FI-01..FI-11)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-API-040 | FI-01, FR-AUTH-003 | P1 | L4 | Verified user | Valid credentials | POST /auth/login | `200` `accessToken` (ES256, `exp` = 5 min); `Set-Cookie: __Secure-phsms_rt` with `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`; refresh token not in body |
| TC-API-041 | FI-02, FR-AUTH-006 | P1 | L4 | User with TOTP | Login | POST /auth/login; POST /auth/login/2fa | `202` + `challengeId`, no token; after valid code `200` tokens |
| TC-API-042 | FI-03 | P1 | L4 | Access token expired (clock +5 min) | Call API; refresh with cookie and `X-PHSMS-CSRF: 1` | Calls | `401 TOKEN_EXPIRED`; refresh `200` new access token and **rotated** cookie |
| TC-API-043 | FI-03, CSRF | P1 | L4 | Valid cookie | Refresh without `X-PHSMS-CSRF` | POST /auth/refresh | `403 FORBIDDEN`; cookie not rotated |
| TC-API-044 | FI-04 | P2 | L4 | No cookie | Refresh | POST | `401` |
| TC-API-045 | FI-05, FR-AUTH-012 | P1 | L4 | User staff in Org A and owner | GET /me/contexts; switch to STAFF(A, A1) | Calls | Lists both; new token carries only Org A context; old token still owner-scoped until expiry, cannot access staff paths |
| TC-API-046 | FI-06, BR-SEC-010 | P1 | L4 | `oo1` session older than step-up window | Role grant | POST role assignment; POST /auth/step-up; retry | `403 STEP_UP_REQUIRED`; after step-up `200` |
| TC-API-047 | FI-07, FR-AUTH-004 | P3 | L4 | WireMock Google | `{code, codeVerifier, redirectUri}` (valid, wrong verifier, unregistered redirect) | POST /auth/oauth/google | Valid → tokens; others → `401`/`400`; ID token `aud`, `iss`, `nonce` validated |
| TC-API-048 | FI-08 | P1 | L4 | Logged-in | Logout; then refresh with old cookie | Calls | `204`, cookie cleared; refresh `401 SESSION_REVOKED` |
| TC-API-049 | `/me` audiences, SDS 06 §2.4 | P1 | L4 | Staff-context token | GET /me/notifications; GET /me/pets; GET /staff-schedule | Calls | `200`; `403` (owner endpoint); `200`. With OWNER token: `200`, `200`, `403` |

## 5. Input validation and edge cases

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-API-050 | SDS 04 errors, BR-SEC-012 | P1 | L4 | – | Path ID `abc`, UUID of wrong version, valid UUID that does not exist | GET /pets/{id} | Malformed → `400 VALIDATION_FAILED`; unknown → `404 NOT_FOUND` (same body as a foreign-tenant ID) |
| TC-API-051 | NFR-DI-02 | P1 | L4 | – | Money: `-1`, `0`, `1.5`, `9223372036854775808`, string `"100"` | POST /payments | Negative, fractional, overflow, wrong type → `400`; `0` → `400` for a payment (amount > 0) |
| TC-API-052 | BR-INV-006 | P1 | L4 | Item allows 3 decimals | Quantity `0`, `-1`, `0.001`, `0.0001` | POST /stock-consumptions | `0`, negative, > 3 decimals → `400`; `0.001` accepted |
| TC-API-053 | NFR-LOC-04, NFR-INT-02 | P2 | L4 | – | Names with Vietnamese diacritics, NFD vs NFC forms, emoji, 255 / 256 chars | POST customer, then search | Stored NFC-normalised; search by NFD finds it; max length enforced (`400` at limit + 1) |
| TC-API-054 | BR-SCH-003 | P1 | L4 | – | Appointment start in the past; `end <= start`; date `2027-02-30` | POST /appointments | `422 OUTSIDE_BOOKABLE_WINDOW` / `400` / `400` |
| TC-API-055 | FR-APT-003 | P2 | L4 | – | Empty item list; same service twice for the same pet in one appointment; 11 items (above configured max) | POST /appointments | `400`; duplicate per policy (`422 RULE_VIOLATION` unless the service allows quantity); over max `400` |
| TC-API-056 | BR-VAC-007, BR-DAT-008 | P2 | L1 | Interval 1 month | Previous dose on Jan 31, Feb 29 (leap year), Dec 31 | Compute next due | Feb 28/29, Mar 29, Jan 31 next year: end-of-month rule documented and stable |
| TC-API-057 | BR-SCH-003 | P2 | L1 | Branch open until 23:59; service 30 min | Slot 23:45 | Availability | Not offered (no service crosses closing or midnight unless opening hours span it) |
| TC-API-058 | BR-DAT-006 | P2 | L4 | – | `If-Match` with weak ETag `W/"3"`, list of ETags, `*` | PATCH | Only exact strong ETag accepted; others `412` |
| TC-API-059 | SDS 04 conventions | P2 | L4 | – | Body > max size (1 MB JSON); malformed JSON; wrong `Content-Type` | POST | `413` / `400` / `415` as problem responses |

## 6. Endpoint groups without explicit TCs

Endpoint behaviour per FR is covered by `AT-<FR>.ACn` ([STD §3](../STD.md#3-acceptance-tests-derived-from-the-rtm)) plus TC-API-003 schema validation. Paths not yet in `openapi.yaml` (STP B-04) get TC-API-003 coverage when they are added.
