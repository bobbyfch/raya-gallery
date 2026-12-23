#!/usr/bin/env python3
"""Run real release gate against deterministic workflow/job payloads."""
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("check-rc-qa.sh").resolve()
SHA = "abc123"
STEP = "Optional visual navigation and layout smoke"
GH = r"""#!/usr/bin/env bash
set -eu
[[ "${1:-}" == api && "${2:-}" == --paginate && "${4:-}" == --jq ]]
case "$3" in
  */workflows/gallery-benchmark.yml/runs\?*) cat "$FIXTURE/runs.json" | jq -r "$5";;
  */runs/123/jobs\?*) cat "$FIXTURE/jobs.json" | jq -r "$5";;
  *) exit 9;;
esac
"""

class GateTest(unittest.TestCase):
    def gate(self, run_sha=SHA, job_sha=SHA, step="success",
             job="success", run="success", branch="main", missing=False):
        with tempfile.TemporaryDirectory() as d:
            base = Path(d)
            (base / "gh").write_text(GH)
            (base / "gh").chmod(0o755)
            (base / "runs.json").write_text(json.dumps({"workflow_runs": [{
                "id": 123, "head_sha": run_sha, "head_branch": branch, "conclusion": run
            }]}))
            if not missing:
                (base / "jobs.json").write_text(json.dumps({"jobs": [{
                    "head_sha": job_sha, "conclusion": job,
                    "steps": [{"name": STEP, "conclusion": step}]
                }]}))
            return subprocess.run(["bash", str(SCRIPT)], env={
                **os.environ, "PATH": d + ":" + os.environ["PATH"],
                "FIXTURE": d, "GITHUB_REPOSITORY": "raya/test", "BUILD_SHA": SHA
            }, capture_output=True, text=True).returncode

    def test_actual_visual_pass(self):
        self.assertEqual(self.gate(), 0)

    def test_rejects_skipped_failed_stale_nonmain_and_unavailable(self):
        for condition in (dict(step="skipped"), dict(step="failure"),
                          dict(job="failure"), dict(run="failure"),
                          dict(run_sha="wrong"), dict(job_sha="wrong"),
                          dict(branch="other"), dict(missing=True)):
            with self.subTest(condition=condition):
                self.assertNotEqual(self.gate(**condition), 0)

if __name__ == "__main__":
    unittest.main()
