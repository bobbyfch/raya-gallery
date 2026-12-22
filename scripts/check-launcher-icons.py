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
OLD={'Blue','Spectrum','Coral','Aurora','Gold','Nebula','Eclipse','Ink','Midnight',*(f'Color{i:02}' for i in range(1,10)),*(f'Chromatic{x}' for x in ('Lavender','Sakura','Ocean','Aomori','Sunset','Ink','Sky','Ivory')),'MonoBlue','MonoAomori',*(f'NightColor{i:02}' for i in range(2,9)),'WhiteColor09'}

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
        self.assertEqual(Counter(v['category'] for v in self.rows),dict(Chromatic=8,Monochrome=10,Midnight=9,Colorful=9))
        self.assertEqual([x.get(A+'name') for x in self.aliases if x.get(A+'enabled')=='true'],['.RayaLauncherBlue'])
        ids={v['id'] for v in self.rows}
        self.assertEqual(len(ids),36)
        self.assertEqual(OLD, ids)
        self.assertEqual(self.catalog['default'],'Blue')
        self.assertEqual([v['id'] for v in self.rows if v['default']],['Blue'])
        self.assertEqual(self.rows[0]['background'],['FFFFFF','F7F8FC'])
        picks = self.catalog['picker']
        self.assertEqual(picks, ['Blue','Spectrum','Nebula','Aurora','MonoAomori','Coral','Ink','Color02','Color06','Midnight'])
        self.assertEqual({v['id'] for v in self.rows if v['selectable']},set(picks))
        self.assertEqual(sum(v['accent']=='MaterialYou' for v in self.rows if v['selectable']),3)
        self.assertEqual(sum(v['accent'] is not None for v in self.rows),10)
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

    def test_picker_accent_binding_and_legacy(self):
        section=SETTINGS.read_text().split('private fun LauncherIconSetting(')[1].split('private fun ThemePreviewCarousel')[0]
        self.assertIn('RayaLauncherIcon.curatedEntries',section)
        self.assertIn('if (!failed && active == icon) icon.accentFor',section)
        self.assertIn('?.let(onAccent)',section)
        self.assertIn('pick(RayaLauncherIcon.Blue)',section)
        self.assertNotIn('setTheme(',section)
        self.assertNotIn('LauncherIconCategory.entries',section)

if __name__=='__main__':
    unittest.main()
