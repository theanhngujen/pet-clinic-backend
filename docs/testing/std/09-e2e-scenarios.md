# STD 09 – End-to-End Scenarios (R1)

AC-REL-02 lists the R1 scenarios. Each scenario's steps and acceptance criterion are in [SRS 14](../../requirements/14-business-scenarios.md) and are **not copied**; this file adds the backend preconditions, API path and checks. Level L5, executed through the API only with provider stubs.

| ID | Req | P | Preconditions | Input / API path | Expected (in addition to `SC-nn.AC`) |
|---|---|---|---|---|---|
| E2E-SC-01 | SC-01, FR-APT-002/003, FR-APT-009, FR-VAC-004/005, FR-PAY-003 | P1 | Exam, vaccination (needs screening), grooming (sequential) offered at A1 | availability → appointment → check-in → items → screening → vaccination → invoice → payment | One ServiceOrder; three items; one stock issue; one invoice with three lines and price snapshots |
| E2E-SC-02 | SC-02, BR-VAC-002 | P1 | As SC-01 | screening `POSTPONE` with new date | Item `NOT_PERFORMED`; reservation released; exam charged, vaccine not; no stock issue; due date moved, reminders re-planned; follow-up offered |
| E2E-SC-03 | SC-03, BR-INV-001 | P1 | Vaccine on-hand 0 at A1 | vaccination | `STOCK_INSUFFICIENT`; item stays `WAITING`; owner can be rebooked |
| E2E-SC-04 | SC-04, BR-VAC-006 | P1 | Batch used for 3 pets | recall | TC-BR-079 checks plus owner notifications (no clinical detail) |
| E2E-SC-21 | SC-21, NFR-CON-01 | P1 | One slot | parallel booking | TC-CON-001 |
| E2E-SC-22 | SC-22, BR-SCH-013 | P1 | Vet with 3 items tomorrow | leave recorded → reassign | Items flagged; reassigned; owners notified only if time changes; nothing auto-cancelled |
| E2E-SC-24 | SC-24, BR-FIN-008 | P1 | Hold expired | late callback | TC-CON-030/031 (design workaround, OD-16) |
| E2E-SC-25 | SC-25, BR-FIN-003 | P1 | Intent pending | duplicate callbacks | TC-CON-050 |
| E2E-SC-26 | SC-26, BR-FIN-005/006 | P1 | Paid invoice with 3 services, 1 not performed | refund of the unperformed part | Refund amount ≤ captured; approval routed per thresholds; stock not restored (BR-INV-007) |
| E2E-SC-27 | SC-27, BR-RX-002 | P1 | Issued Rx 10 units, on-hand 6 | dispense 6, later 4 | `PARTIALLY_DISPENSED` → `DISPENSED`; two stock issues; two charge lines |
| E2E-SC-28 | SC-28, BR-PET-002 | P2 | Pet with caregiver | transfer | TC-BR-051 and TC-SEC-041 |
| E2E-SC-30 | SC-30, BR-ORG-004 | P2 | Branch with future appointments (packages are R2: skipped) | close branch | Blocked until appointments resolved (clinic-initiated cancel → full refund) |
| E2E-SC-31 | SC-31, BR-SEC-003 | P1 | Vet in two orgs | context switch | TC-SEC-005 |
| E2E-SC-32 | SC-32, BR-SEC-009 | P1 | Staff is customer | own discount | TC-SEC-027 |
| E2E-SC-33 | SC-33, BR-FIN-012 | P1 | Price change between booking and visit | check-in | TC-BR-112 |
| E2E-SC-34 | SC-34, BR-SCH-012 | P2 | Late arrival → overrun | J19 | Downstream flagged; proposals; no auto move |
| E2E-SC-35 | SC-35, BR-SEC-005 | P1 | Support ticket | break-glass | TC-SEC-030 |
| E2E-SC-37 | SC-37, BR-DAT-012, FR-PET-012 | P2 | Walk-in pet; owner created same pet online | link and merge | Customer linked after verification; pets merged by staff with audit; no automatic merge |
| E2E-R1-01 | UC-MED-01, UC-RX-01, UC-INV-01 (RRI-20, STP G-02) | P1 | Owner books exam online with deposit | pay deposit → check-in → triage → encounter (SOAP, diagnosis) → Rx issue → dispense (FEFO batch) → finalize → invoice (deposit allocated) → cash payment → close shift | All states terminal as expected; stock ledger = balance; audit has every sensitive action; owner timeline shows summary, Rx and receipt. **STD-defined scenario; needs BA review** |
| E2E-R1-02 | FR-APT-014, BR-SCH-007, BR-FIN-007 | P1 | Confirmed with deposit | no-show after grace | Deposit forfeited per snapshot; counter +1; notification |
| E2E-R1-03 | FR-ORG-001/002, FR-STF-001, FR-SVC-002 | P1 | New organization | register → verify → branch → invite vet → qualification → enable services → publish | Org listed publicly only after verification; clinical services enabled only after qualification (onboarding path for the pilot) |

Scenarios of later releases (SC-05..20, SC-23, SC-29, SC-36) are listed in [10-traceability](10-traceability.md#5-scenarios) and not designed here.

## Approved backend acceptance cases

| ID | Req | P | Preconditions | Flow | Expected |
|---|---|---|---|---|---|
| E2E-R1-04 | FR-RX-004, FR-PAY-003, SC-27 | P1 | Closed visit, 12 units already paid | Pick up remaining 18 units at same branch | Create second invoice for 18 under original order. First paid invoice remains immutable. |
| E2E-R1-05 | FR-PET-008, FR-VAC-007, BR-PET-002 | P1 | Active plan, deposited future booking and authorized caregiver | Resolve deposit, transfer pet, check reminders | Preserve pet identity and plan. End old access and consents. Respect selected visibility and original debtor. |
