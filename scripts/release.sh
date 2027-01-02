#!/usr/bin/env bash
set -euo pipefail
repo="repos/$GITHUB_REPOSITORY"
base=$(sed -n 's/^raya\.baseVersion=//p' gradle.properties)
[[ "$base" =~ ^([1-9][0-9]{0,2})\.(0|[1-9][0-9]?)\.(0|[1-9][0-9]?)$ ]]
code=$(( (BASH_REMATCH[1]*10000 + BASH_REMATCH[2]*100 + BASH_REMATCH[3])*1000 + 999 ))
(( code > 10000033 && code <= 2100000000 ))
tag=v$base
version=$base
if [[ $base == 1.0.0 ]]; then version=1.0; fi
apk="RayaGallery-$version.apk"
[[ "$GITHUB_REF" == "refs/tags/$tag" || "$GITHUB_REF" == refs/heads/main ]]
[[ $(gh api "$repo/git/ref/heads/main" --jq .object.sha) == "$GITHUB_SHA" ]]
ref=$(gh api "$repo/git/matching-refs/tags/$tag" | jq -r --arg r "refs/tags/$tag" '.[]|select(.ref==$r)|.object.sha')
[[ -z "$ref" || "$ref" == "$GITHUB_SHA" ]]
if [[ $1 == prepare ]]; then
  # A tag can be pushed in the same breath as main, before CI for that exact
  # commit has finished (or even been created). Wait for CI instead of
  # failing the release on that race; a completed non-success with nothing
  # active still fails after a short grace period for a rerun to appear.
  ci_attempts=${RAYA_CI_WAIT_ATTEMPTS:-80}
  ci_delay=${RAYA_CI_WAIT_SECONDS:-15}
  [[ $ci_attempts =~ ^[1-9][0-9]*$ && $ci_delay =~ ^[0-9]+$ ]]
  ci_ok=0
  for ((attempt = 1; attempt <= ci_attempts; attempt++)); do
    runs=$(gh api "$repo/actions/workflows/ci.yml/runs?branch=main&head_sha=$GITHUB_SHA&per_page=20")
    if jq -e '[.workflow_runs[] | select((.event == "push" or .event == "workflow_dispatch") and .status == "completed" and .conclusion == "success")] | length > 0' <<< "$runs" >/dev/null; then
      ci_ok=1
      break
    fi
    if jq -e '[.workflow_runs[] | select((.event == "push" or .event == "workflow_dispatch") and .status != "completed")] | length > 0' <<< "$runs" >/dev/null; then
      sleep "$ci_delay"
      continue
    fi
    if ((attempt > 8)); then
      break
    fi
    sleep "$ci_delay"
  done
  [[ $ci_ok == 1 ]]
  awk -v tag="## $tag " 'index($0,tag)==1 {found=1;next} found && /^## / {exit} found {print}' docs/CHANGELOG.md > notes.md
  grep -q '[[:alpha:]]' notes.md
  echo "APK=$apk" >> "$GITHUB_ENV"
  exit 0
fi
[[ $1 == publish ]]
tools="$ANDROID_HOME/build-tools/36.1.0"
verify() {
  local badging cert
  cert=$("$tools/apksigner" verify --print-certs "$1" | sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p')
  [[ $cert == bd23b40d82b5cf0add6284d13d9fca3d8810b18e2b67d26e3ab5a89152ff93d9 ]]
  badging=$("$tools/aapt2" dump badging "$1")
  grep -Fq "package: name='com.limaraya.raya' versionCode='$code' versionName='$version'" <<< "$badging"
  grep -Eq "^(minSdkVersion|sdkVersion):'30'" <<< "$badging"
  grep -q "^targetSdkVersion:'37'" <<< "$badging"
  if grep -q 'application-debuggable' <<< "$badging"; then exit 1; fi
}
verify "$apk"
sha256sum -c SHA256SUMS.txt
python3 scripts/release-notes.py "$tag" "$apk" > notes.md
releases=$(gh api --paginate "$repo/releases?per_page=100" | jq -s 'add')
jq -e --arg tag "$tag" --arg name "Raya Gallery $version" \
  'all(.[]; (.tag_name==$tag or .name!=$name) and (.tag_name!=$tag or (.prerelease==false and .name==$name)))' <<< "$releases" >/dev/null
previous=$(jq -r '.[]|select(.draft==false and .prerelease==false)|.tag_name' <<< "$releases")
[[ $(printf '%s\n' "$previous" "$tag" | sort -V | tail -1) == "$tag" ]]
existing=$(jq -c --arg t "$tag" '.[]|select(.tag_name==$t)' <<< "$releases")
if [[ -z $existing ]]; then
  if [[ -z $ref ]]; then
    gh api -X POST "$repo/git/refs" -f ref="refs/tags/$tag" -f sha="$GITHUB_SHA"
  fi
  existing=$(gh api -X POST "$repo/releases" -f tag_name="$tag" -f target_commitish="$GITHUB_SHA" \
    -f name="Raya Gallery $version" -f body="$(cat notes.md)" -F draft=true -F prerelease=false)
else
  [[ -n $ref ]]
fi
[[ $(gh api "$repo/git/ref/tags/$tag" --jq .object.sha) == "$GITHUB_SHA" ]]
mkdir -p public
if [[ $(jq -r .draft <<< "$existing") == true ]]; then
  id=$(jq -er --arg sha "$GITHUB_SHA" --arg t "$tag" --arg notes "$(cat notes.md)" \
    'select(.target_commitish==$sha and .tag_name==$t and .body==$notes and .prerelease==false)|.id' <<< "$existing")
  [[ $id =~ ^[0-9]+$ ]]
  for f in "$apk" SHA256SUMS.txt; do
    if ! jq -e --arg f "$f" 'any(.assets[];.name==$f)' <<< "$existing" >/dev/null; then
      gh api -X POST "https://uploads.github.com/$repo/releases/$id/assets?name=$f" \
        -H 'Content-Type: application/octet-stream' --input "$f" --silent
    fi
  done
  for attempt in {1..12}; do
    record=$(gh api "$repo/releases/$id")
    if jq -e '(.assets|length)==2 and all(.assets[];.digest!=null and .state=="uploaded")' <<< "$record" >/dev/null; then break; fi
    sleep 3
  done
  jq -e '.draft==true and .prerelease==false and (.assets|length)==2' <<< "$record" >/dev/null
  for f in "$apk" SHA256SUMS.txt; do
    digest=$(sha256sum "$f" | cut -d' ' -f1)
    jq -e --arg f "$f" --arg hash "sha256:$digest" \
      'any(.assets[];.name==$f and .digest==$hash and .state=="uploaded")' <<< "$record" >/dev/null
  done
  [[ $(gh api "$repo/git/ref/heads/main" --jq .object.sha) == "$GITHUB_SHA" ]]
  [[ $(gh api "$repo/git/ref/tags/$tag" --jq .object.sha) == "$GITHUB_SHA" ]]
  gh api -X PATCH "$repo/releases/$id" -F draft=false -F prerelease=false -f make_latest=true --jq .html_url
fi
cd public
for f in "$apk" SHA256SUMS.txt; do
  curl --proto '=https' -fsSL --retry 5 --retry-all-errors "https://github.com/$GITHUB_REPOSITORY/releases/download/$tag/$f" -o "$f"
done
verify "$apk"
sha256sum "$apk" | cmp - SHA256SUMS.txt
digest=$(sha256sum "$apk" | cut -d' ' -f1)
curl -fsSL --retry 5 --retry-all-errors "https://api.github.com/$repo/releases/latest" |
  jq -e --arg tag "$tag" --arg digest "sha256:$digest" --arg apk "$apk" \
    '.tag_name==$tag and .draft==false and .prerelease==false and (.assets|length)==2 and any(.assets[];.name==$apk and .digest==$digest)'
