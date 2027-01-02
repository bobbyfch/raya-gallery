#!/usr/bin/env bash
# Regression test for the tag/CI race in scripts/release.sh prepare:
# a tag pushed together with main must wait for CI of the exact commit
# instead of failing the release while CI is still running.
set -euo pipefail
cd "$(dirname "$0")/.."

tmp=$(mktemp -d)
trap 'rm -rf "$tmp"; rm -f notes.md' EXIT
mkdir -p "$tmp/bin"

cat > "$tmp/bin/gh" <<'FAKE'
#!/usr/bin/env bash
set -euo pipefail
# Only `gh api <endpoint> [--jq ...]` is used by release.sh prepare.
endpoint=$2
case "$endpoint" in
  */git/ref/heads/main)
    echo "$FAKE_SHA"
    ;;
  */git/matching-refs/tags/*)
    echo '[]'
    ;;
  */actions/workflows/ci.yml/runs*)
    count=0
    [[ -f $FAKE_COUNTER ]] && count=$(cat "$FAKE_COUNTER")
    count=$((count + 1))
    echo "$count" > "$FAKE_COUNTER"
    # FAKE_SEQUENCE is a comma list of run states, last one repeats.
    IFS=',' read -ra states <<< "$FAKE_SEQUENCE"
    idx=$((count - 1))
    ((idx >= ${#states[@]})) && idx=$((${#states[@]} - 1))
    case "${states[$idx]}" in
      none) echo '{"workflow_runs":[]}' ;;
      queued) echo '{"workflow_runs":[{"event":"push","status":"queued","conclusion":null}]}' ;;
      running) echo '{"workflow_runs":[{"event":"push","status":"in_progress","conclusion":null}]}' ;;
      success) echo '{"workflow_runs":[{"event":"push","status":"completed","conclusion":"success"}]}' ;;
      failure) echo '{"workflow_runs":[{"event":"push","status":"completed","conclusion":"failure"}]}' ;;
      *) echo "unknown fake state: ${states[$idx]}" >&2; exit 1 ;;
    esac
    ;;
  *)
    echo "unexpected fake gh endpoint: $endpoint" >&2
    exit 1
    ;;
esac
FAKE
chmod +x "$tmp/bin/gh"

sha=0123456789abcdef0123456789abcdef01234567
run_prepare() {
  local sequence=$1
  rm -f "$tmp/counter" notes.md
  : > "$tmp/github_env"
  PATH="$tmp/bin:$PATH" \
  FAKE_SHA="$sha" \
  FAKE_COUNTER="$tmp/counter" \
  FAKE_SEQUENCE="$sequence" \
  GITHUB_REPOSITORY=bobbyfch/raya-gallery \
  GITHUB_REF=refs/heads/main \
  GITHUB_SHA="$sha" \
  GITHUB_ENV="$tmp/github_env" \
  RAYA_CI_WAIT_ATTEMPTS=12 \
  RAYA_CI_WAIT_SECONDS=0 \
    bash scripts/release.sh prepare
}

expect_pass() {
  run_prepare "$1" || { echo "FAIL: sequence '$1' should pass" >&2; exit 1; }
  grep -q '^APK=RayaGallery-' "$tmp/github_env"
  echo "ok pass: $1"
}

expect_fail() {
  if run_prepare "$1"; then
    echo "FAIL: sequence '$1' should fail" >&2
    exit 1
  fi
  echo "ok fail: $1"
}

expect_pass success
expect_pass queued,running,success
expect_pass none,none,queued,success
expect_pass failure,running,success
expect_fail failure
expect_fail none
expect_fail running

echo "PASS: release CI wait handles the tag/CI race"
