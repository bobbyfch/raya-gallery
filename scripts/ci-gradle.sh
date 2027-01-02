#!/usr/bin/env bash
# Run one Gradle task; on failure surface the first error lines as workflow
# annotations so the cause is visible without opening the full log.
set +e
./gradlew "$@" --stacktrace > /tmp/raya-gradle.log 2>&1
code=$?
tail -80 /tmp/raya-gradle.log
if [ "$code" -ne 0 ]; then
  for report in app/build/reports/lint-results*.txt; do
    [ -f "$report" ] && head -160 "$report"
  done
  grep -m 25 -E '^e: |error:|FAILED|Could not|What went wrong|Execution failed|Unresolved reference|: Error:' /tmp/raya-gradle.log app/build/reports/lint-results*.txt 2>/dev/null |
    while IFS= read -r line; do echo "::error::${line}"; done
fi
exit "$code"
