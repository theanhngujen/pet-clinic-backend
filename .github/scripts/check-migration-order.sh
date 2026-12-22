#!/usr/bin/env bash
# Fails when a Flyway migration added between two commits is not later than every migration of the first one. Flyway
# refuses to start on a database that already ran a later migration, which tests on an empty database never show.
# Usage: check-migration-order.sh <base commit> [<head commit>]
set -euo pipefail
export LC_ALL=C # so that sort and > agree on the order

base=$1
head=${2:-HEAD}
migrations=src/main/resources/db/migration

latest=$(git ls-tree -r --name-only "$base" -- "$migrations" | sed 's|.*/||' | sort | tail -n 1)
added=$(git diff --name-only --no-renames --diff-filter=A "$base" "$head" -- "$migrations" | sed 's|.*/||' | sort)

failed=0
for migration in $added; do
  if [[ ! $migration > $latest ]]; then
    echo "$migration is not later than $latest: give it a later timestamp" >&2
    failed=1
  fi
done
exit $failed
