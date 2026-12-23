#!/usr/bin/env python3
import importlib.util
from pathlib import Path
import tempfile
import unittest
import zipfile

spec = importlib.util.spec_from_file_location("report", Path(__file__).with_name("apk-size-report.py"))
report = importlib.util.module_from_spec(spec)
spec.loader.exec_module(report)


class ApkSizeReportTest(unittest.TestCase):
    def test_exact_partition_and_comparison(self):
        with tempfile.TemporaryDirectory() as tmp:
            old, new = (Path(tmp) / name for name in ("old.apk", "new.apk"))
            for path, data in [(old, b"A" * 100), (new, b"B" * 125)]:
                with zipfile.ZipFile(path, "w") as z:
                    z.writestr("classes.dex", data, compress_type=zipfile.ZIP_STORED)
                    z.writestr("resources.arsc", b"table", compress_type=zipfile.ZIP_STORED)
                    z.writestr("assets/lut.cube", b"A" * 200, compress_type=zipfile.ZIP_DEFLATED)
                    z.writestr("lib/arm64-v8a/test.so", b"lib")
                    z.writestr("lib/x86_64/test.so", b"lib")
                    z.writestr("res/", b"")
            result, baseline = report.inspect(new), report.inspect(old)
            self.assertEqual(result["groups"]["dex"]["compressed_bytes"], 125)
            self.assertEqual(result["groups"]["assets"]["raw_bytes"], 200)
            self.assertLess(result["groups"]["assets"]["compressed_bytes"], 200)
            self.assertNotIn("res", result["groups"])
            self.assertEqual(result["native_abi_compressed_bytes"], {"arm64-v8a": 3, "x86_64": 3})
            self.assertEqual(sum(v["compressed_bytes"] for v in result["groups"].values()) + result["zip_overhead_bytes"], new.stat().st_size)
            self.assertEqual(result["headroom_bytes"], report.BUDGET - new.stat().st_size)
            self.assertEqual(report.compare(result, baseline)["apk_bytes"], 25)
            self.assertEqual(report.compare(result, baseline)["group_compressed_bytes"]["dex"], 25)


if __name__ == "__main__":
    unittest.main()
