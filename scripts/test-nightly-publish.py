#!/usr/bin/env python3
"""Run the actual Nightly publication shell block against a fake GitHub CLI."""
import os
import pathlib
import subprocess
import tempfile
import textwrap
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
WORKFLOW = ROOT / ".github/workflows/nightly.yml"
NAME = "raya-gallery-nightly-20261222-abcdef0"
CANDIDATE = NAME + ".apk"

# Last step in the workflow. Run exactly its checked-in shell, without a network.
block = WORKFLOW.read_text().split("- name: Publish rolling nightly prerelease", 1)[1].split("run: |\n", 1)[1]
SHELL = textwrap.dedent(block)
GH = r'''#!/usr/bin/env bash
set -eu
printf '%s\n' "$*" >> "$LOG"
case "$*" in
  'api repos/test/repo/git/ref/heads/main --jq .object.sha')
    count=$(cat "$COUNTER")
    echo $((count+1)) > "$COUNTER"
    if [[ "$SCENARIO" == drift && "$count" -gt 0 ]]; then echo other; else echo "$BUILD_SHA"; fi;;
  'release view nightly') exit 0;;
  'release download nightly --pattern *.apk --dir prior-nightly')
    printf old > prior-nightly/old.apk;;
  'release upload nightly '*) exit 0;;
  'api repos/test/repo/releases/tags/nightly --jq '*)
    if [[ "$SCENARIO" == digest ]]; then echo sha256:wrong; else echo "sha256:$(sha256sum "${NIGHTLY_NAME}.apk" | cut -d' ' -f1)"; fi;;
  'api --method PATCH repos/test/repo/git/refs/tags/nightly '*)
    if [[ "$SCENARIO" == tag ]]; then exit 1; fi;;
  'release edit nightly '*) exit 0;;
  'release delete-asset nightly '*) exit 0;;
  *) echo "unexpected: $*" >&2; exit 2;;
esac
'''
SIGNER = r'''#!/usr/bin/env bash
if [[ "$SCENARIO" == signer && "$*" == *prior-nightly* ]]; then echo 'Signer #1 certificate SHA-256 digest: prior'; else echo 'Signer #1 certificate SHA-256 digest: current'; fi
'''
BADGING = r'''#!/usr/bin/env bash
if [[ "$*" == *prior-nightly* ]]; then
  if [[ "$SCENARIO" == version ]]; then code=600002; else code=500090; fi
else code=500091; fi
printf "package: name='com.limaraya.raya' versionCode='%s' versionName='0.5.0'\n" "$code"
'''


class PublishGate(unittest.TestCase):
    def run_scenario(self, scenario):
        with tempfile.TemporaryDirectory() as directory:
            root = pathlib.Path(directory)
            command = root / "bin"
            tools = root / "sdk" / "build-tools" / "36.1.0"
            command.mkdir()
            tools.mkdir(parents=True)
            for path, contents in [(command / "gh", GH), (tools / "apksigner", SIGNER), (tools / "aapt2", BADGING)]:
                path.write_text(contents)
                path.chmod(0o755)
            (root / "docs").mkdir()
            (root / "docs" / "CHANGELOG.md").write_text("## Nightly\nNew\n")
            (root / CANDIDATE).write_bytes(b"new")
            (root / "counter").write_text("0")
            env = dict(os.environ, PATH=str(command) + ":" + os.environ["PATH"],
                       LOG=str(root / "calls"), COUNTER=str(root / "counter"),
                       SCENARIO=scenario, BUILD_SHA="abcdef0", GITHUB_REPOSITORY="test/repo",
                       NIGHTLY_NAME=NAME, ANDROID_HOME=str(root / "sdk"))
            result = subprocess.run(["bash", "-e", "-o", "pipefail", "-c", SHELL],
                                    cwd=root, env=env, capture_output=True, text=True)
            calls = (root / "calls").read_text()
            return result, calls

    def test_success_uploads_before_tag_and_prunes_old(self):
        result, calls = self.run_scenario("success")
        self.assertEqual(result.returncode, 0, result.stderr + result.stdout)
        self.assertLess(calls.index("release upload"), calls.index("api --method PATCH"))
        self.assertLess(calls.index("release edit"), calls.index("release delete-asset nightly old.apk"))
        self.assertNotIn("release delete-asset nightly " + CANDIDATE, calls)

    def test_pre_promotion_failure_prunes_candidate_only(self):
        for scenario in ("digest", "drift", "tag"):
            with self.subTest(scenario=scenario):
                result, calls = self.run_scenario(scenario)
                self.assertNotEqual(result.returncode, 0, result.stdout)
                self.assertIn("release delete-asset nightly " + CANDIDATE, calls)
                self.assertNotIn("release delete-asset nightly old.apk", calls)

    def test_signing_or_version_failure_never_uploads(self):
        for scenario in ("signer", "version"):
            with self.subTest(scenario=scenario):
                result, calls = self.run_scenario(scenario)
                self.assertNotEqual(result.returncode, 0, result.stdout)
                self.assertNotIn("release upload", calls)
                self.assertNotIn("release delete-asset", calls)


class EligibilityGate(unittest.TestCase):
    def check(self, *, ci=1, visual_runs=0, visual_pass=0, changed="docs/README.md",
              published="previous", head="abcdef0", rc=""):
        block = WORKFLOW.read_text().split("- name: Verify eligible main commit", 1)[1].split("run: |\n", 1)[1].split("\n      - ", 1)[0]
        with tempfile.TemporaryDirectory() as directory:
            root = pathlib.Path(directory)
            gh=root/"gh"
            gh.write_text("""#!/bin/bash
set -eu
case "$*" in
 *git/ref/heads/main*) echo "$HEAD_SHA";;
 *git/ref/tags/nightly*) echo "$PUBLISHED";;
 *workflows/ci.yml/runs*) echo "$CI_COUNT";;
 *gallery-benchmark.yml/runs*status=success*) echo "$VISUAL_PASS";;
 *gallery-benchmark.yml/runs*) echo "$VISUAL_RUNS";;
 *"/commits/"*) printf '%s\\n' "$CHANGED";;
 *) exit 1;;
esac
""")
            gh.chmod(0o755)
            output=root/"output"
            env=dict(os.environ, PATH=str(root)+":"+os.environ["PATH"], GITHUB_OUTPUT=str(output),
                     BUILD_SHA="abcdef0", HEAD_SHA=head, PUBLISHED=published, CI_COUNT=str(ci),
                     VISUAL_RUNS=str(visual_runs), VISUAL_PASS=str(visual_pass), CHANGED=changed,
                     RC_NUMBER=rc, GITHUB_REPOSITORY="test/repo", GITHUB_EVENT_NAME="workflow_run")
            result=subprocess.run(["bash","-e","-o","pipefail","-c",textwrap.dedent(block)],env=env,capture_output=True,text=True)
            self.assertEqual(result.returncode,0,result.stderr+result.stdout)
            return output.read_text().strip()

    def test_gate(self):
        self.assertEqual(self.check(ci=0), "eligible=false")
        self.assertEqual(self.check(head="newer"), "eligible=false")
        self.assertEqual(self.check(published="abcdef0"), "eligible=false")
        self.assertEqual(self.check(), "eligible=true")
        ui="app/src/main/java/com/limaraya/raya/feature/settings/SettingsScreen.kt"
        self.assertEqual(self.check(changed=ui), "eligible=false")
        self.assertEqual(self.check(changed=ui,visual_runs=1), "eligible=false")
        self.assertEqual(self.check(changed=ui,visual_runs=1,visual_pass=1), "eligible=true")
        self.assertEqual(self.check(visual_runs=1,visual_pass=0), "eligible=false")
        self.assertEqual(self.check(changed=ui,rc="3"), "eligible=true")


if __name__ == "__main__":
    unittest.main()
