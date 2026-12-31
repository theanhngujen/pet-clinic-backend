#!/usr/bin/env bash
# Prints what to know before work on a ticket starts: the ticket, its open blockers, whether this checkout is out of
# date, work that is not on main yet, the open tickets it blocks with their acceptance criteria, and the Domain rules of
# its parent spec. For the number of a pull request it prints the tickets that may be meant instead.
# Usage: ticket-status.sh <issue number>
set -euo pipefail
cd "$(dirname "$0")/.."

n=${1:?Usage: ticket-status.sh <issue number>}
issue="repos/{owner}/{repo}/issues/$n"

# Prints the section with this heading of the Markdown text it reads, down to the next heading of its level or above.
section() {
  awk -v heading="$1" '
    { sub(/\r$/, "") }
    /^#+ / { level = index($0, " ") - 1; if (inside && level <= depth) inside = 0 }
    /^#+ / && tolower(substr($0, level + 2)) == tolower(heading) { inside = 1; depth = level }
    inside
  '
}

# GitHub numbers issues and pull requests together, and `gh issue view` reads both.
read -r state url < <(gh issue view "$n" --json state,url --jq '"\(.state) \(.url)"')
if [[ $url == */pull/* ]]; then
  gh pr view "$n" --json number,title,state,closingIssuesReferences --jq '
    "#\(.number) is a pull request, not a ticket: \(.title)",
    "State: \(.state). Closes: \([.closingIssuesReferences[] | "#\(.number)"] | join(", ") | if . == "" then "no issue" else . end)"'
  echo
  echo "# Open issues labelled ready-for-agent"
  gh issue list --state open --label ready-for-agent --limit 200 --json number,title --jq '.[] | "#\(.number) \(.title)"'
  exit 0
fi

gh issue view "$n" --json number,title,state,labels,body,comments,closedByPullRequestsReferences --jq '
  "# #\(.number) \(.title)",
  "State: \(.state). Labels: \([.labels[].name] | join(", ")). Closed by: \([.closedByPullRequestsReferences[].url] | join(", "))",
  "", .body, (.comments[] | "", "## Comment by \(.author.login)", "", .body)'
if [[ $state == CLOSED ]]; then
  exit 0
fi

echo
echo "# Open blockers"
gh api "$issue/dependencies/blocked_by" --jq '.[] | select(.state == "open") | "\(.html_url) \(.title)"'

git fetch --quiet origin
echo
echo "# This checkout"
branch=$(git branch --show-current)
echo "Branch ${branch:-(none)}, $(git rev-list --count HEAD..origin/main) commits behind origin/main."
if [[ -n $branch && $branch != main ]]; then
  # A new branch may reuse the name of a merged one, so the merged head must be in this branch too.
  gh pr list --state merged --head "$branch" --json number,headRefOid --jq '.[] | "\(.number) \(.headRefOid)"' |
    while read -r pr head; do
      if git merge-base --is-ancestor "$head" HEAD 2>/dev/null; then
        echo "It is merged already, by pull request #$pr. Start the ticket on a new branch from origin/main."
      fi
    done
fi

echo
echo "# Commits of open tickets that are not on main"
# Squash merging leaves the commits of a merged branch off main, so its head is left out too.
merged=$(gh pr list --state merged --limit 1000 --json headRefOid --jq '.[].headRefOid')
for open in $(gh issue list --state open --limit 200 --json number --jq '.[].number'); do
  # shellcheck disable=SC2086 # one argument for each merged head
  git log --ignore-missing --branches --remotes --not origin/main $merged -E --grep="#$open([^0-9]|\$)" \
    --format="#$open %h %D %s"
done

echo
echo "# Open tickets it blocks"
# Blockers, blocked tickets and the parent may be in another repository, where their number means another ticket here.
for blocked in $(gh api "$issue/dependencies/blocking" --jq '.[] | select(.state == "open") | .html_url'); do
  gh issue view "$blocked" --json url,title --jq '"## \(.url) \(.title)"'
  gh issue view "$blocked" --json body --jq .body | section "Acceptance criteria"
done

parent=$(gh issue view "$n" --json parent --jq '.parent.url // empty')
if [[ -n $parent ]]; then
  echo
  echo "# From its parent spec $parent"
  gh issue view "$parent" --json body --jq .body | section "Domain rules"
fi
