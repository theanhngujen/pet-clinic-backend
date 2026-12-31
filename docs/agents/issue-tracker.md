# Issue tracker: GitHub

Issues and specs for this repo live as GitHub issues. Use the `gh` CLI for all operations.

## Conventions

- **Create an issue**: `gh issue create --title "..." --body "..."`. Use a heredoc for multi-line bodies.
- **Read an issue**: `gh issue view <number> --json number,title,body,labels,comments`.
- **List issues**: `gh issue list --state open --json number,title,body,labels,comments --jq '[.[] | {number, title, body, labels: [.labels[].name], comments: [.comments[].body]}]'` with appropriate `--label` and `--state` filters.
- **Make an issue a sub-issue of a parent**: `gh issue create --parent <parent> ...`, or `gh issue edit <parent> --add-sub-issue <child>` afterwards (`gh` 2.94+). Older `gh`: `gh api --method POST repos/<owner>/<repo>/issues/<parent>/sub_issues -F sub_issue_id=<child-db-id>` (database id, as in **Blocking**). Without sub-issues, put `Part of #<parent>` at the top of the child body.
- **Blocking**: GitHub's **native issue dependencies**, the canonical, UI-visible representation. Add an edge with `gh api --method POST repos/<owner>/<repo>/issues/<child>/dependencies/blocked_by -F issue_id=<blocker-db-id>`, where `<blocker-db-id>` is the blocker's numeric **database id** (`gh api repos/<owner>/<repo>/issues/<n> --jq .id`, _not_ the `#number` or `node_id`). GitHub reports `issue_dependencies_summary.blocked_by` (open blockers only, the live gate). Where dependencies aren't available, fall back to a `Blocked by: #<n>, #<n>` line at the top of the child body. A ticket is unblocked when every blocker is closed.

Infer the repo from `git remote -v`; `gh` does this automatically when run inside a clone.

## Pull requests as a triage surface

**PRs as a request surface: no.** _(Set to `yes` if this repo treats external PRs as feature requests; `/triage` reads this flag.)_

When set to `yes`, PRs run through the same labels and states as issues, using the `gh pr` equivalents:

- **Read a PR**: `gh pr view <number> --comments` and `gh pr diff <number>` for the diff.
- **List external PRs for triage**: `gh api --paginate 'repos/{owner}/{repo}/pulls?state=open' --jq '.[] | select(.author_association | IN("OWNER","MEMBER","COLLABORATOR") | not) | {number, title, author: .user.login, author_association, labels: [.labels[].name]}'`.
- **Comment / label / close**: `gh pr comment`, `gh pr edit --add-label`/`--remove-label`, `gh pr close`.

GitHub shares one number space across issues and PRs, so a bare `#42` may be either: resolve with `gh pr view 42` and fall back to `gh issue view 42`.

## When a skill says "publish to the issue tracker"

Create a GitHub issue.

Before showing the tickets of a spec to the user, match each user story and each bullet of its Implementation Decisions to the ticket that delivers it. List those without a ticket beside the draft, for the user to add or leave out.

## When a skill says "fetch the relevant ticket"

1. Run `scripts/ticket-status.sh <n>` (Git Bash). It prints the ticket, its open blockers, whether this branch is merged already or behind `main`, the work of open tickets that is not on `main` yet, the acceptance criteria of the open tickets it blocks, and the Domain rules of its parent spec.
2. When the ticket is closed, name the pull request that closed it and stop before any work. When the number is a pull request, the script prints its state, the issues it closes and the open issues labelled `ready-for-agent` instead: ask the user which ticket is meant, and start again from step 1 with that one.
3. When this ticket has unmerged work, ask the user whether to continue that branch before any work. For another ticket with such work, compare `git diff --name-only origin/main...<branch>` with the files this ticket will change, and name the branch and the shared files with the trace of step 7, so the user can choose which lands first.
4. In the criteria of the tickets it blocks, note each field or endpoint of this ticket they will read. A need this ticket's design leaves out goes to that ticket's criteria, as **When the work leaves something for another ticket** says.
5. Trace every acceptance criterion to the endpoint that shows it, built by this ticket or a closed one, for the role that performs it. Search `docs/endpoint-access.txt` for the paths of the ticket to see the roles each endpoint lets in, and `src/main/resources/openapi/endpoint-refusals.txt` for the codes it refuses with: both are too long to read whole. A criterion that names several states or roles is traced for each of them. Trace the same way each Domain rule of the parent spec that names a record this ticket creates or changes, including what a later correction of that record does to it, and what happens when another endpoint wrote the record first. When two criteria divide a group between them, such as Customers who get a push notification and Customers whom staff phone, trace those who are in neither, including those who change sides later.
6. List each value the ticket leaves open, such as whose records a list shows, which refusal a request gets when two apply, how many days "near" is and at what time a job runs, with your choice and its reason. Ask the user first only when no convention or decision settles it.
7. Post the trace to the user before the first file edit, together with the choices of step 6, the open blockers, the unmerged work of step 3 and the needs of the tickets it blocks. It has one row per criterion and one per Domain rule that step 5 traces:

   | Criterion | Endpoint | Role | Missing |
   |---|---|---|---|
   | A CheckedIn Appointment blocks its Pet's Time Slot | `POST /api/v1/customers/me/appointments` | Customer | nothing reaches CheckedIn before #19 |

## Before opening the pull request

1. Call the Skill tool with `mattpocock-skills:code-review` against `origin/main`, however the ticket was started, and fix what it finds. Give the Spec review the trace you posted, with the choices of step 6: where the code departs from one is a finding.
2. Run `verify`.
3. Name in the pull request each finding left unfixed, with the reason.

## When the work leaves something for another ticket

Settle it before opening the pull request:

- An open ticket covers it: add it to that ticket's acceptance criteria, naming the endpoint or field it builds on. Write the criterion as the scenario that must hold, with its order of events when it is a race. A fix you have in mind follows it as "Possible fix, not proven".
- No open ticket covers it, and the spec or this ticket asks for it: create a sub-issue of the spec labelled `needs-triage`, and name its number in the pull request where the gap is described.

## Wayfinding operations

When a `/wayfinder` map or one of its child tickets is read or written, follow `docs/agents/wayfinding.md`.
