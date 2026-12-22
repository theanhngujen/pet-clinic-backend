# Issue tracker: GitHub

Issues and specs for this repo live as GitHub issues. Use the `gh` CLI for all operations.

## Conventions

- **Create an issue**: `gh issue create --title "..." --body "..."`. Use a heredoc for multi-line bodies.
- **Read an issue**: `gh issue view <number> --json number,title,body,labels,comments`.
- **List issues**: `gh issue list --state open --json number,title,body,labels,comments --jq '[.[] | {number, title, body, labels: [.labels[].name], comments: [.comments[].body]}]'` with appropriate `--label` and `--state` filters.
- **Make an issue a sub-issue of a parent**: `gh issue create --parent <parent> ...`, or `gh issue edit <parent> --add-sub-issue <child>` afterwards (`gh` 2.94+). Older `gh`: `gh api --method POST repos/<owner>/<repo>/issues/<parent>/sub_issues -F sub_issue_id=<child-db-id>` (database id, as in **Blocking** below). Without sub-issues, put `Part of #<parent>` at the top of the child body.
- **Comment on an issue**: `gh issue comment <number> --body "..."`
- **Apply / remove labels**: `gh issue edit <number> --add-label "..."` / `--remove-label "..."`
- **Close**: `gh issue close <number> --comment "..."`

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

## When a skill says "fetch the relevant ticket"

1. Read it with `gh issue view <n> --json number,title,body,labels,comments,state,closedByPullRequestsReferences`. When it is closed, name the pull request that closed it and stop before any work.
2. List its open blockers: `gh api repos/<owner>/<repo>/issues/<n>/dependencies/blocked_by --jq '.[] | select(.state == "open") | "#\(.number) \(.title)"'`. The ticket builds on what they add.
3. Find open tickets with work that is not on `main` yet, on local and remote branches:

   ```bash
   git fetch origin
   # Squash merging leaves the commits of a merged branch off main, so its head is left out too.
   merged=$(gh pr list --state merged --limit 1000 --json headRefOid --jq '.[].headRefOid')
   for n in $(gh issue list --state open --limit 200 --json number --jq '.[].number'); do
     git log --ignore-missing --branches --remotes --not origin/main $merged -E --grep="#$n([^0-9]|\$)" --format="#$n %h %D %s"
   done
   ```

   When this ticket is among them, ask the user whether to continue that branch before any work. For another one, compare `git diff --name-only origin/main...<branch>` with the files this ticket will change, and name the branch and the shared files with the trace of step 7, so the user can choose which lands first.
4. List the open tickets it blocks: `gh api repos/<owner>/<repo>/issues/<n>/dependencies/blocking --jq '.[] | select(.state == "open") | "#\(.number) \(.title)"'`. They build on what this ticket adds: read their acceptance criteria and note each field or endpoint of this ticket they will read. A need this ticket's design leaves out goes to that ticket's criteria, as **When the work leaves something for another open ticket** says.
5. Trace every acceptance criterion to the endpoint that shows it, built by this ticket or a closed one, for the role that performs it. A criterion that names several states or roles is traced for each of them. Trace the same way each Domain rule of the parent spec that names a record this ticket creates or changes, including what a later correction of that record does to it. When two criteria divide a group between them, such as Customers who get a push notification and Customers whom staff phone, trace those who are in neither, including those who change sides later.
6. List each value the ticket leaves open, such as whose records a list shows, how many days "near" is and at what time a job runs, with your choice and its reason. Ask the user first only when no convention or decision settles it.
7. Post the trace to the user before the first file edit, together with the choices of step 6, the open blockers, the unmerged work of step 3 and the needs of the tickets it blocks. It has one row per criterion:

   | Criterion | Endpoint | Role | Missing |
   |---|---|---|---|
   | A CheckedIn Appointment blocks its Pet's Time Slot | `POST /api/v1/customers/me/appointments` | Customer | nothing reaches CheckedIn before #19 |

## When the work leaves something for another open ticket

Add it to that ticket's acceptance criteria before opening the pull request, naming the endpoint or field it builds on.

## Wayfinding operations

Used by `/wayfinder`. The **map** is a single issue with **child** issues as tickets.

- **Map**: a single issue labelled `wayfinder:map`, holding the Notes / Decisions-so-far / Fog body. `gh issue create --label wayfinder:map`.
- **Child ticket**: an issue linked to the map as a GitHub sub-issue (see **Make an issue a sub-issue of a parent**). Where sub-issues aren't enabled, add the child to a task list in the map body and put `Part of #<map>` at the top of the child body. Labels: `wayfinder:<type>` (`research`/`prototype`/`grilling`/`task`). Once claimed, the ticket is assigned to the driving dev.
- **Blocking**: GitHub's **native issue dependencies**, the canonical, UI-visible representation. Add an edge with `gh api --method POST repos/<owner>/<repo>/issues/<child>/dependencies/blocked_by -F issue_id=<blocker-db-id>`, where `<blocker-db-id>` is the blocker's numeric **database id** (`gh api repos/<owner>/<repo>/issues/<n> --jq .id`, _not_ the `#number` or `node_id`). GitHub reports `issue_dependencies_summary.blocked_by` (open blockers only, the live gate). Where dependencies aren't available, fall back to a `Blocked by: #<n>, #<n>` line at the top of the child body. A ticket is unblocked when every blocker is closed.
- **Frontier query**: list the map's open children (`gh issue list --state open`, scoped to the map's sub-issues / task list), drop any with an open blocker (`issue_dependencies_summary.blocked_by > 0`, or an open issue in the `Blocked by` line) or an assignee; first in map order wins.
- **Claim**: `gh issue edit <n> --add-assignee @me`, the session's first write.
- **Resolve**: `gh issue comment <n> --body "<answer>"`, then `gh issue close <n>`, then append a context pointer (gist + link) to the map's Decisions-so-far.
