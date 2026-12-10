# 22 – Requirements Review Report and Quality Gate

| Field | Value |
|---|---|
| Document ID | PHSMS-22 |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [16 RTM](16-traceability-matrix.md), [19 Registers](19-assumptions-and-open-questions.md), [18 Risks](18-risk-register.md), [WORK_LOG](WORK_LOG.md) |

## 1. Review method

The review combined four perspectives:

1. **Self-review by role:** BA (completeness), Solution Architect (consistency of model and states), QA (testability), and veterinary operations (clinical realism without invented parameters).
2. **Scenario walkthroughs:** the 37 scenarios in [14](14-business-scenarios.md).
3. **Automated checks:** a throw-away Node.js script, kept outside the repository, that parsed every Markdown file. It checked:
   - ID uniqueness;
   - references to undefined IDs, with ranges such as `FR-PET-004..FR-PET-007` expanded;
   - relative links and heading anchors;
   - required FR fields;
   - orphans.
4. **Comparison against the original brief:**
   - the six service groups;
   - the 14 shared modules;
   - the 30 required use cases;
   - the 14 workflows;
   - the 30 required scenarios.

The findings are not a stakeholder review. All issues marked *Resolved* were resolved **in the documents by the analyst**. They still need stakeholder confirmation.

## 2. Issue register

**Severity:**

- **High:** blocks a correct or safe system.
- **Medium:** causes rework or a risk if not fixed.
- **Low:** clarity or style.

| Issue ID | Module | Related Requirement | Issue Type | Description | Severity | Recommendation | Status |
|---|---|---|---|---|---|---|---|
| RRI-01 | Scope | [01 §4.1](01-project-vision-and-scope.md#41-boundary-surgery-recovery-inpatient-care-and-emergency) | Conflict | The brief puts advanced surgery in scope but inpatient care out of scope. Surgery needs post-operative recovery. | High | Recovery and discharge stay inside SurgeryCase. Non-surgical observation stays out. Add a transfer path. | Resolved (DEC-05, FR-SUR-014..FR-SUR-016); OQ-05 open |
| RRI-02 | Actors | [03](03-stakeholders-and-actors.md) | Ambiguity | "Veterinary Surgeon" as a separate role would duplicate the Veterinarian permissions. | Medium | Model it as a SURGERY qualification on a Veterinarian. | Resolved (DEC-18) |
| RRI-03 | EMR | [05 README](05-functional-requirements/README.md), [12](12-conceptual-domain-model.md) | Duplication | The brief lists EMR as a separate module. Separately, the candidate entities Encounter and MedicalRecord overlap. | Medium | EMR is the combination of MED, VAC, RX, LAB and SUR records over one pet timeline, not a separate module. Encounter is the medical record unit. | Resolved |
| RRI-04 | ADM | [system-administration.md](05-functional-requirements/system-administration.md) | Duplication | Admin functions proposed in the brief repeat AUTH (role management) and PET (data correction) functions. | Low | ADM keeps only platform-level administration. Other functions are referenced, not repeated. | Resolved |
| RRI-05 | APT | FR-APT-003, FR-SVC-009 | Missing requirement | No sequencing or prerequisite rules for multi-service bookings (SC-01). | Medium | Add service prerequisites and planner rules. | Resolved (FR-SVC-009, BR-SCH-008) |
| RRI-06 | APT | SM-04 | Missing state | No `NOT_PERFORMED` outcome for an item that was planned but clinically not done (SC-02). | Medium | Add the outcome and its charge rule. | Resolved |
| RRI-07 | LAB | [12](12-conceptual-domain-model.md) | Model error | A 1:1 sample-to-test model cannot represent one sample serving several tests (SC-06). | Medium | Use SampleAllocation (M:N). | Resolved |
| RRI-08 | LAB / SUR | FR-LAB-008, BR-SUR-002 | Missing requirement | Correcting a released lab result did not affect surgery readiness (SC-08). | High | Reset the readiness item and notify the surgeon. | Resolved |
| RRI-09 | SUR | FR-SUR-007, SM-16 | Missing state | No tentative OR reservation before the owner accepts the quotation (SC-10). | Medium | Add TENTATIVE scheduling. | Resolved |
| RRI-10 | HTL | FR-HTL-005 | Missing requirement | No emergency-care consent and spending limit at boarding check-in (SC-16). | High | Capture the consent with a limit at check-in. | Resolved |
| RRI-11 | PAY | BR-FIN-008 | Missing requirement | No rule for a successful payment after the booking hold expired (SC-24). | High | Re-hold, offer alternatives, or refund automatically. | Resolved |
| RRI-12 | INV / VAC | FR-INV-012, UC-VAC-02 | Scope gap | A manufacturer recall that affects several organizations cannot be handled under tenant isolation. Each organization must act alone. | Medium | Consider a platform-level recall bulletin that organizations opt into (future). | Open |
| RRI-13 | ORG | FR-ORG-009, BR-ORG-004, BR-FIN-013 | Missing requirement | Branch closure did not handle prepaid packages and customer credits (SC-30). | High | Add wind-down obligations. | Resolved |
| RRI-14 | PAY | BR-SEC-009 | Missing rule | A staff member could approve discounts on their own pet's invoice (SC-32). | Medium | Conflict-of-interest rule. | Resolved; the rule is NEED VALIDATION |
| RRI-15 | SVC / PAY | BR-FIN-012 | Ambiguity | Which price applies when the price list changes between booking and visit (SC-33)? | Medium | Default to the visit-day price, with owner acknowledgement above a threshold. | Resolved; the policy is NEED VALIDATION |
| RRI-16 | ADM | FR-ADM-004 | Missing actor | No actor existed for platform support access to clinic data (SC-35). | High | Add the Platform Support Agent with break-glass access. | Resolved (ACT-16) |
| RRI-17 | PET | FR-PET-002, FR-PET-012 | Missing requirement | A clinic-created pet and an owner-created pet for the same animal produced two timelines (SC-37). | Medium | Add claim and merge flows. | Resolved; merge risk RSK-07 |
| RRI-18 | SUR | BR-SUR-001 | Missing path | No emergency surgery path without a prior quotation (SC-36). | High | Emergency clause with mandatory documentation. | Resolved; legal validity OQ-04 |
| RRI-19 | Roadmap | [20](20-mvp-and-release-roadmap.md) | Feasibility | The proposed Phase 1 has no clinical records, so a clinic could not use it. Laboratory in Phase 2 makes R1 very large. | Medium | Merge Phase 1 and Phase 2 into R1; move LAB to R2. | Resolved (DEC-07, DEC-19); needs Product Owner confirmation |
| RRI-20 | All | [16 §3](16-traceability-matrix.md#3-orphan-and-gap-checks) | Traceability gap | 71 FRs have no use case or scenario, and 18 use cases are not exercised by a scenario. They are mainly configuration, catalogue, reporting and notification FRs. | Low | Keep the FR-level ACs as the acceptance basis. Add scenarios for UC-MED-01, UC-RX-01 and UC-INV-01 in the next iteration because these are core R1 flows. | Open |
| RRI-21 | CX, INV, NOT, GRM, RES | FR-CX-004, FR-CX-006, FR-INV-011, FR-NOT-003, FR-GRM-003, FR-RES-005 | Traceability gap | 6 FRs reference no business rule. | Low | Accepted for display and configuration features. Review FR-INV-011 (alert thresholds) for a possible rule. | Open |
| RRI-22 | GRM / SUR / HTL | BR-GRM-007 | Naming | The authorised-handover rule applies to every service but carries the GRM prefix. | Low | Move it to a global prefix in the next version (ID change needs a stable-ID policy). | Open |
| RRI-23 | LAB, RPT | FR-LAB-007, FR-RPT-* | Actor naming | Some FRs name functional actors ("Verifier", "Report users") rather than actors from [03](03-stakeholders-and-actors.md). | Low | Map them to role templates (for example, Verifier = Veterinarian or Laboratory Technician with a verification permission). | Open |
| RRI-24 | Legal | [02 §4](02-business-context-and-research.md#4-legal-and-regulatory-findings) | Unverified source | Legal findings come from web research and have not been reviewed by a lawyer. Rx drug rules, retention periods and address structure were not researched. | High | Legal review before R1 (AC-REL-05). | Open (OQ-08..OQ-11, OQ-14) |
| RRI-25 | Market | [02 §2](02-business-context-and-research.md#2-market-context) | Unverified source | The market and problem statements are hypotheses. There is no field research. | High | Pilot interviews (OQ-01). | Open |
| RRI-26 | Grooming | BR-GRM-001 | Clarity | The scenario walkthrough confirmed that pre-existing marks recorded at grooming assessment are the main protection in incident disputes. | Low | Keep photo capture at assessment as MUST. | Resolved (no change needed) |

**Summary:** 26 issues.

| Severity | Count | Open |
|---|---|---|
| High | 9 | 2 (RRI-24, RRI-25) |
| Medium | 11 | 1 (RRI-12) |
| Low | 6 | 4 (RRI-20, RRI-21, RRI-22, RRI-23) |

## 3. Quality gate results

All results were computed by the validation script on 2026-12-08, after the corrections in this review.

| # | Check | Result | Outcome |
|---|---|---|---|
| QG-01 | Duplicate IDs (FR, BR, NFR, UC, SC, SM, WF, DEC, OQ, ASM, RSK, RRI and others) | 0 duplicates | Pass |
| QG-02 | References to undefined IDs | 0 | Pass |
| QG-03 | Broken relative links or anchors | 0 | Pass |
| QG-04 | FRs missing Priority, Release, Status, Objective or Actors | 0 of 222 | Pass |
| QG-05 | FRs without acceptance criteria | 0 of 222 (251 ACs) | Pass |
| QG-06 | BRs not enforced by any FR | 0 of 132. BR-DAT-008 and BR-VAC-008 were found unlinked and were fixed. | Pass after fix |
| QG-07 | Use cases referencing unknown FRs | 0 of 45 | Pass |
| QG-08 | Use cases marked detailed without a specification | 0 of 30 | Pass |
| QG-09 | The six service groups each have FRs, BRs, a workflow, state machines and scenarios | VAC, MED (+RX), GRM, HTL, LAB, SUR: all present | Pass |
| QG-10 | The 30 required scenarios are present | SC-01..SC-30 present, plus 7 additional | Pass |
| QG-11 | The 30 required use cases are specified | 30 detailed specifications | Pass |
| QG-12 | Statuses use only the allowed set (CONFIRMED, PROPOSED, NEED VALIDATION, DEFERRED, REJECTED) | FR: PROPOSED 207, NEED VALIDATION 9, DEFERRED 6. BR: PROPOSED 94, NEED VALIDATION 31, CONFIRMED 7. NFR: PROPOSED 54, NEED VALIDATION 10. | Pass |
| QG-13 | No document marked Approved or Production Ready | All documents: "Draft – Pending Stakeholder Validation" | Pass |
| QG-14 | FRs without a use case or scenario | 71 | Accepted with observation (RRI-20) |
| QG-15 | FRs without a business rule | 6 | Accepted with observation (RRI-21) |

**Gate decision:**

- **Passed for the purpose of a stakeholder review.** The set is internally consistent and traceable.
- It is **not** ready for development commitment. The High open issues (RRI-24, RRI-25) and the open questions that AC-REL-05 needs must be closed first.

## 4. What the 7 CONFIRMED business rules mean

CONFIRMED is used only for 7 rules that follow directly from explicit statements in the brief: BR-MED-005 (no automated clinical decisions; AI must not replace the veterinarian), BR-VAC-003 and BR-LAB-005 and BR-SUR-010 (clinical parameters are clinic-defined; the analyst must not invent medical parameters), BR-SUR-005 (end of surgery is not discharge), BR-FIN-001 (financial status is independent of clinical status) and BR-INV-007 (used items are not returned to stock automatically). It does not mean stakeholder approval of the details of these rules.
