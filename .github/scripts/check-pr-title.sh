#!/usr/bin/env bash
# Fails when the title of a pull request, which becomes its commit on main, is not in the format of CONTRIBUTING.md
# (Commit messages), or when its scope is a module that has less than a third of the changed module files.
# Usage: check-pr-title.sh <title> <base commit> [<head commit>]
set -euo pipefail

title=$1
base=$2
head=${3:-HEAD}
modules=src/main/java/vn/phsms

fail() {
  echo "$1" >&2
  echo "See CONTRIBUTING.md, Commit messages. The title is: $title" >&2
  exit 1
}

format='^(feat|fix|refactor|perf|test|docs|chore|build|ci)(\(([a-z]+)\))?: ([^ ].*)$'
[[ $title =~ $format ]] || fail "The title is not <type>(<scope>): <summary> with a type CONTRIBUTING.md lists."
scope=${BASH_REMATCH[3]}
summary=${BASH_REMATCH[4]}
((${#summary} <= 72)) || fail "The summary has ${#summary} characters, more than 72."
[[ -n $scope ]] || exit 0

[[ $scope != shared && -n $(git ls-tree -d "$head" -- "$modules/$scope") ]] ||
  fail "The scope $scope is not a module."

# The files of each module, without the shared one, which every module changes.
changed=$(git diff --name-only --no-renames "$base" "$head" -- "$modules" |
  awk -F/ '$6 != "shared" && NF > 6 { print $6 }')
[[ -n $changed ]] || exit 0
all=$(wc -l <<<"$changed")
own=$(grep -cx "$scope" <<<"$changed" || true)
((own * 3 >= all)) ||
  fail "Only $own of the $all changed module files are in $scope: leave the scope out of a cross-cutting change."
