# FR – Laboratory & Diagnostics (LAB)

| Field | Value |
|---|---|
| Document ID | PHSMS-05-LAB |
| Version | 0.1.0 |
| Status | Draft – Pending Stakeholder Validation |
| Last Updated | 2026-12-08 |
| Related Documents | [Medical Rules](../06-business-rules/medical-business-rules.md), [Laboratory Workflow](../09-business-workflows/laboratory-workflow.md), [11 State Machines](../11-state-machines.md) |

**Model:**
- **LabOrder:** placed by a vet, has one or more LabOrderItems (tests or panels).
- **Sample:** a physical specimen with a label ID. **One sample can serve several order items**, and one item may need several samples (many-to-many through SampleAllocation).
- **LabResult:** belongs to an order item and has versions.

Lifecycles: [SM-08](../11-state-machines.md#sm-08-laborder), [SM-09](../11-state-machines.md#sm-09-laboratory-sample), [SM-10](../11-state-machines.md#sm-10-laboratory-result).

**Disclaimer:** PHSMS ships no reference ranges. Ranges are defined per organization and per species (and optionally per age band or analyser) (BR-LAB-005).

---

### FR-LAB-001 — Manage test catalogue, parameters and reference ranges
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Laboratory Technician (primary); Branch Manager (secondary)
- **Trigger:** Setup.
- **Preconditions:** –
- **Inputs:** Test or panel (e.g. CBC, biochemistry panel, urinalysis, faecal, parasite, rapid test), parameters (name, unit, result type quantitative/qualitative, allowed values), required sample type and volume, in-house or external, reference ranges by species/age band/analyser with version, critical limits.
- **Behavior:** The system shall maintain a versioned catalogue. Changes to a reference range create a new version and never alter results that were already flagged.
- **Outputs → Post:** Catalogue version.
- **Business Rules:** BR-LAB-004, BR-LAB-005, BR-LAB-007
- **Dependencies:** FR-SVC-001
- **AC:**
  - AC1: Given a range change today, Then yesterday's results keep the range version they were flagged against.

### FR-LAB-002 — Create laboratory order
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Veterinary Surgeon (primary)
- **Trigger:** Diagnostic or pre-operative need.
- **Preconditions:** Encounter or surgery case exists.
- **Inputs:** Tests or panels, clinical question, priority (`ROUTINE`/`URGENT`), performing location (in-house/external), fasting or other notes.
- **Behavior:** The system shall create a LabOrder with items, add chargeable items to the ServiceOrder (subject to FR-APT-012 approval rules), and determine the required samples by merging items that can share a sample type.
- **Outputs → Post:** LabOrder `ORDERED`; sample requirements.
- **Business Rules:** BR-LAB-007, BR-MED-008
- **Dependencies:** FR-MED-002, FR-APT-012
- **AC:**
  - AC1: Given CBC and a biochemistry panel, both satisfiable by blood samples, Then the system proposes the sample requirements from the catalogue mapping. The tube types are clinic-defined.

### FR-LAB-003 — Collect and label samples
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinary Technician, Laboratory Technician (primary)
- **Trigger:** Collection.
- **Preconditions:** Order `ORDERED`.
- **Inputs:** Sample type, collection time, collector, allocations to order items.
- **Behavior:** The system shall create Samples with unique, printable label IDs (barcode or QR containing no personal data) and link each to the items it serves.
- **Outputs → Post:** Sample `COLLECTED`; order `IN_PROGRESS`.
- **Business Rules:** BR-LAB-007, BR-SEC-012
- **Dependencies:** FR-LAB-002
- **AC:**
  - AC1: Given one blood sample allocated to two tests, Then both items reference the same sample ID.

### FR-LAB-004 — Receive, accept or reject a sample
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Laboratory Technician (primary); Veterinarian (secondary)
- **Trigger:** The sample arrives at the bench, or at the external lab.
- **Preconditions:** Sample `COLLECTED`/`IN_TRANSIT`.
- **Inputs:** Accept, or reject with a reason (e.g. haemolysed, insufficient volume, mislabelled, wrong container), and a recollection request.
- **Behavior:** The system shall record acceptance. On rejection it marks the dependent items `AWAITING_RECOLLECTION` and notifies the ordering vet. A sample marked `LOST` follows the same path. Charges for items that cannot be done are reversed when the items are cancelled.
- **Outputs → Post:** Sample `ACCEPTED`/`REJECTED`/`LOST`.
- **Business Rules:** BR-LAB-002
- **Dependencies:** FR-NOT-007
- **AC:**
  - AC1: Given a rejected sample serving 2 items, Then both items show `AWAITING_RECOLLECTION` with the reason.

### FR-LAB-005 — Enter results
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Laboratory Technician, Veterinary Technician, Veterinarian (primary)
- **Trigger:** Analysis done.
- **Preconditions:** Sample `ACCEPTED`.
- **Inputs:** Per parameter: value (numeric with unit, or coded qualitative value), method or analyser, comments, attached printout.
- **Behavior:** The system shall validate units and value types, flag each value against the applicable reference range version (low, high, abnormal, critical), store the range snapshot, and set the result to `ENTERED` (preliminary). Critical values trigger an immediate alert to the ordering vet.
- **Outputs → Post:** Result `ENTERED`; flags; alerts.
- **Business Rules:** BR-LAB-004, BR-LAB-006
- **Dependencies:** FR-LAB-001, FR-NOT-007
- **AC:**
  - AC1: Given a value above the critical limit, Then the ordering vet receives an alert that requires acknowledgement.

### FR-LAB-006 — Repeat a test
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Laboratory Technician, Veterinarian (primary)
- **Trigger:** Doubtful result or analyser error.
- **Preconditions:** Result `ENTERED` or `VERIFIED`, not yet released.
- **Inputs:** Reason; same sample or a new one.
- **Behavior:** The system shall record a rerun attempt linked to the item, keep all attempts, and require the verifier to choose the reportable attempt.
- **Outputs → Post:** Attempt history.
- **Business Rules:** BR-LAB-003
- **Dependencies:** FR-LAB-005
- **AC:**
  - AC1: Given 2 attempts, Then the released report shows the chosen attempt, and the other attempt is visible in staff history.

### FR-LAB-007 — Verify and release results
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, or Laboratory Technician with the `LAB_VERIFIER` qualification (primary)
- **Trigger:** Results entered.
- **Preconditions:** All parameters of the item entered.
- **Inputs:** Verification, interpretation comment (optional).
- **Behavior:** The system shall allow only authorised verifiers to verify. Self-verification by the person who entered the result is allowed only if the organization's policy permits it, and it is then flagged. Release publishes the result to the encounter, to any linked surgery case readiness check and, if configured, to the owner portal.
- **Outputs → Post:** Result `RELEASED`.
- **Business Rules:** BR-LAB-001
- **Dependencies:** FR-STF-002
- **AC:**
  - AC1: Given a result not verified, Then it is invisible to the owner and is not counted as available for surgery readiness.

### FR-LAB-008 — Correct a released result
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Verifier (primary); Veterinarian, Pet Owner (secondary, notified)
- **Trigger:** An error is found after release.
- **Preconditions:** Result `RELEASED`.
- **Inputs:** Corrected values, reason.
- **Behavior:** The system shall create a new result version `CORRECTED`, keep the previous version visible as superseded, re-run the flags, and notify the ordering vet, the owner (if the result was visible to them) and any surgery case that used the result.
- **Outputs → Post:** Result `CORRECTED` (version n+1).
- **Business Rules:** BR-LAB-003, BR-DAT-001
- **Dependencies:** FR-NOT-001
- **AC:**
  - AC1: Given a surgery case whose readiness referenced the old version, Then its readiness checklist item is reset to "re-review required".

### FR-LAB-009 — Record external laboratory results
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Laboratory Technician, Veterinarian (primary); External Laboratory (secondary, deferred integration)
- **Trigger:** An external report is received.
- **Preconditions:** Order item with performing location "external", sample `IN_TRANSIT`.
- **Inputs:** External lab name, report reference, report file, optional structured values.
- **Behavior:** The system shall attach the report and allow optional structured entry flagged against the external lab's stated ranges (entered as given). The result is verified and released by a vet before the owner can see it.
- **Outputs → Post:** Result `RELEASED`.
- **Business Rules:** BR-LAB-001, BR-LAB-004
- **Dependencies:** FR-MED-009
- **AC:**
  - AC1: Given only a PDF without structured values, Then release is still allowed and the result is labelled "attachment only".

### FR-LAB-010 — Compare results over time
- **Priority:** COULD · **Release:** R4 · **Status:** DEFERRED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** Review.
- **Preconditions:** Several released results of the same parameter.
- **Inputs:** Parameter, period.
- **Behavior:** The system shall show a table or chart of the parameter's history with units and range versions.
- **Outputs → Post:** Trend view.
- **Business Rules:** BR-LAB-004
- **Dependencies:** FR-LAB-007
- **AC:**
  - AC1: Given results in different units, Then the system does not plot them on one axis without a defined conversion.

### FR-LAB-011 — Produce lab report
- **Priority:** SHOULD · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian, Laboratory Technician (primary); Pet Owner (secondary)
- **Trigger:** Release.
- **Preconditions:** Result `RELEASED` or `CORRECTED`.
- **Inputs:** –
- **Behavior:** The system shall produce a PDF report with the clinic header, pet, sample, collection time, values, units, reference ranges, flags, verifier, and the version or correction note.
- **Outputs → Post:** PDF.
- **Business Rules:** BR-LAB-003
- **Dependencies:** FR-LAB-007
- **AC:**
  - AC1: Given a corrected result, Then the report shows "Corrected report – supersedes version n".

### FR-LAB-012 — Cancel lab order or items
- **Priority:** MUST · **Release:** R2 · **Status:** PROPOSED · **Objective:** BO-03
- **Actors:** Veterinarian (primary)
- **Trigger:** No longer needed, the owner declined, or a sample cannot be obtained.
- **Preconditions:** Item not `RELEASED`.
- **Inputs:** Reason.
- **Behavior:** The system shall cancel the items and reverse their unbilled charge lines. Consumables already used stay consumed (BR-INV-007).
- **Outputs → Post:** Item `CANCELLED`.
- **Business Rules:** BR-INV-007, BR-FIN-001
- **Dependencies:** FR-PAY-011
- **AC:**
  - AC1: Given an item cancelled after sample collection, Then the collection consumables remain deducted.
