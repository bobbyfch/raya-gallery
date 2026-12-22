#!/usr/bin/env python3
"""Static release guard for the generated launcher resources and stable aliases."""
from collections import Counter
import json
from pathlib import Path
import re
import subprocess
import sys
import unittest
import xml.etree.ElementTree as ElementTree

ROOT=Path(__file__).resolve().parents[1]
A='{http://schemas.android.com/apk/res/android}'
RES=ROOT/'app/src/main/res'
CATALOG=ROOT/'docs/assets/raya-icon-catalog.json'
MANIFEST=ROOT/'app/src/main/AndroidManifest.xml'
SETTINGS=ROOT/'app/src/main/java/com/limaraya/raya/feature/settings/SettingsScreen.kt'
OLD={'Blue','Spectrum','Coral','Aurora','Gold','Nebula','Eclipse','Ink','Midnight',*(f'Color{i:02}' for i in range(1,10))}

class LauncherIconsTest(unittest.TestCase):
    def setUp(self):
        self.catalog=json.loads(CATALOG.read_text())
        self.rows=self.catalog['variants']
        self.aliases=ElementTree.parse(MANIFEST).findall('./application/activity-alias')

    def test_generated_source_matches(self):
        subprocess.run([sys.executable,str(ROOT/'scripts/generate-launcher-icons.py'),'--check'],check=True)

    def test_catalog_and_manifest(self):
        self.assertEqual(len(self.rows),36)
        self.assertEqual(len(self.aliases),36)
        self.assertEqual(Counter(v['category'] for v in self.rows),dict(Chromatic=9,Monochrome=9,Midnight=9,Colorful=9))
        self.assertEqual([x.get(A+'name') for x in self.aliases if x.get(A+'enabled')=='true'],['.RayaLauncherBlue'])
        ids={v['id'] for v in self.rows}
        self.assertEqual(len(ids),36)
        self.assertTrue(OLD.issubset(ids))
        self.assertEqual(self.catalog['default'],'Blue')
        self.assertEqual([v['id'] for v in self.rows if v['default']],['Blue'])
        self.assertEqual(self.rows[0]['background'],['2948B8','111B42'])
        expected=None
        for row,alias in zip(self.rows,self.aliases):
            with self.subTest(id=row['id']):
                self.assertEqual(alias.attrib[A+'name'],'.RayaLauncher'+row['id'])
                self.assertEqual(alias.attrib[A+'icon'],'@mipmap/'+row['resource'])
                self.assertEqual(alias.attrib[A+'targetActivity'],'.MainActivity')
                self.assertEqual(alias.attrib[A+'exported'],'true')
                icon=ElementTree.parse(RES/'mipmap-anydpi-v26'/f"{row['resource']}.xml")
                for kind in ('background','foreground','monochrome'):
                    ref=icon.find(kind).get(A+'drawable').split('/')[-1]
                    self.assertTrue((RES/'drawable'/f'{ref}.xml').exists())
                fg=ElementTree.parse(RES/'drawable'/f"{row['resource']}_foreground.xml")
                paths=fg.findall('path')
                self.assertEqual(len(paths),5)
                d=[path.get(A+'pathData') for path in paths]
                if row['default']: expected=d
                self.assertEqual(d,expected)
                coords=[float(x) for path in d for x in re.findall(r'-?\d+\.\d+',path)]
                self.assertGreaterEqual(min(coords),21)
                self.assertLessEqual(max(coords),87)
                self.assertTrue(all(path.get(A+'strokeColor') is None for path in paths))

    def test_picker_independent_from_theme(self):
        section=SETTINGS.read_text().split('private fun LauncherIconSetting()')[1].split('private fun ThemePreviewCarousel')[0]
        self.assertNotIn('onAccent',section)
        self.assertNotIn('setAccent',section)
        self.assertIn('pick(RayaLauncherIcon.Blue)',section)
        self.assertIn('LauncherIconCategory.entries',section)

if __name__=='__main__':
    unittest.main()
