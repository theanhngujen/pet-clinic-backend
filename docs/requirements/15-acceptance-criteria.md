# 15 – Acceptance Criteria Framework

| Field | Value |
|---|---|
| Document ID | PHSMS-15 |
| Version | 0.1.0 |
| Status | Q01–Q70 approved within their stated scope. Other items retain their individual review status. |
| Last Updated | 2026-12-11 |
| Related Documents | [05 FRs](05-functional-requirements/README.md), [07 NFRs](07-non-functional-requirements.md), [14 Scenarios](14-business-scenarios.md), [16 RTM](16-traceability-matrix.md), [20 Roadmap](20-mvp-and-release-roadmap.md) |

## 1. Levels of acceptance criteria

| Level | Where it is defined | ID convention | Count (computed 2026-12-08) |
|---|---|---|---|
| Requirement level | The **AC** list of each FR in [05](05-functional-requirements/README.md), written as Given / When / Then | `<FR-ID>.ACn`, for example `FR-APT-003.AC1` | 251 ACs across 222 FRs (every FR has at least one) |
| Scenario level (end-to-end) | The **AC** line of each scenario in [14](14-business-scenarios.md) | `<SC-ID>.AC`, for example `SC-24.AC` | 37 |
| Non-functional | The **Acceptance** column of each NFR in [07](07-non-functional-requirements.md) | `<NFR-ID>.AC` | 64 NFRs |
| Release level | §4 of this document | `AC-REL-nn` | 10 |

The AC IDs are not repeated in this document. Each criterion has a single source: the requirement it belongs to.

## 2. Writing rules for requirement-level ACs

1. Use **Given** (state), **When** (action), **Then** (observable result). One behaviour per AC.
2. The result must be observable through the UI, an export, a notification or the audit log. Internal implementation is not tested.
3. Include at least one **negative** AC when the FR has a permission check, a validation or a state precondition. Examples: a technician cannot create a prescription (FR-RX-001.AC1); a start is refused after consent is withdrawn (SC-11).
4. Numbers in ACs that come from configuration (thresholds, grace periods, hold durations) refer to the configured value. Use approved Q34 and Q51–Q59 defaults where applicable.
5. ACs must not contain medical parameters invented by the analyst. Clinical values come from clinic configuration (ASM-11).

## 3. Definition of Ready and Definition of Done

### 3.1 Definition of Ready (an FR can enter development)

- The status is PROPOSED or CONFIRMED (not NEED VALIDATION), or the open part is isolated behind configuration.
- The related open questions are answered or explicitly deferred.
- The ACs cover the main path, permission checks and the main exception.
- The BRs referenced by the FR have a defined validation and failure behaviour.
- Dependencies (FR, EXT) are available or stubbed.

### 3.2 Definition of Done (an FR is accepted)

For delivery evidence and the full engineering gates use the [backend ticket definition of done](../agents/definition-of-done.md).

- All `<FR-ID>.ACn` pass in a test environment with at least two organizations and two branches.
- Tenant isolation tests (§5, suite TS-01) pass for every new data access path.
- Audit entries are created where the FR or BR-SEC-* requires them.
- Validate localized backend messages against the API contract. UI review belongs to the consuming repository.
- The RTM row is updated (UC, scenario and test references).

## 4. Release-level acceptance criteria

| ID | Release | Criterion | Verified by |
|---|---|---|---|
| AC-REL-01 | R1 | Every R1 MUST FR (114) passes its ACs. R1 SHOULD FRs (35) are passed or explicitly deferred by the Product Owner. | Test report |
| AC-REL-02 | R1 | Scenarios SC-01, SC-02, SC-03, SC-04, SC-21, SC-22, SC-24, SC-25, SC-26, SC-27, SC-28, SC-30, SC-31, SC-32, SC-33, SC-34, SC-35, SC-37 pass end to end. | E2E test report |
| AC-REL-03 | R1 | A pilot clinic completes one full working day (bookings, walk-ins, exams, vaccinations, dispensing, payments, day close) without paper fallback for these flows. | Pilot sign-off |
| AC-REL-04 | R1 | Security suites TS-01 to TS-05 pass; no open High finding. | Security test report |
| AC-REL-05 | R1 | Legal review items needed for go-live are answered: OQ-08, OQ-09, OQ-10, OQ-14, OQ-15. | Decision log |
| AC-REL-06 | R2 | Every R2 MUST FR (29) passes. Scenarios SC-05 to SC-08, SC-16 to SC-20 and SC-29 pass. | Test report |
| AC-REL-07 | R2 | Boarding capacity tests show no overbooking under concurrent bookings (NFR-CON-01, BR-HTL-001). | Concurrency test |
| AC-REL-08 | R3 | Every R3 MUST FR (17) passes. Scenarios SC-09 to SC-15, SC-23 and SC-36 pass. | Test report |
| AC-REL-09 | R3 | OQ-04 (consent validity) and OQ-13 (surgeon and anaesthesia roles) are answered, and the surgical consent template is approved by the clinic's legal advisor. | Decision log |
| AC-REL-10 | All | No requirement in the release is in status NEED VALIDATION unless it is behind a disabled configuration flag. | RTM review |

## 5. Cross-cutting test suites

| Suite | Purpose | Related requirements |
|---|---|---|
| TS-01 Tenant isolation | For every read and write path, a user of Org A cannot see or change Org B data, including by guessed identifiers, exports, search and notifications. | BR-SEC-001, NFR-SEC-*, THR-01, SC-31 |
| TS-02 Role and scope | Each role template in [03](03-stakeholders-and-actors.md#6-rolepermission-matrix-role-templates) is tested for allowed and denied actions, at branch and organization scope. | BR-SEC-002..BR-SEC-004 |
| TS-03 Consent and sharing | Cross-org sharing grants, revocation, ownership transfer and caregiver expiry. | FR-PET-007, FR-PET-008, FR-PET-011, SC-28, SC-29 |
| TS-04 Concurrency and idempotency | Parallel holds, duplicate callbacks, repeated submissions, optimistic locking. | BR-SCH-001, BR-FIN-003, BR-DAT-007, SC-21, SC-25 |
| TS-05 Audit completeness | Sensitive actions (clinical finalization, addenda, refunds, discounts, role changes, break-glass) create complete audit entries. | NFR-AUD-*, BR-SEC-* |
| TS-06 Financial integrity | Invoice totals, allocations, refunds ≤ captured, credit notes, cash shift balance. | BR-FIN-*, SC-26 |
| TS-07 Inventory integrity | Ledger balance equals the sum of movements; no negative stock; FEFO; recall blocks. | BR-INV-*, SC-03, SC-04 |
