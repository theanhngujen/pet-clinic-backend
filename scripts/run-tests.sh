#!/usr/bin/env bash
# Runs tests and prints only what failed and the totals; the whole Maven output goes to target/run-tests.log.
# Usage: run-tests.sh                               every check, as CI runs them (mvnw verify)
#        run-tests.sh CreatePetTest,EditPetTest     these test classes; Class#method and Remind*Test work too
set -uo pipefail
cd "$(dirname "$0")/.."

log=target/run-tests.log
mkdir -p target
if (($#)); then
  goal=(test "-Dtest=$(IFS=,; echo "$*")")
else
  goal=(verify)
fi

./mvnw -B "${goal[@]}" >"$log" 2>&1
status=$?

awk '
  /^\[INFO\] Results:/ { results = 1; next }
  results && /Tests run:/ { results = 0; print; next }
  results { if ($0 !~ /^\[(INFO|ERROR)\] *$/) print; next }
  /<<< (FAILURE|ERROR)!/ || /^\[ERROR\] *$/ { next }
  /^\[ERROR\] (To see the full|Re-run Maven|For more information|See |-> \[Help|\[Help)/ { next }
  /^\[ERROR\]|PMD Failure|BUILD (SUCCESS|FAILURE)|Total time/ { if (!seen[$0]++) print }
' "$log" | cut -c1-300
echo "Full output: $log"
exit $status
