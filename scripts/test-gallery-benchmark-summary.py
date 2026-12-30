#!/usr/bin/env python3
"""Synthetic parser fixtures: no benchmark or device-performance claims."""
from pathlib import Path
import runpy
import tempfile
import unittest

parser = runpy.run_path(str(Path(__file__).with_name("summarize-gallery-benchmark.py")))


class SummaryTest(unittest.TestCase):
    def test_percentiles_and_unavailable(self):
        self.assertEqual(parser['metrics']([], unit='ms')['status'], 'unavailable')
        measured = parser['metrics'](list(range(1, 101)), unit='ms')
        self.assertEqual([measured[f'p{p}'] for p in (50, 95, 99)], [50, 95, 99])
        self.assertFalse(measured['small_sample_tail'])
        self.assertTrue(parser['metrics']([10, 20], unit='ms')['small_sample_tail'])

    def test_startup_rejects_failed_wrong_and_unknown(self):
        start = parser['startup_total_ms']
        self.assertEqual(start('Status: ok\nLaunchState: COLD\nTotalTime: 321\n', 'cold'), (321, None))
        self.assertEqual(start('Status: ok\nTotalTime: 50\n', 'cold'), (50, None))
        self.assertEqual(start('Status: timeout\nTotalTime: 50\n', 'cold')[0], None)
        self.assertEqual(start('Status: ok\nLaunchState: WARM\nTotalTime: 50\n', 'cold')[0], None)
        self.assertEqual(start('Status: ok\nTotalTime: 50\n', 'warm')[0], None)
        self.assertEqual(start('Status: ok\nLaunchState: HOT\nTotalTime: 50\n', 'hot'), (50, None))
        self.assertEqual(start('Status: ok\nLaunchState: WARM\nTotalTime: 0\n', 'warm')[0], None)

    def test_framestats_uses_named_columns_and_skips_sentinels(self):
        value, skipped = parser['frames_ms']('''---PROFILEDATA---
Flags,Other,FrameCompleted,IntendedVsync,
0,123,50000000,10000000,
1,123,50000000,10000000,
0,123,9223372036854775807,10000000,
0,123,10000000,50000000,
0,123,invalid,10000000,
---PROFILEDATA---
Flags,IntendedVsync,Other,FrameCompleted,
0,10000000,123,25000000,
---PROFILEDATA---''')
        self.assertEqual(value, [40.0, 15.0])
        self.assertEqual(skipped, 4)

    def test_actual_artifact_layout_and_missing_metrics(self):
        with tempfile.TemporaryDirectory() as tmp:
            d = Path(tmp)
            (d / 'model.txt').write_text('Synthetic model\n')
            (d / 'indexed.txt').write_text('Row: 0 _id=42\nRow: 1 _id=43\n')
            (d / 'cold-1.txt').write_text('Status: ok\nLaunchState: COLD\nTotalTime: 600\n')
            (d / 'cold-2.txt').write_text('Status: timeout\nTotalTime: 700\n')
            (d / 'gfx-after.txt').write_text('Total frames rendered: 10\nJanky frames: 2 (20.00%)\n')
            (d / 'memory-before.txt').write_text(' TOTAL PSS: 1000 TOTAL RSS: 2000\n')
            report = parser['summarize'](d)
            self.assertEqual(report['indexed_images'], 2)
            self.assertEqual(report['startup_total_time']['cold']['p50'], 600)
            self.assertEqual(len(report['skipped_startup']['cold']), 1)
            self.assertEqual(report['startup_total_time']['warm']['status'], 'unavailable')
            self.assertEqual(report['gfxinfo_jank']['janky_percent'], 20.0)
            self.assertEqual(report['memory_pss_sample_kib'], {'before': 1000, 'after': None})
            self.assertEqual(report['recent_frame_wall_time']['status'], 'unavailable')

    def test_ambiguous_or_invalid_jank_is_unavailable(self):
        jank = parser['jank_counts']
        self.assertEqual(jank('Total frames rendered: 0\nJanky frames: 0 (0.00%)\n')['status'], 'unavailable')
        self.assertEqual(jank('Total frames rendered: 1\nJanky frames: 2\n')['status'], 'unavailable')
        self.assertEqual(jank('Total frames rendered: 1\nJanky frames: 1\nTotal frames rendered: 2\nJanky frames: 1\n')['status'], 'unavailable')


if __name__ == '__main__':
    unittest.main()
