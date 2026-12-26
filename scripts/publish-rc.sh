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
TITLE="Raya Gallery ${BASE#v} RC $NUMBER"
printf '%s' "$NOTES" > update-notes.txt
python3 scripts/make-update-manifest.py --channel rc --tag "$TAG" \
  --title "$TITLE" --notes-file update-notes.txt --apk "$APK"
# Draft first, verify uploaded digest and exact main, then publish.
gh release create "$TAG" --target "$BUILD_SHA" --draft --prerelease --latest=false \
  --title "$TITLE" --notes "$NOTES" "$APK" update.json
SHA=$(sha256sum "$APK" | cut -d' ' -f1)
# GitHub release lists and asset digest can lag the successful upload.
# Retry only absent metadata; a nonempty wrong digest is a hard failure.
RELEASE_ID=""
for attempt in {1..12}; do
  RECORD=$(gh api --paginate "repos/$GITHUB_REPOSITORY/releases?per_page=100" --jq ".[] | select(.tag_name == \"$TAG\") | {id,draft,prerelease,target_commitish,assets:[.assets[] | select(.name == \"$APK\" or .name == \"update.json\") | {name,state,digest}]}")
  if [[ -n "$RECORD" ]]; then
    RELEASE_ID=$(jq -er --arg sha "$BUILD_SHA" '. | select(.draft == true and .prerelease == true and .target_commitish == $sha) | .id' <<< "$RECORD") || {
      echo "::error::Unexpected RC draft metadata."; exit 1;
    }
    [[ "$RELEASE_ID" =~ ^[0-9]+$ ]]
    REMOTE_SHA=$(jq -r --arg apk "$APK" '.assets[] | select(.name == $apk) | .digest // empty' <<< "$RECORD")
    [[ -z "$REMOTE_SHA" || "$REMOTE_SHA" == "sha256:$SHA" ]] || { echo "::error::Uploaded RC digest mismatch."; exit 1; }
    APK_STATE=$(jq -r --arg apk "$APK" '.assets[] | select(.name == $apk) | .state // empty' <<< "$RECORD")
    MANIFEST_STATE=$(jq -r '.assets[] | select(.name == "update.json") | .state // empty' <<< "$RECORD")
    if [[ "$REMOTE_SHA" == "sha256:$SHA" && "$APK_STATE" == uploaded && "$MANIFEST_STATE" == uploaded ]]; then break; fi
  fi
  RELEASE_ID=""
  if (( attempt < 12 )); then sleep 3; fi
done
[[ -n "$RELEASE_ID" ]] || { echo "::error::RC draft digest not available; leave draft unpublished for review."; exit 1; }
HEAD=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/heads/main" --jq '.object.sha')
[[ "$BUILD_SHA" == "$HEAD" ]]
# Publish by exact release ID. A draft can have an untagged temporary web URL.
[[ "$(gh api --method PATCH "repos/$GITHUB_REPOSITORY/releases/$RELEASE_ID" -F draft=false -F prerelease=true -f make_latest=false --jq '.draft')" == false ]]
PUBLISHED=$(gh api "repos/$GITHUB_REPOSITORY/git/ref/tags/$TAG" --jq '.object.sha')
[[ "$PUBLISHED" == "$BUILD_SHA" ]]
# Baru sesudah RC publik penunjuk tetap diarahkan ke sini.
bash scripts/publish-rc-pointer.sh update.json
bash scripts/hide-older-releases.sh rc "$TAG"
