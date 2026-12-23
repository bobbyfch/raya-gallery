#!/usr/bin/env bash
set -euo pipefail
# A green benchmark alone is not a visual smoke pass; manual scale runs
# may intentionally skip screenshots. Require an observed success for the
# exact commit, with the synthetic visual-navigation step actually executed.
: "${GITHUB_REPOSITORY:?}" "${BUILD_SHA:?}"
runs=$(gh api --paginate "repos/$GITHUB_REPOSITORY/actions/workflows/gallery-benchmark.yml/runs?head_sha=$BUILD_SHA&status=success&per_page=100" --jq ".workflow_runs[] | select(.head_sha == \"$BUILD_SHA\" and .head_branch == \"main\" and .conclusion == \"success\") | .id")
while IFS= read -r run; do
  [[ "$run" =~ ^[0-9]+$ ]] || continue
  passed=$(gh api --paginate "repos/$GITHUB_REPOSITORY/actions/runs/$run/jobs?per_page=100" --jq ".jobs[] | select(.head_sha == \"$BUILD_SHA\" and .conclusion == \"success\") | .steps[] | select(.name == \"Optional visual navigation and layout smoke\" and .conclusion == \"success\") | .name")
  if [[ -n "$passed" ]]; then
    echo "Visual QA passed for $BUILD_SHA (run $run)."
    exit 0
  fi
done <<< "$runs"
echo "::error::RC requires an executed, successful visual smoke test on the exact main commit."
exit 1
