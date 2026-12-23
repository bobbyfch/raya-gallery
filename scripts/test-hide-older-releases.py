#!/usr/bin/env python3
"""Latest-only public release listing: test exact host commands without network."""
import os
import pathlib
import subprocess
import tempfile
import unittest

SCRIPT=pathlib.Path(__file__).resolve().with_name("hide-older-releases.sh")
GH=r'''#!/usr/bin/env bash
set -eu
echo "$*" >> "$LOG"
case "$*" in
 'api --paginate repos/test/repo/releases?per_page=100 --jq .[] | select(.draft == false) | .tag_name')
  printf '%s\n' nightly v0.4.0 v0.5.0 v0.6.0 v0.4.0-rc.8 v0.5.0-rc.1 v0.5.0-rc.2 v0.5.0-rc.10;;
 'api repos/test/repo/releases/tags/v0.5.0-rc.1 --jq .id') echo 51;;
 'api repos/test/repo/releases/tags/v0.4.0-rc.8 --jq .id') echo 48;;
 'api repos/test/repo/releases/tags/v0.4.0 --jq .id') echo 40;;
 'api --method PATCH repos/test/repo/releases/'*) echo true;;
 'api repos/test/repo/releases/'*) echo true;;
 *) exit 2;;
esac
'''
class VisibilityGate(unittest.TestCase):
    def run_script(self,channel,keep):
        with tempfile.TemporaryDirectory() as d:
            root=pathlib.Path(d)
            (root/"gh").write_text(GH); (root/"gh").chmod(0o755)
            env=dict(os.environ,PATH=str(root)+":"+os.environ["PATH"],LOG=str(root/"log"),GITHUB_REPOSITORY="test/repo")
            r=subprocess.run(["bash",str(SCRIPT),channel,keep],env=env,capture_output=True,text=True,timeout=5)
            return r,(root/"log").read_text()
    def test_rc_hides_older_only(self):
        r,log=self.run_script("rc","v0.5.0-rc.2")
        self.assertEqual(r.returncode,0,r.stderr)
        self.assertIn("api --method PATCH repos/test/repo/releases/51 -F draft=true",log)
        self.assertIn("api --method PATCH repos/test/repo/releases/48 -F draft=true",log)
        self.assertNotIn("releases/tags/v0.5.0-rc.10",log)
        self.assertNotIn("releases/tags/nightly",log)
        self.assertNotIn("releases/tags/v0.4.0 --",log)
    def test_stable_hides_older_only(self):
        r,log=self.run_script("stable","v0.5.0")
        self.assertEqual(r.returncode,0,r.stderr)
        self.assertIn("api --method PATCH repos/test/repo/releases/40 -F draft=true",log)
        self.assertNotIn("releases/tags/v0.6.0",log)
        self.assertNotIn("releases/tags/v0.4.0-rc",log)
    def test_missing_keeper_refuses_to_hide(self):
        r,log=self.run_script("rc","v0.9.0-rc.1")
        self.assertNotEqual(r.returncode,0)
        self.assertNotIn("api --method PATCH",log)
if __name__=="__main__": unittest.main()
