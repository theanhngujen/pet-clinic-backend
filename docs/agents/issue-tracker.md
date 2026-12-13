# Issue tracker: Local Markdown

Issues are tracked as Markdown files in `.scratch/`.

## Conventions

- One effort per directory: `.scratch/<effort-slug>/`. The R1 backlog uses `.scratch/r1-mvp/`.
- Specs are **not** written here. The spec set already lives in `docs/`: SRS `docs/requirements/`, SDS `docs/design/` (contract `src/main/resources/openapi/openapi.yaml`), STP/STD `docs/testing/`, RTM `docs/requirements/16-traceability-matrix.md`. Tickets link to those sections instead of copying them.
- One file per ticket: `.scratch/<effort-slug>/issues/<NN>-<slug>.md`, numbered from `01`, never a combined tickets file. For R1, `NN` equals the PHS number (`PHS-07` → `07-…`).
- Each ticket lists scope, requirement IDs, test IDs, dependencies (`Blocked by: NN, NN`) and acceptance criteria.
- Triage state is a `Status:` line near the top (see `triage-labels.md`). Delivery state, when it matters, goes on a `Delivery:` line (`open`, `in-review`, `done`).
- Comments and history are appended at the bottom under `## Comments`.

Consult the [decision baseline](../requirements/backend-decisions.md) and the ticket’s Approved scope before implementation. Eligibility for agent work and the order in Blocked by are separate. Marking a ticket ready does not complete or waive its dependencies.

## Current state

PHS-01..PHS-33 are published here. PHS-01, PHS-02 and PHS-03 are `done`. Don't recreate or renumber tickets.

## When a skill says "publish to the issue tracker"

Create a new file under `.scratch/<effort-slug>/issues/` (creating the directory if needed).

## When a skill says "fetch the relevant ticket"

Read the file at the referenced path. The user will normally pass the path or the ticket number (`PHS-NN`).

## Wayfinding operations

Used by `/wayfinder`. The **map** is a file with one **child** file per ticket.

- **Map**: `.scratch/<effort>/map.md` (the Notes / Decisions-so-far / Fog body).
- **Child ticket**: `.scratch/<effort>/issues/NN-<slug>.md`, with the question in the body. A `Type:` line records the ticket type (`research`/`prototype`/`grilling`/`task`); a `Status:` line records `claimed`/`resolved`.
- **Blocking**: a `Blocked by: NN, NN` line near the top. A ticket is unblocked when every file it lists is `resolved`.
- **Frontier**: scan `.scratch/<effort>/issues/` for files that are open, unblocked and unclaimed; first by number wins.
- **Claim**: set `Status: claimed` and save before any work.
- **Resolve**: append the answer under an `## Answer` heading, set `Status: resolved`, then append a context pointer (gist + link) to the map's Decisions-so-far in `map.md`.
