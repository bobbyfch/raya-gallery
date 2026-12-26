#!/usr/bin/env python3
"""Exercise the actual RC publisher with fake GitHub and SDK tools."""
import hashlib
import json
import os
import pathlib
import subprocess
import tempfile
import unittest

SCRIPT = pathlib.Path(__file__).resolve().with_name("publish-rc.sh")
GH = r'''#!/usr/bin/env bash
set -eu
echo "$*" >> "$LOG"
case "$*" in
  'api repos/test/repo/git/ref/heads/main --jq .object.sha')
    count=$(cat "$COUNTER"); echo $((count+1)) > "$COUNTER"
    if [[ "$SCENARIO" == drift && "$count" -gt 0 ]]; then echo other; else echo "$BUILD_SHA"; fi;;
  'api --paginate repos/test/repo/releases?per_page=100 --jq .[].tag_name')
    echo nightly; if [[ "$SCENARIO" == duplicate ]]; then echo "$RC_TAG"; fi;;
  'api repos/test/repo/git/matching-refs/tags/'*) if [[ "$SCENARIO" == tag ]]; then echo "refs/tags/$RC_TAG"; fi;;
  'release download nightly --pattern *.apk --dir '*) printf old > "${@: -1}/old.apk";;
  'release view rc') exit 1;;
  'release create '*) exit 0;;
  'api --paginate repos/test/repo/releases?per_page=100 --jq '*)
    if [[ "$SCENARIO" == digest ]]; then hash=sha256:wrong; else hash="sha256:$(sha256sum "$NIGHTLY_NAME.apk" | cut -d' ' -f1)"; fi
    if [[ "$SCENARIO" == delayed && ! -e "$COUNTER.digest" ]]; then touch "$COUNTER.digest"; hash=""; fi
    if [[ "$SCENARIO" == missing ]]; then hash=""; fi
    if [[ "$SCENARIO" == wrong_target ]]; then target=other; else target="$BUILD_SHA"; fi
    printf '{"id":123,"draft":true,"prerelease":true,"target_commitish":"%s","assets":[{"name":"%s.apk","state":"uploaded","digest":"%s"},{"name":"update.json","state":"uploaded","digest":"sha256:manifest"}]}\n' "$target" "$NIGHTLY_NAME" "$hash";;
  'api --method PATCH repos/test/repo/releases/123 '*) echo false;;
  'api repos/test/repo/git/ref/tags/'*) echo "$BUILD_SHA";;
  *) echo "unexpected: $*" >&2; exit 2;;
esac
'''
SIGNER = r'''#!/usr/bin/env bash
if [[ "$SCENARIO" == signer && "$*" == *old.apk ]]; then echo 'Signer #1 certificate SHA-256 digest: old'; else echo 'Signer #1 certificate SHA-256 digest: same'; fi
'''
BADGING = r'''#!/usr/bin/env bash
if [[ "$*" == *old.apk ]]; then
  if [[ "$SCENARIO" == version ]]; then code=500999; else code=500100; fi
else code=500101; fi
printf "package: name='com.limaraya.raya' versionCode='%s' versionName='0.5.0'\n" "$code"
'''

class RcGate(unittest.TestCase):
    def test_stable_workflow_ignores_prerelease_tags(self):
        workflow = SCRIPT.parent.parent / ".github/workflows/release.yml"
        text = workflow.read_text()
        self.assertIn('!v*.*.*-*', text)
        self.assertIn("!contains(github.ref_name, '-')", text)

    def run_scenario(self, scenario):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            command = root / "bin"
            tools = root / "sdk/build-tools/36.1.0"
            command.mkdir(); tools.mkdir(parents=True)
            for path, contents in [(command / "gh", GH), (command / "sleep", "#!/bin/sh\nexit 0\n"), (tools / "apksigner", SIGNER), (tools / "aapt2", BADGING)]:
                path.write_text(contents); path.chmod(0o755)
            (root / "docs").mkdir()
            (root / "scripts").mkdir()
            (root / "scripts/hide-older-releases.sh").write_text("exit 0\n")
            real_scripts = pathlib.Path(__file__).resolve().parent
            for name in ("make-update-manifest.py", "publish-rc-pointer.sh"):
                (root / "scripts" / name).write_bytes(
                    (real_scripts / name).read_bytes())
            (root / "docs/CHANGELOG.md").write_text("## v0.5.0-rc.1 — today\nNew\n")
            name="raya-gallery-0.5.0-rc.1"
            (root / (name + ".apk")).write_bytes(b"new")
            (root / "counter").write_text("0")
            env = dict(os.environ, PATH=str(command)+":"+os.environ["PATH"],
                       LOG=str(root/"calls"), COUNTER=str(root/"counter"), SCENARIO=scenario,
                       BUILD_SHA="abcdef0", GITHUB_REPOSITORY="test/repo", RC_TAG="v0.5.0-rc.1",
                       NIGHTLY_NAME=name, ANDROID_HOME=str(root/"sdk"))
            result=subprocess.run(["bash", str(SCRIPT)], cwd=root, env=env, capture_output=True, text=True, timeout=10)
            manifest_path = root / "update.json"
            manifest = (json.loads(manifest_path.read_text())
                        if manifest_path.exists() else None)
            return result, (root/"calls").read_text(), manifest

    def test_publish_after_digest_and_head_check(self):
        result,calls,manifest=self.run_scenario("success")
        self.assertEqual(0,result.returncode,result.stderr+result.stdout)
        self.assertIn("--draft --prerelease",calls)
        self.assertLess(calls.index("release create"),calls.index("api --method PATCH"))
        self.assertIn("-F draft=false -F prerelease=true -f make_latest=false",calls)
        # Manifest ikut draft RC; penunjuk rc baru diarahkan sesudah publik.
        draft = next(line for line in calls.splitlines()
                     if line.startswith("release create v0.5.0-rc.1"))
        self.assertIn("raya-gallery-0.5.0-rc.1.apk update.json", draft)
        self.assertLess(calls.index("api --method PATCH"),
                        calls.index("release create rc "))
        self.assertEqual("rc", manifest["channel"])
        self.assertEqual("v0.5.0-rc.1", manifest["tag"])
        self.assertEqual(hashlib.sha256(b"new").hexdigest(), manifest["sha256"])
        self.assertEqual(
            "https://github.com/test/repo/releases/download/"
            "v0.5.0-rc.1/raya-gallery-0.5.0-rc.1.apk", manifest["apkUrl"])

    def test_delayed_digest_retries_before_publication(self):
        result,calls,_=self.run_scenario("delayed")
        self.assertEqual(0,result.returncode,result.stderr+result.stdout)
        self.assertEqual(2,calls.count("target_commitish,assets:"))
        self.assertIn("api --method PATCH",calls)

    def test_reject_existing_tag_or_bad_version_signer(self):
        for scenario in ("duplicate","tag","version","signer"):
            with self.subTest(scenario=scenario):
                result,calls,_=self.run_scenario(scenario)
                self.assertNotEqual(0,result.returncode)
                self.assertNotIn("release create",calls)
                self.assertNotIn("release view rc",calls)

    def test_never_publish_on_digest_or_head_drift(self):
        for scenario in ("digest","drift","missing","wrong_target"):
            with self.subTest(scenario=scenario):
                result,calls,_=self.run_scenario(scenario)
                self.assertNotEqual(0,result.returncode)
                self.assertNotIn("api --method PATCH",calls)
                self.assertNotIn("release view rc",calls)

if __name__ == "__main__":
    unittest.main()
