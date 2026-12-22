#!/usr/bin/env bash
# Runs tests and prints only what failed and the totals; the whole Maven output goes to target/run-tests.log.
# Usage: run-tests.sh                               every check, as CI runs them (mvnw verify)
#        run-tests.sh CreatePetTest,EditPetTest     these test classes; Class#method and Remind*Test work too
set -uo pipefail
cd "$(dirname "$0")/.."

# The ids of the Maven and test processes that build this checkout, whoever started them.
builds_of_this_checkout() {
  local dir=$PWD list=(ps -eo pid,args)
  if command -v powershell >/dev/null; then
    dir=$(cygpath -m "$PWD")
    list=(powershell -NoProfile -Command 'Get-CimInstance Win32_Process -Filter "Name='\''java.exe'\''" |
      ForEach-Object { "$($_.ProcessId) $($_.CommandLine)" }')
  fi
  "${list[@]}" | tr -s '\\' '/' | awk -v dir="$dir" '
    BEGIN { dir = tolower(dir) }
    { line = tolower($0) " " }
    index(line, "multimoduleprojectdirectory=" dir " ") || index(line, "destfile=" dir "/target/") { print $1 }
  '
}

# Stopping this script, as an agent stops a background task, leaves Maven running. A second build would replace the
# classes under its tests, and both would report failures that are not there.
running=$(builds_of_this_checkout | xargs)
if [[ -n $running ]]; then
  echo "This checkout is being built already, by the processes $running. Wait for them to end, or stop them." >&2
  exit 2
fi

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
  /^\[ERROR\][[:space:]]+at / || /<<< (FAILURE|ERROR)!/ || /^\[ERROR\] *$/ { next }
  /^\[ERROR\] (To see the full|Re-run Maven|For more information|See |-> \[Help|\[Help)/ { next }
  /^\[ERROR\]|PMD Failure|BUILD (SUCCESS|FAILURE)|Total time/ { if (!seen[$0]++) print }
' "$log" | cut -c1-300
echo "Full output: $log"
exit $status
