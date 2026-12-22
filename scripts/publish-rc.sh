#!/usr/bin/env bash
set -euo pipefail
# Same workflow/counter as Nightly. Never overwrite a numbered release.
APK="${NIGHTLY_NAME}.apk"
TAG="$RC_TAG"
BASE="${TAG%-rc.*}"
NUMBER="${TAG##*.}"
[[ "$TAG" =~ ^v[0-9]+\.[0-9]+\.[0-9]+-rc\.[1-9][0-9]{0,2}$ ]]
HEAD=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/heads/main" --jq '.object.sha')
[[ "$BUILD_SHA" == "$HEAD" ]]
# Existence checks are done against the release API, not by treating errors as absence.
RELEASES=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq '.[].tag_name')
TAG_EXISTS=$(gh api "repos/$GITHUB_REPOSITORY/git/matching-refs/tags/$TAG" --jq ".[] | select(.ref == \"refs/tags/$TAG\") | .ref")
[[ -z "$TAG_EXISTS" ]] || { echo "::error::RC tag already exists."; exit 1; }
if grep -Fxq "$BASE" <<< "$RELEASES" || grep -Fxq "$TAG" <<< "$RELEASES"; then
  echo "::error::Stable or this numbered RC already exists."; exit 1
fi
# RCs are published in sequence, without gaps.
if (( NUMBER > 1 )); then
  PREVIOUS="${BASE}-rc.$((NUMBER-1))"
  grep -Fxq "$PREVIOUS" <<< "$RELEASES" || { echo "::error::Previous RC missing."; exit 1; }
fi
TOOLS="$ANDROID_HOME/build-tools/36.1.0"
signer() { "$TOOLS/apksigner" verify --print-certs "$1" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p' | sort; }
code() { "$TOOLS/aapt2" dump badging "$1" | sed -n "1s/.*versionCode='\([0-9]*\)'.*/\1/p"; }
NEW_CERT=$(signer "$APK"); NEW_CODE=$(code "$APK")
[[ -n "$NEW_CERT" && "$NEW_CODE" =~ ^[0-9]+$ ]]
# RC1 must update the current Nightly without reinstall. Later RCs must also update the prior RC.
for prior in nightly ${PREVIOUS:+"$PREVIOUS"}; do
  grep -Fxq "$prior" <<< "$RELEASES" || { echo "::error::Missing reference release $prior."; exit 1; }
  dir=$(mktemp -d)
  gh release download "$prior" --pattern '*.apk' --dir "$dir"
  for old in "$dir"/*.apk; do
    [[ -f "$old" && "$(signer "$old")" == "$NEW_CERT" ]]
    OLD_CODE=$(code "$old")
    [[ "$OLD_CODE" =~ ^[0-9]+$ ]] && (( NEW_CODE > OLD_CODE ))
  done
  rm -r "$dir"
done
NOTES=$(awk -v tag="## $TAG " 'index($0,tag)==1 {found=1; next} found && /^## /{exit} found {print}' docs/CHANGELOG.md)
[[ -n "$NOTES" ]] || { echo "::error::Add user-facing release notes for $TAG."; exit 1; }
# Draft first, verify uploaded digest and exact main, then publish.
gh release create "$TAG" --target "$BUILD_SHA" --draft --prerelease --latest=false \
  --title "Raya Gallery ${BASE#v} RC $NUMBER" --notes "$NOTES" "$APK"
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
REMOTE_SHA=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq ".[] | select(.tag_name == \"$TAG\") | .assets[] | select(.name == \"$APK\") | .digest")
[[ "$REMOTE_SHA" == "sha256:$SHA" ]]
HEAD=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/heads/main" --jq '.object.sha')
[[ "$BUILD_SHA" == "$HEAD" ]]
gh release edit "$TAG" --draft=false --prerelease --latest=false
PUBLISHED=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/tags/$TAG" --jq '.object.sha')
[[ "$PUBLISHED" == "$BUILD_SHA" ]]
bash scripts/hide-older-releases.sh rc "$TAG"
