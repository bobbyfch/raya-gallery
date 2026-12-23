#!/usr/bin/env bash
set -euo pipefail
# Public listing: one newest release per channel, while keeping Git tags and
# old release records/APKs as owner-only drafts. Never act before publication.
CHANNEL="$1"
KEEP="$2"
case "$CHANNEL" in
  rc) PATTERN='^v[0-9]+\.[0-9]+\.[0-9]+-rc\.[1-9][0-9]*$';;
  stable) PATTERN='^v[0-9]+\.[0-9]+\.[0-9]+$';;
  *) exit 2;;
esac
[[ "$KEEP" =~ $PATTERN ]]
# Verify the keeper is public, then only hide older versions (never newer).
VISIBLE=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[] | select(.draft == false) | .tag_name')
grep -Fxq "$KEEP" <<< "$VISIBLE"
while IFS= read -r tag; do
  [[ "$tag" =~ $PATTERN && "$tag" != "$KEEP" ]] || continue
  [[ "$(printf '%s\n%s\n' "$tag" "$KEEP" | sort -V | tail -1)" == "$KEEP" ]] || continue
  ID=$(gh api "repos/$GITHUB_REPOSITORY/releases/tags/$tag" --jq '.id')
  [[ "$ID" =~ ^[0-9]+$ ]] || { echo "::error::Cannot resolve $tag."; exit 1; }
  [[ "$(gh api --method PATCH "repos/$GITHUB_REPOSITORY/releases/$ID" -F draft=true -f make_latest=false --jq '.draft')" == true ]] || { echo "::error::Unable to hide $tag."; exit 1; }
  DRAFT=$(gh api "repos/$GITHUB_REPOSITORY/releases/$ID" --jq '.draft')
  [[ "$DRAFT" == true ]] || { echo "::error::Unable to hide $tag."; exit 1; }
done <<< "$VISIBLE"
