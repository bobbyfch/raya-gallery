#!/usr/bin/env python3
import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec=importlib.util.spec_from_file_location("apk_license",Path(__file__).with_name("check-apk-license.py"))
module=importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class ApkLicenseTest(unittest.TestCase):
    def test_exact_source_assets_and_negative_cases(self):
        files=list(module.expected_assets())
        self.assertGreaterEqual(len(files), 16)
        for case in ("exact", "missing", "altered"):
            with self.subTest(case=case), tempfile.TemporaryDirectory() as d:
                apk=Path(d)/"test.apk"
                with zipfile.ZipFile(apk,"w") as f:
                    for index,(path,src) in enumerate(files):
                        if case=="missing" and index==0:
                            continue
                        f.writestr(path,b"edited" if case=="altered" and index==0 else src.read_bytes())
                if case=="exact":
                    module.check(apk)
                else:
                    with self.assertRaises(ValueError):
                        module.check(apk)
if __name__=="__main__":
    unittest.main()
