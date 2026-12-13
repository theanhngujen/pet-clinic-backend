# Development workflow

Read the assigned [ticket](issue-tracker.md), requirement and test IDs, [domain documents](domain.md) and the affected OpenAPI operations. Update the API contract before implementation. Work in vertical slices and verify each behavior at its agreed boundary.

| Task | Matt Pocock skill |
|---|---|
| Clarify a requirement or trade-off | grilling |
| Resolve vocabulary or record an ADR | domain-modeling |
| Design module boundaries | codebase-design |
| Investigate an unfamiliar choice or validate it experimentally | research or prototype |
| Implement behavior or diagnose a bug | tdd or diagnosing-bugs |
| Review a diff against the ticket and coding standards | code-review |
| Maintain agent instructions or prepare a requested PR | writing-for-agents or pr |

Conclude with the [definition of done](definition-of-done.md). Use the [release contract](../design/04-api-design.md) to coordinate API changes across repositories.

## Git workflow

### Commit messages

Use Conventional Commits with the subject `type(scope): imperative summary`. Scope is optional. Choose the type that matches the change, such as `feat`, `fix`, `refactor`, `test`, or `docs`. Use the same format for the final squash commit. Reference the PHS ticket in the PR description when applicable.

```text
feat(identity): add sign-in and session refresh
fix(identity): reject expired refresh tokens
docs: document session expiry behavior
```

### Create a branch

Create a short-lived `feature/<feature-name>` branch from `main`. Describe the feature in a few lowercase words separated by hyphens, such as `feature/session-refresh` or `feature/account-recovery`.

The commands use `origin` for the shared remote. In a local-only checkout, skip `fetch`, `push`, and `git merge --ff-only origin/main`. Use `git merge main` to update the feature branch.

```sh
git fetch origin
git switch main
git merge --ff-only origin/main
git switch -c feature/session-refresh
```

### Update the branch and open a PR

With a clean working tree, merge the latest `main` into the feature branch. Resolve any conflicts and run the relevant checks before pushing.

```sh
git switch feature/session-refresh
git fetch origin
git merge origin/main
git push -u origin feature/session-refresh
```

With a remote configured, open a draft PR targeting `main`. Squash merge after approval and the required checks pass. Agents commit, push, and open PRs on request, as described in [Q69](#q69).

### Clean up after a squash merge

Confirm the squash commit is on `main` and that the local and remote feature branches contain only work included in the merge. For a PR, compare their tips with the merged PR's head commit. Then switch back to `main`, update it, and delete the local branch. Squash merge creates a new commit, so Git can reject `git branch -d` even after the PR has merged. Use `-D` only after those checks.

```sh
git fetch origin
git switch main
git merge --ff-only origin/main
git branch -D feature/session-refresh
```

If the hosting service has already deleted the remote branch, skip the first command below. Prune stale remote-tracking refs after deletion.

```sh
git push origin --delete feature/session-refresh
git fetch --prune origin
```

## Approved backend decisions

### Q65

**Behavior-first delivery.** Use Matt Pocock's tdd loop for new business behavior and regression fixes. Select the relevant agreed boundary: domain API, use case, database, published module API, REST or provider adapter. Run one failing test, implement the smallest passing change, then repeat. Review and refactor after the slice. Verify config and docs with checks appropriate to the change.

### Q68

**Git and delivery.** Follow the [Git workflow](#git-workflow). CI runs Maven verify, architecture, coverage, contract lint/diff, database tests, Gitleaks, image build and Trivy. Before the first api-v* tag compare the contract with the PR target, then compare with the released contract. Deploy staging and smoke-test when provisioned. Production requires manual approval.

### Q69

**Agent authority.** Implement the assigned approved ticket autonomously, including in-scope refactors, compatible migrations, tests, review and related docs. Seek approval for requirement/ADR changes, important dependencies, breaking API changes or destructive migrations. Commit, push and open PRs on request. Merge and production deployment require approval. Complete independent work on a blocked ticket and keep its delivery open.
