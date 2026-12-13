# STD 03 – Database Tests

Level L2 against PostgreSQL 17 in Testcontainers, built **only** by the Flyway scripts, connected with the real application roles ([SDS 03 §1–2](../../design/03-data-model.md#2-database-roles)).

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-DB-001 | ADR-003, SDS 03 §8 | P1 | L2 | Empty database | Flyway migrate | Run all migrations; run `validate` | Success; extensions `pg_trgm`, `unaccent`, `btree_gist`, `citext` present; `f_unaccent_lower` is `IMMUTABLE` |
| TC-DB-002 | SDS 03 §8 (expand/contract) | P2 | L2 | DB at release N−1 with seed data | Migrate to N | Run; run N−1 app test suite smoke against migrated DB | Migration succeeds; N−1 smoke passes (backward compatible) |
| TC-DB-003 | SDS 03 §1 | P1 | L2 | Migrated schema | Catalog query | List tenant tables lacking `org_id NOT NULL`, `uq_<t>_org_id`, RLS enabled + forced | Empty list |
| TC-DB-004 | SDS 03 §1 (tenant-safe FK) | P1 | L2 | Org A appointment, Org B pet | Insert appointment (Org A) with `pet_id` of Org B as owner role | SQL | FK violation on `(org_id, pet_id)` |
| TC-DB-010 | SDS 03 §1 RLS, BR-SEC-001 | P1 | L2 | Rows for Org A and B | As `phsms_app`, `SET LOCAL app.org_id = A`; select/update/delete B's rows | SQL | 0 rows visible/affected |
| TC-DB-011 | SDS 03 §1 RLS (fail closed) | P1 | L2 | Same | As `phsms_app` **without** `app.org_id` | Select | 0 rows; no error leaks data |
| TC-DB-012 | SDS 03 §1 RLS | P1 | L2 | Same | As `phsms_app`: `SET app.bypass_rls='on'`, `SET ROLE phsms_jobs` | SQL | Variable has no effect; `SET ROLE` denied (no membership) |
| TC-DB-013 | SDS 03 §2 | P1 | L2 | – | As `phsms_xread`: INSERT/UPDATE any table; SELECT a table outside its grant | SQL | Permission denied for writes and non-granted tables |
| TC-DB-014 | SDS 03 §2 | P2 | L2 | – | As `phsms_report`: SELECT base table; SELECT reporting view with `app.org_id`=A | SQL | Base table denied; view returns Org A rows only |
| TC-DB-015 | SDS 03 §2 | P2 | L2 | Pool config | Insert with `phsms_app` pool; transaction ends | Next transaction on same connection without `SET LOCAL` | `app.org_id` not carried over (SET LOCAL scope) |
| TC-DB-020 | BR-DAT-001, BR-INV-010, BR-DAT-011, NFR-AUD-01 | P1 | L2 | Rows in `stock_transaction`, `encounter_version`, `audit_event`, issued `invoice_line`, `payment` | UPDATE and DELETE as `phsms_app` | SQL per table | Rejected (trigger `forbid_update_delete()` or missing grant) |
| TC-DB-021 | BR-INV-002 | P1 | L2 | Stock transaction for (source, line, movement) | Insert duplicate key | SQL | Unique violation `uq_stock_source` |
| TC-DB-022 | BR-INV-001 | P1 | L2 | Balance 0 | Insert issue making on-hand −1 | SQL / domain | `CHECK (on_hand_base >= 0)` violation |
| TC-DB-023 | BR-FIN-003 | P1 | L2 | Payment with gateway txn T | Insert second payment with T (same provider) | SQL | Unique violation |
| TC-DB-024 | Charge-line uniqueness, SM-18 | P1 | L2 | Charge line C on voided invoice line | Insert new invoice line for C | SQL | Allowed (no unique on `invoice_line.charge_line_id`); `uq_charge_source` still blocks a second charge for the same source line |
| TC-DB-025 | BR-SCH-001 | P1 | L2 | – | Two overlapping `CONFIRMED` reservations exceeding capacity inserted by bypassing the service | SQL | Documented: DB does not block multi-capacity overlap; the service lock is the control → covered by TC-CON-001; for capacity-1 resources the exclusion constraint (if defined) rejects |
| TC-DB-026 | BR-PET-004 | P1 | L2 | Active pet with chip X | Insert second active pet with X; inactive with X | SQL | Partial unique index rejects active duplicate; inactive allowed |
| TC-DB-027 | BR-DAT-012 | P1 | L2 | Verified phone on active user | Insert second active user with same verified phone | SQL | Partial unique violation |
| TC-DB-028 | BR-MED-004, TC-ST-202 | P2 | L2 | – | Insert diagnosis status `RESOLVED` | SQL | `CHECK` violation |
| TC-DB-029 | BR-FIN-004, NFR-DI-02 | P1 | L2 | – | Insert negative `*_vnd` where not a signed delta | SQL | `CHECK (>= 0)` violation |
| TC-DB-030 | SDS 03 §1 polymorphic refs | P2 | L2 | – | Insert reservation with `source_type`='FOO' | SQL | `CHECK` violation; valid type with unknown `source_id` is rejected by the owning service (L2 service test) |
| TC-DB-031 | BR-SEC-005 | P2 | L2 | – | Insert break-glass grant with `expires_at` = starts + 4 h 1 min | SQL | `CHECK` violation |
| TC-DB-040 | NFR-AUD-01, J10 | P1 | L2 | 3 concurrent tx write audit rows; tx with lower `seq` commits last | Run J10 between commits; run again after all commit | Job | First batch excludes in-flight rows; second batch seals them; every row sealed exactly once; chain verifies |
| TC-DB-041 | NFR-AUD-01 | P1 | L2 | Sealed chain | As owner role, alter one sealed row; run chain verifier | SQL + verify | Verifier reports the first broken batch |
| TC-DB-042 | NFR-AUD-03 | P2 | L2 | 1 year of audit for one org (generated) | Query by actor, target, pet, period | SQL via API | Uses the listed indexes (EXPLAIN shows index scan); results within scope only |
| TC-DB-043 | SDS 03 audit partitions | P2 | L2 | – | Insert audit row for next month | SQL | Partition exists (created ahead by migration/job); PK `(seq, occurred_at)` |
| TC-DB-050 | NFR-LOC-04 | P1 | L2 | Customer "Nguyễn Thị Hồng" | Search `nguyen thi hong`, `NGUYEN`, `hồng` | Repository search | All match; trigram index used |
| TC-DB-051 | BR-DAT-008 | P2 | L2 | DB timezone set to UTC; JVM set to Asia/Ho_Chi_Minh | Store and read `timestamptz` | Round-trip | Same instant; business `date` columns unchanged |
| TC-DB-052 | SDS 03 §1 money/qty | P2 | L2 | – | Insert quantity `0.0005` into `numeric(14,3)` | SQL | Rounded/rejected per service validation (service rejects precision > 3) |
| TC-DB-060 | BR-DAT-006 | P1 | L2 | Row version 3 | JdbcClient update with version predicate 2 | Save | Zero rows updated → mapped to `412 VERSION_STALE` (TC-API-012) |
| TC-DB-061 | BR-DAT-009 | P3 | L2 | Customer with C3 columns ([SDS 03 §7](../../design/03-data-model.md)) | Run anonymisation | Execute | All inventoried C3 columns replaced; FK integrity preserved |

## Approved backend acceptance cases

| ID | Req | P | L | Preconditions | Input | Steps | Expected |
|---|---|---|---|---|---|---|---|
| TC-DB-062 | FR-MED-006, BR-SEC-001 | P1 | L2 | Encounter for Pet A, two episodes for A and another for B | Link encounter to episodes | Save | Accept two distinct same-pet links. Reject cross-pet and cross-tenant links. |
| TC-DB-063 | FR-AUTH-009, BR-SEC-002 | P1 | L2 | Role assignment and branch belong to different orgs | Insert role_assignment_branch | SQL | Composite FK rejects cross-tenant reference. Same-org branch grant succeeds. |
