#!/usr/bin/env python3
import copy
import importlib.util
import json
from pathlib import Path
import unittest

spec=importlib.util.spec_from_file_location("evidence",Path(__file__).with_name("verify-bundled-runtime-evidence.py"))
module=importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)

class EvidenceGateTest(unittest.TestCase):
    def test_shipped_snapshot_matches_and_drift_fails(self):
        actual=json.loads((module.BUNDLE/'inventory.json').read_text())
        module.verify(actual)
        for operation in ('removed','hash','notice','duplicate'):
            with self.subTest(operation=operation):
                changed=copy.deepcopy(actual)
                if operation=='removed':
                    changed['artifacts'].pop()
                elif operation=='hash':
                    changed['artifacts'][0]['artifact_sha256']='0'*64
                elif operation=='notice':
                    row=next(x for x in changed['artifacts'] if x['notices'])
                    row['notices'][0]['sha256']='0'*64
                else:
                    changed['artifacts'].append(changed['artifacts'][0])
                with self.assertRaises(ValueError):
                    module.verify(changed)

if __name__=='__main__':
    unittest.main()
