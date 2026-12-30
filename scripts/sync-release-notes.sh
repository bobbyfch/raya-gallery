#!/usr/bin/env bash
set -euo pipefail
repo="repos/$GITHUB_REPOSITORY"
[[ "$GITHUB_REPOSITORY" == bobbyfch/raya-gallery && "$GITHUB_REF" == refs/heads/main ]]
[[ $(gh api "$repo/git/ref/heads/main" --jq .object.sha) == "$GITHUB_SHA" ]]
record=$(gh api "$repo/releases/latest")
tag=$(jq -er 'select(.draft==false and .prerelease==false)|.tag_name' <<< "$record")
[[ "$tag" =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]
version=${tag#v}
[[ "$version" != 1.0.0 ]] || version=1.0
apk="RayaGallery-$version.apk"
id=$(jq -er '.id' <<< "$record")
target=$(gh api "$repo/git/ref/tags/$tag" --jq .object.sha)
digest=$(jq -er --arg name "$apk" '.assets[]|select(.name==$name and .state=="uploaded")|.digest' <<< "$record")
[[ "$digest" =~ ^sha256:[0-9a-f]{64}$ ]]
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
curl --proto '=https' -fsSL --retry 3 "https://github.com/$GITHUB_REPOSITORY/releases/download/$tag/$apk" -o "$work/$apk"
[[ "sha256:$(sha256sum "$work/$apk" | cut -d' ' -f1)" == "$digest" ]]
python3 scripts/release-notes.py "$tag" "$work/$apk" > "$work/notes.md"
old=$(jq -r .body <<< "$record")
new=$(cat "$work/notes.md")
if [[ "$old" != "$new" ]]; then
  [[ $(gh api "$repo/git/ref/heads/main" --jq .object.sha) == "$GITHUB_SHA" ]]
  [[ $(gh api "$repo/releases/latest" --jq .id) == "$id" ]]
  gh api -X PATCH "$repo/releases/$id" -f body="$new" --silent
fi
after=$(gh api "$repo/releases/$id")
jq -e --arg body "$new" --argjson before "$record" '
  .body==$body and .tag_name==$before.tag_name and
  .target_commitish==$before.target_commitish and .draft==$before.draft and
  .prerelease==$before.prerelease and
  ([.assets[]|{id,name,size,digest,state}]|sort_by(.id))==
  ([$before.assets[]|{id,name,size,digest,state}]|sort_by(.id))
' <<< "$after" >/dev/null
[[ $(gh api "$repo/git/ref/tags/$tag" --jq .object.sha) == "$target" ]]
echo "Synchronized description for $tag; original APK and tag unchanged."
