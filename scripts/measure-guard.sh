#!/usr/bin/env bash
# Measures whether a race test finds a missing guard: takes the guard, such as a lock, out in a copy of this checkout,
# runs the test 20 times there, and prints in how many runs it failed. Exits 0 when at least 19 did.
# Usage: measure-guard.sh <TestClass#method> <file with the guard> <sed expression that takes it out>
#   measure-guard.sh 'GoOnWithoutAnesthesiaConsentTest#only_the_first_of_several_decisions_made_at_once_counts' \
#     src/main/java/vn/phsms/visits/service/VisitService.java \
#     '/NamedVisit goOnWithoutAnesthesiaConsent/,/^    }/ s/lockAtClinicOf(/getAtClinicOf(/'
# The copy has the changes that are not committed yet, but no file that Git ignores, such as .env. Each run has a copy
# and a log of its own, so several guards can be measured at once.
set -euo pipefail
cd "$(dirname "$0")/.."

if (($# != 3)); then
  sed -n '2,9s/^# \{0,1\}//p' "$0" >&2
  exit 2
fi
test=$1 guarded=$2 expression=$3
runs=20 enough=19

test_file=$(git ls-files -co --exclude-standard -- "src/test/**/${test%%#*}.java")
if [[ $test != *'#'* || ! -f $test_file ]]; then
  echo "No test $test: name one method of one test class, as TestClass#method." >&2
  exit 2
fi
if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running, and the test needs it. Start Docker Desktop, then measure again." >&2
  exit 3
fi

copy=$(mktemp -d)
trap 'rm -rf "$copy"' EXIT
# A file that was deleted but not committed is still listed, so only those that exist are copied.
git ls-files -coz --exclude-standard | while IFS= read -r -d '' file; do
  if [[ -e $file ]]; then printf '%s\0' "$file"; fi
done | tar --null -T - -cf - | tar -xf - -C "$copy"

sed -i "$expression" "$copy/$guarded"
echo "Without the guard:"
if diff "$guarded" "$copy/$guarded"; then
  echo "The sed expression changed nothing in $guarded." >&2
  exit 2
fi
# Every run counts here, so none stops the others.
sed -i -E "s/@RepeatedTest\(.*\)/@RepeatedTest($runs)/" "$copy/$test_file"

log=target/measure-guard-${test##*#}.log
mkdir -p target
(cd "$copy" && ./mvnw -B test "-Dtest=$test" -Djacoco.skip=true -Dsurefire.forkCount=1 \
  -DargLine=-XX:TieredStopAtLevel=1) >"$log" 2>&1 || true

read -r ran failed < <(awk -F'[:,]' '/Tests run:.*Time elapsed/ { print $2 + 0, $4 + $6; found = 1; exit }
  END { if (!found) print 0, 0 }' "$log")
if ((ran != runs)) || grep -q 'Failed to load ApplicationContext' "$log"; then
  echo "The test did not run $runs times, so nothing was measured. See $log." >&2
  grep -m 5 '^\[ERROR\]' "$log" >&2 || true
  exit 3
fi
# Why the first run failed: the race, or something else that broke without the guard.
awk '/^\[ERROR\] (Failures|Errors): *$/ { reason = 1; next } reason && NF && n++ < 6' "$log" | cut -c1-200
echo "Failed in $failed of $runs runs without the guard. Full output: $log"
((failed >= enough))
