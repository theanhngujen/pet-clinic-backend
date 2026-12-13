# Domain Docs

The [approved backend decision index](../requirements/backend-decisions.md) links the 70 product owner decisions to their detailed specifications.

Single-context repository: one backend, one domain. The domain docs already exist at the paths below; use them in place.

## Before exploring, read these

| Doc | Path | Use for |
|---|---|---|
| Glossary | `docs/requirements/21-glossary.md` | Domain vocabulary |
| ADRs and open decisions | `docs/design/11-risks-decisions.md` (§2 ADR-001.., §4 OD-xx) | Architecture decisions to respect |
| SRS | `docs/requirements/SRS.md` and its chapters | Requirements (source of truth); FR/BR/NFR/SM IDs |
| SDS | `docs/design/SDS.md` and its chapters | Design: modules, data model, API, security, jobs |
| API contract | `src/main/resources/openapi/openapi.yaml` | Contract-first API (ADR-004) |
| STP / STD | `docs/testing/STP.md`, `docs/testing/STD.md`, `docs/testing/std/` | Test IDs, priorities, expected results |
| Traceability | `docs/requirements/16-traceability-matrix.md`, `docs/design/10-traceability.md`, `docs/testing/std/10-traceability.md` | FR ↔ BR ↔ design ↔ test links |

Don't create a root `GLOSSARY.md` or a `docs/adr/` folder. New terms go into `21-glossary.md`. New ADRs go into the `11-risks-decisions.md` ADR table with the next `ADR-0NN` number. The traceability files are generated: rerun `node tools/gen-design-trace.js` or `node tools/gen-test-trace.js` instead of editing them by hand.

## Use the glossary's vocabulary

When your output names a domain concept (in an issue title, a refactor proposal, a hypothesis, a test name), use the term as defined in the glossary. Keep requirement, rule and test IDs exactly as written. If a concept you need isn't in the glossary, either you're inventing language the project doesn't use (reconsider) or there's a real gap (note it for `/domain-modeling`).

## Flag ADR conflicts

If your output contradicts an existing ADR or a resolved decision (DEC-xx, OD-xx), surface it explicitly rather than silently overriding:

> _Contradicts ADR-003 (shared schema + RLS), but worth reopening because…_
