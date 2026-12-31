#!/usr/bin/env bash
# Runs tests and prints only what failed and the totals; the whole Maven output goes to target/run-tests.log.
# Usage: run-tests.sh                               every check, as CI runs them (mvnw verify)
#        run-tests.sh CreatePetTest,EditPetTest     these test classes; Class#method and Remind*Test work too
# Test classes run on formatted code: Spotless wraps long lines and comments first, and the files it changed are named.
# CodeConventionsTest always runs with them: it takes seconds and finds a broken convention while the code is fresh.
set -uo pipefail
cd "$(dirname "$0")/.."

dir=$PWD
if command -v cygpath >/dev/null; then
  dir=$(cygpath -m "$PWD")
fi

# The ids of the Maven and test processes that build this checkout, whoever started them. A test process names its
# checkout only in the options of the JaCoCo agent, or in the checkout property that replaces them below.
builds_of_this_checkout() {
  local list=(ps -eo pid,args)
  if command -v powershell >/dev/null; then
    list=(powershell -NoProfile -Command 'Get-CimInstance Win32_Process -Filter "Name='\''java.exe'\''" |
      ForEach-Object { "$($_.ProcessId) $($_.CommandLine)" }')
  fi
  "${list[@]}" | tr -s '\\' '/' | awk -v dir="$dir" '
    BEGIN { dir = tolower(dir) }
    { line = tolower($0) " " }
    index(line, "multimoduleprojectdirectory=" dir " ") || index(line, "destfile=" dir "/target/") ||
      index(line, "dcheckout=" dir "/target/") { print $1 }
  '
}

# Stopping this script, as an agent stops a background task, leaves Maven running. A second build would replace the
# classes under its tests, and both would report failures that are not there.
running=$(builds_of_this_checkout | xargs)
if [[ -n $running ]]; then
  echo "This checkout is being built already, by the processes $running. Wait for them to end, or stop them." >&2
  exit 2
fi

# Every test but these two classes starts PostgreSQL and MinIO in Docker.
needs_docker=true
if (($#)); then
  needs_docker=false
  for class in $(IFS=,; echo "$*" | tr ',' ' '); do
    case ${class%%#*} in
      CodeConventionsTest | ModularityTest) ;;
      *) needs_docker=true ;;
    esac
  done
fi
if [[ $needs_docker == true ]] && ! docker info >/dev/null 2>&1; then
  echo "Docker is not running, and these tests need it. Start Docker Desktop, then run them again." >&2
  exit 3
fi

# Maven copies migrations but never removes the copy of one that was renamed or belongs to another branch. Flyway would
# then find a version twice, or one that is not in this checkout.
for compiled in target/classes/db/migration/*.sql; do
  if [[ -e $compiled && ! -e src/main/resources/db/migration/${compiled##*/} ]]; then
    rm "$compiled"
  fi
done

log=target/run-tests.log
started=target/run-tests.started
mkdir -p target
touch "$started"
if (($#)); then
  tests=$(IFS=,; echo "$*")
  [[ ,$tests, == *,CodeConventionsTest,* ]] || tests+=,CodeConventionsTest
  # Most of the time is the start of the application: compiled lightly and without coverage, it takes less.
  goal=(spotless:apply test "-Dtest=$tests" -Djacoco.skip=true
    "-DargLine=-XX:TieredStopAtLevel=1 \"-Dcheckout=$dir/target/\"")
else
  goal=(verify)
  # On 16 CPUs and 30 GB of memory six test processes take 4 minutes, and the four of pom.xml take 5.
  if (($(nproc 2>/dev/null || echo 1) >= 16)); then
    goal+=(-Dsurefire.forkCount=6)
  fi
fi

./mvnw -B "${goal[@]}" >"$log" 2>&1
status=$?

formatted=$(find src -name '*.java' -newer "$started")
if (($#)) && [[ -n $formatted ]]; then
  echo "Formatted before the tests, so read them again before you edit them:"
  head -n 20 <<<"$formatted"
  count=$(wc -l <<<"$formatted")
  if ((count > 20)); then
    echo "and $((count - 20)) more"
  fi
fi

# When the application does not start, every test of the process fails alike: they are counted, and the root cause, which
# is the last one of the stack trace, is printed once.
awk '
  /^java\.lang\.IllegalStateException: Failed to load ApplicationContext/ { starting = 1; cause = ""; next }
  starting && /^\[/ { starting = 0; if (!known[cause]++) causes = causes cause }
  starting && /^Caused by: / { cause = $0 "\n"; message = 1; next }
  starting && /^[[:space:]]+(at |\.\.\. )/ { message = 0; next }
  starting { if (message && NF) cause = cause "  " $0 "\n"; next }
  /^\[INFO\] Results:/ { results = 1; next }
  results && /ApplicationContext failure threshold|Failed to load ApplicationContext/ { notStarted++; next }
  results && /Tests run:/ {
    if (notStarted) printf "%d tests failed because the application did not start:\n%s", notStarted, causes
    results = 0; print; next
  }
  results { if ($0 !~ /^\[(INFO|ERROR)\] *$/) print; next }
  # A warning fails the build too (-Werror), but Maven names it only in a line of its own before the error.
  /^\[WARNING\] .*\.java:\[[0-9]+,[0-9]+\]/ { warnings = warnings $0 "\n"; next }
  /^\[ERROR\] COMPILATION ERROR/ { print; printf "%s", warnings; warnings = ""; next }
  /^\[ERROR\][[:space:]]+at / || /<<< (FAILURE|ERROR)!/ || /^\[ERROR\] *$/ { next }
  /^\[ERROR\] (To see the full|Re-run Maven|For more information|See |-> \[Help|\[Help)/ { next }
  /^\[ERROR\]|PMD Failure|BUILD (SUCCESS|FAILURE)|Total time/ { if (!seen[$0]++) print }
' "$log" | cut -c1-300
echo "Full output: $log"
exit $status
