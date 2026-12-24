#!/usr/bin/env bash
# Prints what to know before work on a ticket starts: the ticket, its open blockers, work that is not on main yet, the
# open tickets it blocks with their acceptance criteria, and the Domain rules of its parent spec.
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

gh issue view "$n" --json number,title,state,labels,body,comments,closedByPullRequestsReferences --jq '
  "# #\(.number) \(.title)",
  "State: \(.state). Labels: \([.labels[].name] | join(", ")). Closed by: \([.closedByPullRequestsReferences[].url] | join(", "))",
  "", .body, (.comments[] | "", "## Comment by \(.author.login)", "", .body)'
if [[ $(gh issue view "$n" --json state --jq .state) == CLOSED ]]; then
  exit 0
fi

echo
echo "# Open blockers"
gh api "$issue/dependencies/blocked_by" --jq '.[] | select(.state == "open") | "#\(.number) \(.title)"'

echo
echo "# Commits of open tickets that are not on main"
git fetch --quiet origin
# Squash merging leaves the commits of a merged branch off main, so its head is left out too.
merged=$(gh pr list --state merged --limit 1000 --json headRefOid --jq '.[].headRefOid')
for open in $(gh issue list --state open --limit 200 --json number --jq '.[].number'); do
  # shellcheck disable=SC2086 # one argument for each merged head
  git log --ignore-missing --branches --remotes --not origin/main $merged -E --grep="#$open([^0-9]|\$)" \
    --format="#$open %h %D %s"
done

echo
echo "# Open tickets it blocks"
for blocked in $(gh api "$issue/dependencies/blocking" --jq '.[] | select(.state == "open") | .number'); do
  gh issue view "$blocked" --json number,title --jq '"## #\(.number) \(.title)"'
  gh issue view "$blocked" --json body --jq .body | section "Acceptance criteria"
done

parent=$(gh issue view "$n" --json parent --jq '.parent.number // empty')
if [[ -n $parent ]]; then
  echo
  echo "# From its parent spec #$parent"
  gh issue view "$parent" --json body --jq .body | section "Domain rules"
fi
