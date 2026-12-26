#!/usr/bin/env python3
"""Fixture generator update.json, penunjuk rc, dan wiring workflow."""
import hashlib
import json
import os
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[1]
GENERATOR = ROOT / "scripts/make-update-manifest.py"
POINTER = ROOT / "scripts/publish-rc-pointer.sh"
FIELDS = ["tag", "title", "notes", "apkName", "apkUrl", "apkSize",
          "sha256", "uploadedAtMs", "channel"]


class Generator(unittest.TestCase):
    def run_generator(self, root, channel, tag, apk_name, notes="catatan"):
        apk = root / apk_name
        if not apk.exists():
            apk.write_bytes(b"apk-bytes")
        (root / "notes.txt").write_text(notes)
        return subprocess.run(
            ["python3", str(GENERATOR), "--channel", channel, "--tag", tag,
             "--title", f"Raya {tag}", "--notes-file", str(root / "notes.txt"),
             "--apk", str(apk), "--repo", "bobbyfch/raya-gallery",
             "--uploaded-at-ms", "1700000000000",
             "--output", str(root / "update.json")],
            capture_output=True, text=True)

    def test_each_channel_schema(self):
        cases = [
            ("nightly", "nightly", "raya-gallery-nightly-20261226-abcdef0.apk"),
            ("rc", "v0.5.0-rc.3", "raya-gallery-0.5.0-rc.3.apk"),
            ("release", "v0.5.0", "raya-gallery-0.5.0.apk"),
        ]
        for channel, tag, apk_name in cases:
            with self.subTest(channel=channel), tempfile.TemporaryDirectory() as d:
                root = pathlib.Path(d)
                result = self.run_generator(root, channel, tag, apk_name,
                                            notes="x" * 2000)
                self.assertEqual(0, result.returncode, result.stderr)
                manifest = json.loads((root / "update.json").read_text())
                self.assertEqual(FIELDS, list(manifest))
                self.assertEqual(channel, manifest["channel"])
                self.assertEqual(tag, manifest["tag"])
                self.assertEqual(
                    f"https://github.com/bobbyfch/raya-gallery/releases/"
                    f"download/{tag}/{apk_name}", manifest["apkUrl"])
                self.assertEqual(len(b"apk-bytes"), manifest["apkSize"])
                self.assertEqual(hashlib.sha256(b"apk-bytes").hexdigest(),
                                 manifest["sha256"])
                self.assertEqual(1700000000000, manifest["uploadedAtMs"])
                self.assertEqual(1200, len(manifest["notes"]))

    def test_mismatched_channel_tag_name_and_oversize_rejected(self):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            for channel, tag, apk_name in [
                ("nightly", "v0.5.0", "raya-gallery-0.5.0.apk"),
                ("rc", "v0.5.0-rc.3", "raya-gallery-0.5.0-rc.4.apk"),
                ("release", "v0.5.0-rc.3", "raya-gallery-0.5.0-rc.3.apk"),
                ("rc", "rc", "raya-gallery-0.5.0-rc.3.apk"),
            ]:
                with self.subTest(channel=channel, tag=tag):
                    result = self.run_generator(root, channel, tag, apk_name)
                    self.assertNotEqual(0, result.returncode)
            big = root / "raya-gallery-0.5.0.apk"
            with big.open("wb") as handle:
                handle.truncate(64 * 1024 * 1024 + 1)
            result = self.run_generator(root, "release", "v0.5.0", big.name)
            self.assertNotEqual(0, result.returncode)


class RcPointer(unittest.TestCase):
    def run_pointer(self, exists):
        with tempfile.TemporaryDirectory() as d:
            root = pathlib.Path(d)
            gh = root / "gh"
            gh.write_text(
                "#!/usr/bin/env bash\n"
                "set -eu\n"
                "echo \"$*\" >> \"$LOG\"\n"
                "if [[ \"$*\" == 'release view rc' ]]; then "
                f"exit {0 if exists else 1}; fi\n")
            gh.chmod(0o755)
            (root / "update.json").write_text("{}\n")
            env = dict(os.environ, PATH=str(root) + ":" + os.environ["PATH"],
                       LOG=str(root / "calls"), BUILD_SHA="abcdef0")
            result = subprocess.run(["bash", str(POINTER), "update.json"],
                                    cwd=root, env=env, capture_output=True,
                                    text=True)
            return result, (root / "calls").read_text()

    def test_create_pointer_with_manifest_only(self):
        result, calls = self.run_pointer(exists=False)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("release create rc --target abcdef0 --prerelease "
                      "--latest=false", calls)
        self.assertIn("update.json", calls)
        self.assertNotIn(".apk", calls)

    def test_update_existing_pointer_by_clobber(self):
        result, calls = self.run_pointer(exists=True)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("release upload rc update.json --clobber", calls)
        self.assertIn("release edit rc", calls)
        self.assertIn("--latest=false", calls)
        self.assertNotIn("release create", calls)
        self.assertNotIn(".apk", calls)


class Wiring(unittest.TestCase):
    def test_app_checks_manifest_not_api(self):
        updater = (ROOT / "app/src/main/java/com/limaraya/raya/data/"
                   "Updater.kt").read_text()
        self.assertNotIn("api.github.com", updater)
        self.assertNotIn("RateLimited", updater)
        for url in ["releases/download/nightly/update.json",
                    "releases/download/rc/update.json",
                    "releases/latest/download/update.json"]:
            self.assertIn(url, updater)

    def test_workflows_publish_manifest(self):
        nightly = (ROOT / ".github/workflows/nightly.yml").read_text()
        release = (ROOT / ".github/workflows/release.yml").read_text()
        rc = (ROOT / "scripts/publish-rc.sh").read_text()
        for text, channel in [(nightly, "nightly"), (release, "release"),
                              (rc, "rc")]:
            self.assertIn("scripts/make-update-manifest.py", text)
            self.assertIn(f"--channel {channel}", text)
            self.assertIn("update.json", text)
        self.assertIn("gh release upload nightly update.json --clobber", nightly)
        # RC bernomor dan Release sama-sama mengarahkan penunjuk rc.
        self.assertIn("bash scripts/publish-rc-pointer.sh update.json", rc)
        self.assertIn("bash scripts/publish-rc-pointer.sh update.json", release)
        visibility = (ROOT / ".github/workflows/"
                      "release-visibility.yml").read_text()
        self.assertIn("publish-rc-pointer.sh rc-manifest/update.json",
                      visibility)

    def test_readme_documents_manifest_and_rc_pointer(self):
        readme = (ROOT / "README.md").read_text()
        self.assertIn("update.json", readme)
        self.assertIn("tag tetap `rc`", readme)
        self.assertIn("tidak memakai GitHub API", readme)


if __name__ == "__main__":
    unittest.main()
