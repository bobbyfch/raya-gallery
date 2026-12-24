#!/usr/bin/env bash
# Run one Gradle task; on failure surface the first error lines as workflow
# annotations so the cause is visible without opening the full log.
set +e
./gradlew "$@" --stacktrace > /tmp/raya-gradle.log 2>&1
code=$?
tail -80 /tmp/raya-gradle.log
if [ "$code" -ne 0 ]; then
  grep -m 25 -E '^e: |error:|FAILED|Could not|What went wrong|Execution failed|Unresolved reference' /tmp/raya-gradle.log |
    while IFS= read -r line; do echo "::error::${line}"; done
fi
exit "$code"
