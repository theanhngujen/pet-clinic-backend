# STD 05 – Security Tests

Suites TS-01..TS-05 come from [SRS 15 §5](../../requirements/15-acceptance-criteria.md) (AC-REL-04). Controls come from [SDS 06](../../design/06-security.md).

## 1. TS-01 Tenant isolation (BR-SEC-001, NFR-SEC-03, THR-01)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-001 | BR-SEC-001, NFR-SEC-03, THR-02, THR-03 | P1 | L4 | Generated: for **every** operation with a path ID, a fixture object in Org B | Org A staff token (highest role `oo1`) | Call each operation with Org B's ID | `404 NOT_FOUND` (not `403`; existence not revealed); no state change in Org B |
| TC-SEC-002 | BR-SEC-001 | P1 | L4 | Same | Org A token, body references an Org B ID (e.g. `petId` in POST /appointments, `batchId` in vaccination) | Call each create/command | `404`/`422`; nothing created |
| TC-SEC-003 | BR-SEC-001, BR-PET-006, THR-03 | P1 | L4 | Data in Org A and B | Org A token | Every list/search/export/report endpoint | Results contain only Org A rows (assert `org_id` on every item via DB lookup) |
| TC-SEC-004 | BR-SEC-001, NFR-PRV-06 | P1 | L2 | Event for Org B pet | Notification fan-out | Dispatch | Recipients only Org B staff / the pet's owner |
| TC-SEC-005 | SC-31, BR-SEC-003 | P1 | L5 | `vet1` employed by Org A and Org B | Context Org A; read Org B pet by ID | Call | `404`; after switch to Org B, Org A pet → `404` |
| TC-SEC-006 | BR-SEC-012 | P2 | L4 | – | Guessed sequential/random UUIDs | 1,000 random IDs on GET /pets/{id} | All `404`; rate-limit kicks in before enumeration completes |
| TC-SEC-007 | BR-SEC-001, webhook | P1 | L4 | Org A and B merchants | Callback signed with Org A secret to Org B `webhookKey` | POST webhook | Rejected (signature); no payment change |
| TC-SEC-008 | BR-SEC-001, files | P1 | L4 | File of Org B | Org A requests download URL | POST /files/{id}/download-url | `404` |

## 2. TS-02 Role and scope (BR-SEC-002..004, BR-SEC-007..009)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-020 | BR-SEC-003, FR-AUTH-010, [SRS 03 §6](../../requirements/03-stakeholders-and-actors.md), THR-01 | P1 | L4 | Role × permission matrix from SRS 03 §6 loaded as data | One user per role template | For each (role, operation): call | Allowed → 2xx/business error; denied → `403 FORBIDDEN`. Matrix result equals SRS 03 §6 |
| TC-SEC-021 | BR-SEC-002 | P1 | L4 | `rec1` assigned to A1 only | Read/modify A2 appointment, invoice, stock | Calls | `403`/`404`; customer and pet master data of the org readable (org-wide) |
| TC-SEC-022 | BR-SEC-004, THR-04 | P1 | L4 | `manager_clinical_read`=false | `bm1` reads encounter detail; writes SOAP | Calls | Summary only (no SOAP fields); write `403`. With flag true: full read, audited; write still `403` |
| TC-SEC-023 | BR-SEC-004 | P1 | L4 | – | `pa1` reads any clinical endpoint | Calls | `403` |
| TC-SEC-024 | BR-SEC-004 | P2 | L4 | `cash1`, groomer | GET pet | Call | Only alerts, allergies, care instructions, identifiers (field-level filter) |
| TC-SEC-025 | BR-SEC-007 | P1 | L4 | Pet with draft encounter, finalized encounter, internal notes, Rx draft and issued | Owner GET timeline | GET /me/pets/{id}/timeline | Only finalized summaries, issued Rx, vaccinations, invoices; drafts/internal notes absent |
| TC-SEC-027 | BR-SEC-009, SC-32 | P1 | L4 | `rec1` is the customer on invoice I | `rec1` applies discount / approves refund on I | Calls | `422 CONFLICT_OF_INTEREST`; treating own pet allowed but audit flag set |
| TC-SEC-028 | BR-SEC-011 | P1 | L4 | Requester = approver for refund, write-off, adjustment, discount override | Approve | Calls | `422 SAME_PERSON_APPROVAL` each |
| TC-SEC-029 | BR-SEC-006, FR-AUTH-011 | P1 | L4 | `tech1` holds token (valid 5 min) | Revoke membership (also: role removal, password reset, account suspension); call API on the same instance; second fixture with two instances | Calls | Next request on either instance after commit rejects revoked access; affected membership sessions end, revoked grants lose their scoped permissions. Other contexts retain access and authored records keep attribution |
| TC-SEC-030 | BR-SEC-005, FR-ADM-004, THR-13 | P1 | L4 | Support ticket | `pa1` requests; Org Owner approves; `pa1` reads; `pa1` writes; time +4 h 1 min | Calls | Read OK and audited with grant ID; write `403`; after expiry `403`; tenant sees access trail; J15 ends grant |
| TC-SEC-031 | BR-SEC-005 | P2 | L4 | Grant requested | Requester approves own request | Call | `422 SAME_PERSON_APPROVAL` |

## 3. TS-03 Consent and sharing

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-040 | BR-PET-003, FR-PET-007 | P2 | L4 | Caregiver invited, not accepted | Caregiver acts | Call | `403` until accepted; revocation by owner effective on next request |
| TC-SEC-041 | BR-PET-002, SC-28 | P2 | L5 | Transfer accepted | Old owner and their caregiver read pet | Calls | `404`; organization records stay with organizations |

Sharing between organizations (BR-PET-005, FR-PET-011) is R2 and is tested by its ATs only. Caregiver scope limits are TC-BR-053.

## 4. Authentication and session (NFR-SEC-01, 02, 06, 12)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-050 | NFR-SEC-01 | P1 | L2 | – | Register owner with 7, 8 chars; staff with 9, 10 chars; password in breached list; 129 chars | Register | 7 rejected, 8 OK; 9 rejected, 10 OK; breached rejected; >128 rejected. Stored hash is Argon2id |
| TC-SEC-051 | FR-AUTH-003, THR-12 | P1 | L4 | N = 5 | 5 consecutive wrong passwords, then the correct password; wait out the lock; 4 wrong then 1 correct then 4 wrong | Login | 6th attempt (even correct) → `401 ACCOUNT_LOCKED` with `Retry-After`, user notified, audited; after lock ends, success; counter resets on success (no lock in the 3rd case); unknown user and wrong password give the same message and similar timing (AC3) |
| TC-SEC-052 | NFR-SEC-06, FR-AUTH-002 | P1 | L4 | OTP sent at T | Verify at T+5 min−1 s; at T+5 min+1 s; 6th attempt; resend at T+59 s | Calls | OK; `OTP_EXPIRED`; `OTP_ATTEMPTS_EXCEEDED`; `429 RATE_LIMITED` with `Retry-After` |
| TC-SEC-053 | NFR-SEC-02, BR-SEC-010 | P1 | L4 | `oo1` without 2FA enrolled; `pa1`; role flagged privileged by org | Login | POST /auth/login | personal OWNER actions remain available. Privileged context returns TWO_FACTOR_ENROLMENT_REQUIRED until enrollment and verification. Receptionist without flag may enter their context |
| TC-SEC-054 | BR-SEC-010, THR-15 | P1 | L4 | `oo1` with 2FA | Export, role grant, break-glass approval without recent step-up | Calls | `403 STEP_UP_REQUIRED` each |
| TC-SEC-055 | FR-AUTH-006 | P2 | L4 | Recovery codes issued | Use code twice | Login | First OK; second rejected |
| TC-SEC-056 | NFR-SEC-12 | P1 | L4 | Refresh token R1 rotated to R2 | Reuse R1 | POST /auth/refresh | `401`; whole token family revoked (R2 also rejected) |
| TC-SEC-057 | NFR-SEC-12 | P2 | L4 | Staff idle 30 min (V) | Refresh at V−1 min, V+1 min | Calls | OK; `401 SESSION_REVOKED` |
| TC-SEC-058 | FR-AUTH-005 | P1 | L4 | – | Reset for unknown and known email | POST reset | Same response and timing class; token single-use, expiring; all sessions revoked after reset |
| TC-SEC-059 | JWT validation | P1 | L4 | – | Token with `alg=none`, HS256 with public key, wrong `iss/aud`, missing `exp`, tampered payload; a forged token that is also expired | Calls | All `401 TOKEN_INVALID`. A genuine token whose only defect is expiry is `401 TOKEN_EXPIRED` (TC-API-042, SDS 04 FI-03) |
| TC-SEC-061 | NFR-SEC-06, THR-12 | P1 | L4 | OTP limits per SDS 06 §9 | 6 OTP sends to one phone within 1 h (60 s apart); 21 sends from one IP to different phones | POST OTP send | 6th per destination and 21st per IP → `429 RATE_LIMITED`; org SMS daily budget alert raised at threshold |
| TC-SEC-060 | NFR-SEC-06 | P2 | L4 | – | Exceed limits on /auth/login, /public/branches, webhooks | Burst | `429` + `RateLimit-*` headers; limits per SDS 06 rate table |

## 5. Data protection, files and secrets

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-070 | NFR-SEC-07, THR-07 | P1 | L4 | – | Upload: PDF renamed `.jpg`; `.exe` renamed `.pdf`; SVG with `<script>`; 20 MB; 20 MB+1 B; EICAR file; JPEG with GPS EXIF | POST /files | Content-type by magic bytes; `FILE_TYPE_NOT_ALLOWED` (also for SVG); 20 MB OK; `FILE_TOO_LARGE`; `FILE_INFECTED` (not downloadable); EXIF stripped |
| TC-SEC-071 | NFR-SEC-07 | P1 | L4 | Clean file | Download URL; use at 10 min−1 s and 10 min+1 s | Calls | Signed URL works then `403` from storage; bucket not publicly listable |
| TC-SEC-072 | NFR-SEC-05, NFR-SEC-10 | P1 | L2 | Merchant secret, TOTP secret stored | Read raw DB column | SQL | Ciphertext (`bytea`, `key_id`); not in API responses (masked) |
| TC-SEC-073 | NFR-OBS-01, NFR-SEC-10 | P1 | L4 | Run full API suite with log capture | Scan logs | Regex/PII scanner | No tokens, passwords, OTPs, phone, email, names, clinical text; only IDs |
| TC-SEC-074 | NFR-SEC-09, THR-08 | P2 | L1 | – | Generate 10,000 verification/QR tokens | Analyse | ≥ 128-bit random, opaque, revocable, expiring |
| TC-SEC-075 | NFR-PRV-06, THR-14 | P1 | L2 | All notification templates | Render with clinical fixtures | Render | No diagnosis, result or drug name in SMS/Zalo/email body; link to authenticated view only |
| TC-SEC-076 | NFR-SEC-08, THR-06 | P1 | L4 | Intent 500,000 | Callback with amount 50,000 / currency USD / invalid signature | Webhook | Rejected, payment stays `PENDING`, security event logged |
| TC-SEC-077 | NFR-SEC-04 | P1 | L6 | Staging | TLS scan | testssl.sh / SSL Labs | TLS ≥ 1.2, HSTS, grade A |
| TC-SEC-078 | NFR-SEC-11 | P1 | CI | Each build | SCA, image scan, secret scan | Trivy, Dependency-Check, gitleaks | No Critical/High unaccepted findings; no secrets |
| TC-SEC-079 | NFR-SEC-11 | P2 | L6 | Staging | ZAP API scan with `openapi.yaml` | Scan | No High alerts; Mediums triaged |
| TC-SEC-080 | NFR-SEC-11 | P1 | Manual | Pre-release | ASVS L2 checklist | Review | All applicable items pass or accepted |
| TC-SEC-081 | THR-05, FR-AUTH-009 | P1 | L4 | `bm1` (branch A1) | Grant ORG_OWNER; grant a role at A2; grant own account a higher role | POST role assignment | Each `403 FORBIDDEN`; no assignment created; attempt audited |
| TC-SEC-082 | THR-05, BR-SEC-001 (mass assignment) | P1 | L4 | Org A token | Bodies with extra `orgId` (Org B), `branchId` outside scope, `status`, `createdBy`, `version` | POST/PATCH on pets, appointments, invoices | Unknown/server-owned fields rejected `400 VALIDATION_FAILED` (DTO allow-list); never applied |
| TC-SEC-083 | NFR-SEC-11, NFR-SEC-03 (injection, ASVS V5) | P1 | L4 | – | `q` and `sort` values: `' OR 1=1--`, `name;drop`, `-createdAt,unknownField`, very long string (10 kB) | GET /customers | No SQL error; injection is a literal search; unknown sort field `400`; oversize `400` |
| TC-SEC-084 | NFR-SEC-07, NFR-PRV-06 | P1 | L4 | Pet name and notes contain `<script>alert(1)</script>` and `{{7*7}}` | Render email/Zalo template and prescription PDF | Render | Output escaped; no template evaluation of user data |
| TC-SEC-085 | NFR-INT-02 (CSV formula injection), THR-15 | P2 | L4 | Customer named `=HYPERLINK("http://x")` | CSV/XLSX export | Export | Cell prefixed/escaped so it is not evaluated as a formula |
| TC-SEC-086 | NFR-SEC-07 | P2 | L4 | – | Upload with filename `../../etc/passwd`, 300-char name, RTL override chars | POST /files | Stored under server-generated key; original name sanitised in `Content-Disposition` |
| TC-SEC-087 | SDS 06 §3 CSRF | P1 | L4 | Valid refresh cookie and header | `/auth/refresh` with `Origin` missing; with disallowed `Origin` | Calls | `403 FORBIDDEN`; cookie not rotated |
| TC-SEC-088 | NFR-SEC-08, BR-FIN-003 | P2 | L4 | – | Callback to unknown `webhookKey`; replayed old callback (timestamp outside tolerance, if provider supports) | POST webhook | `404` with no detail; replay rejected; security event |

## 6. TS-05 Audit completeness (BR-DAT-002, NFR-AUD-*)

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-SEC-090 | TS-05, BR-DAT-002 | P1 | L4 | List of sensitive actions: finalize, addendum, Rx issue/cancel, refund request/approve, discount override, write-off, adjustment approval, role grant/revoke, break-glass, context switch, export, clinical read by manager, login success/failure | Perform each | Query /audit-events | One entry per action with actor, context, action, target, time, outcome, reason (when required), request ID; C2 fields only as names |
| TC-SEC-091 | NFR-AUD-03, FR-ADM-003 | P2 | L4 | Audit data | `bm1` queries own branch; Org B; `pa1` queries platform audit | Calls | Scoped results; querying the audit log is itself audited |
| TC-SEC-093 | BR-SEC-005 | P1 | L4 | Break-glass reads happened | Owner/tenant GET access trail | GET /me/pets/{id}/access-trail | Entries show platform access with grant reference |

## 7. TS-04 Concurrency and idempotency

Defined in [06-transactions-concurrency](06-transactions-concurrency.md) (TC-CON-001..052).
