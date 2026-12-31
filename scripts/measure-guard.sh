#!/usr/bin/env bash
# Measures whether a test finds a missing guard, such as a lock or a condition that keeps requests refused. In one copy of
# this checkout it runs the test as it is, which must pass, and in another it takes the guard out. There a race test, one
# with @RepeatedTest, runs 20 times and must fail in at least 14. Any other test runs once and must fail. Exits 0 then.
# Usage: measure-guard.sh <TestClass#method> (<file> <sed expression that takes the guard out of it>)...
#   measure-guard.sh 'GoOnWithoutAnesthesiaConsentTest#only_the_first_of_several_decisions_made_at_once_counts' \
#     src/main/java/vn/phsms/visits/service/VisitService.java \
#     '/NamedVisit goOnWithoutAnesthesiaConsent/,/^    }/ s/lockAtClinicOf(/getAtClinicOf(/'
# Take out the call the change adds: each expression may change one line. A second one makes up for what no longer
# compiles without it:
#   measure-guard.sh 'BillHealthCertificateTest#health_certificates_issued_while_visits_are_completed_are_on_their_invoices_or_refused' \
#     src/main/java/vn/phsms/visits/service/HealthCertificateService.java '/HealthCertificate issue(/,/^    }/ s/lockAtClinicOf(/getAtClinicOf(/' \
#     src/main/java/vn/phsms/visits/service/VisitService.java 's/private Visit getAtClinicOf/Visit getAtClinicOf/'
# A test that is no race, of what stays refused:
#   measure-guard.sh 'AnswerHealthChecksTest#health_checks_are_not_open_on_the_port_of_the_api' \
#     src/main/java/vn/phsms/auth/config/SecurityConfiguration.java 's/EndpointRequest.to(HealthEndpoint.class)/request -> true/'
# The copies have the changes that are not committed yet, but no file that Git ignores, such as .env. Each call has
# copies and logs of its own, so the guards of several tests can be measured at once.
set -euo pipefail
cd "$(dirname "$0")/.."

if (($# < 3 || $# % 2 == 0)); then
  awk 'NR > 1 { if (!/^#/) exit; sub(/^# ?/, ""); print }' "$0" >&2
  exit 2
fi
test=$1
shift

test_file=$(git ls-files -co --exclude-standard -- "src/test/**/${test%%#*}.java")
if [[ $test != *'#'* || ! -f $test_file ]]; then
  echo "No test $test: name one method of one test class, as TestClass#method." >&2
  exit 2
fi
if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running, and the test needs it. Start Docker Desktop, then measure again." >&2
  exit 3
fi

# A race is lost only now and then, so its test runs many times. Any other test fails each time or never.
race=false
if awk -v method="${test##*#}" '
  /@RepeatedTest/ { repeated = 1 }
  $0 ~ "void " method "\\(" { found = 1; exit }
  /^    }/ { repeated = 0 }
  END { exit !(found && repeated) }
' "$test_file"; then
  race=true
fi
runs=20 enough=14 counted=runs

copies=$(mktemp -d)
trap 'rm -rf "$copies"' EXIT
for copy in with without; do
  mkdir "$copies/$copy"
  # A file that was deleted but not committed is still listed, so only those that exist are copied.
  git ls-files -coz --exclude-standard | while IFS= read -r -d '' file; do
    if [[ -e $file ]]; then printf '%s\0' "$file"; fi
  done | tar --null -T - -cf - | tar -xf - -C "$copies/$copy"
done

echo "Without the guard:"
while (($#)); do
  guarded=$1 expression=$2
  shift 2
  cp "$copies/without/$guarded" "$copies/before"
  sed -i "$expression" "$copies/without/$guarded"
  if diff "$copies/before" "$copies/without/$guarded" >"$copies/diff"; then
    echo "The sed expression changed nothing in $guarded: $expression" >&2
    exit 2
  fi
  cat "$copies/diff"
  changed=$(awk '/^</ { old++ } /^>/ { new++ } END { print (old > new ? old : new) }' "$copies/diff")
  # An expression that fitted one line fits another one too once a method like it is added to the file.
  if ((changed > 1)); then
    echo "The sed expression changed $changed lines of $guarded, and each may change one: $expression" >&2
    echo "Limit it to the method that calls the guard, as the first example of the usage does." >&2
    exit 2
  fi
done
if [[ $race == true ]]; then
  # Every run counts here, so none stops the others.
  sed -i -E "s/@RepeatedTest\(.*\)/@RepeatedTest($runs)/" "$copies/without/$test_file"
fi

log_with=target/measure-guard-${test##*#}-with-guard.log
log_without=target/measure-guard-${test##*#}.log
mkdir -p target

# Runs the test in one of the copies. Whether it failed is read from the log.
run_test() {
  (cd "$copies/$1" && ./mvnw -B test "-Dtest=$test" -Djacoco.skip=true -Dsurefire.forkCount=1 \
    -DargLine=-XX:TieredStopAtLevel=1) >"$2" 2>&1 </dev/null || true
}

# Prints how many runs a log reports, and in how many of them the test failed.
count_runs() {
  if grep -q 'Failed to load ApplicationContext' "$1"; then
    echo 0 0
    return
  fi
  awk -F'[:,]' '/Tests run:.*Time elapsed/ { print $2 + 0, $4 + $6; found = 1; exit }
    END { if (!found) print 0, 0 }' "$1"
}

# Why the first run failed.
print_reason() {
  awk '/^\[ERROR\] (Failures|Errors): *$/ { reason = 1; next } reason && /^\[INFO\]/ { exit }
    reason && NF && n++ < 6' "$1" | cut -c1-200
}

run_test with "$log_with" &
run_test without "$log_without"
wait

# A test that fails with the guard too, such as one with a wrong assertion, would seem to find every missing guard.
read -r ran failed < <(count_runs "$log_with")
if ((ran == 0)); then
  echo "The test did not run with the guard, so nothing was measured. See $log_with." >&2
  grep -m 5 '^\[ERROR\]' "$log_with" >&2 || true
  exit 3
fi
if ((failed > 0)); then
  print_reason "$log_with" >&2
  echo "The test fails with the guard in place, so nothing was measured. See $log_with." >&2
  exit 3
fi

read -r ran failed < <(count_runs "$log_without")
if [[ $race == false ]]; then
  # A parameterized test counts each of its cases, and those the guard has nothing to do with still pass.
  runs=$ran enough=1 counted=cases
fi
if ((ran == 0 || ran != runs)); then
  echo "The test did not run as often as it should without the guard, so nothing was measured. See $log_without." >&2
  grep -m 5 '^\[ERROR\]' "$log_without" >&2 || true
  exit 3
fi
# The race, or something else that broke without the guard.
print_reason "$log_without"
echo "Failed in $failed of $runs $counted without the guard, and in none with it. Full output: $log_without"
if ((failed < enough)) && [[ $race == false ]]; then
  echo "Not enough: the test passes without the guard too, so it does not notice when the guard is lost." >&2
  exit 1
fi
if ((failed < enough)); then
  echo "Not enough: at least $enough must fail. If the result shows only after a listener ran, race the change against" \
    "itself; otherwise race more records at once." >&2
  exit 1
fi
