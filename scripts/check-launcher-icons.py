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
OLD={'Sarah','Kirana','Aluna','Naya','Keira','Blue','Spectrum','Coral','Aurora','Gold','Nebula','Eclipse','Ink','Midnight',*(f'Color{i:02}' for i in range(1,10)),*(f'Chromatic{x}' for x in ('Lavender','Sakura','Ocean','Aomori','Sunset','Ink','Sky','Ivory')),'MonoBlue','MonoAomori',*(f'NightColor{i:02}' for i in range(2,9)),'WhiteColor09'}

class LauncherIconsTest(unittest.TestCase):
    def setUp(self):
        self.catalog=json.loads(CATALOG.read_text())
        self.rows=self.catalog['variants']
        self.aliases=ElementTree.parse(MANIFEST).findall('./application/activity-alias')

    def test_generated_source_matches(self):
        subprocess.run([sys.executable,str(ROOT/'scripts/generate-launcher-icons.py'),'--check'],check=True)

    def test_catalog_and_manifest(self):
        self.assertEqual(len(self.rows),41)
        self.assertEqual(len(self.aliases),81)
        self.assertEqual(Counter(v['category'] for v in self.rows),dict(Chromatic=8,Monochrome=15,Midnight=9,Colorful=9))
        self.assertEqual([x.get(A+'name') for x in self.aliases if x.get(A+'enabled')=='true'],['.RayaLauncherBlue'])
        ids={v['id'] for v in self.rows}
        self.assertEqual(len(ids),41)
        self.assertEqual(OLD, ids)
        self.assertEqual(self.catalog['default'],'Blue')
        self.assertEqual([v['id'] for v in self.rows if v['default']],['Blue'])
        self.assertEqual(self.rows[0]['background'],['FFFFFF','F7F8FC'])
        # Default kalav2 sits on white by day; other picker fields are
        # never white/near-white. Night fields are never white.
        def near_white(hex6):
            return all(int(hex6[i:i+2],16) >= 0xE8 for i in (0,2,4))
        for v in self.rows:
            if v['selectable'] and v['id'] != 'Blue':
                for stop in v['background']:
                    self.assertFalse(near_white(stop), (v['id'], stop))
            if v['selectable']:
                for stop in v['night']['background']:
                    self.assertFalse(near_white(stop), (v['id'], stop))
        white=next(v for v in self.rows if v['id']=='MonoBlue')
        self.assertFalse(white['selectable'])
        picks = self.catalog['picker']
        # Exactly six member icons (Bobby + five members); every legacy
        # alias stays registered but unselectable, accent-free.
        self.assertEqual(picks, ['Blue','Kirana','Aluna','Naya','Keira','Gold'])
        self.assertEqual({v['id'] for v in self.rows if v['selectable']},set(picks))
        self.assertEqual(sum(v['accent']=='MaterialYou' for v in self.rows),0)
        self.assertEqual(sum(v['accent'] is not None for v in self.rows),6)
        self.assertEqual({v['id']:v['accent'] for v in self.rows if v['accent']},
            {'Blue':'Samudra','Kirana':'BenangMerah','Aluna':'Matahari',
             'Naya':'Glasier','Keira':'RuangHijau','Gold':'CahayaPersik'})
        self.assertEqual(next(v['background'][0] for v in self.rows if v['id']=='Sarah'),'2948B8')
        self.assertEqual(next(v['background'][0] for v in self.rows if v['id']=='Kirana'),'E63A2E')
        self.assertEqual(next(v['background'][0] for v in self.rows if v['id']=='Aluna'),'131A3A')
        self.assertEqual(next(v['background'][0] for v in self.rows if v['id']=='Naya'),'8195E7')
        self.assertEqual(next(v['background'][0] for v in self.rows if v['id']=='Keira'),'FF7A66')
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
                    self.assertTrue((RES/'drawable'/f'{ref}.xml').exists() or (RES/'drawable-nodpi'/f'{ref}.webp').exists())
                if row['selectable']:
                    # Raster soft-depth hasil generate, bukan vektor manual.
                    self.assertTrue((RES/'drawable-nodpi'/f"{row['resource']}_foreground.webp").exists())
                    continue
                fg=ElementTree.parse(RES/'drawable'/f"{row['resource']}_foreground.xml")
                paths=fg.findall('path')
                self.assertEqual(len(paths),1)
                d=[path.get(A+'pathData') for path in paths]
                if expected is None: expected=d[0]
                self.assertEqual(d[0],expected)
                coords=[float(x) for path in d for x in re.findall(r'(?:M|A[^Z]*?)(\d+\.\d+),(\d+\.\d+)',path) for x in x]
                self.assertGreaterEqual(min(coords),14)
                self.assertLessEqual(max(coords),87)
                self.assertTrue(all(path.get(A+'strokeColor') is None for path in paths))

    def test_system_dark_qualifiers_keep_same_geometry_and_alias(self):
        night_dir=RES/'drawable-night'
        chosen=[v for v in self.rows if v['night'] is not None]
        self.assertEqual(len(chosen),20)
        expected=set()
        aapt="{http://schemas.android.com/aapt}"
        def paint(root):
            return [(g.get(A+'startColor'),g.get(A+'endColor')) for g in root.findall('.//gradient')]
        for v in chosen:
            with self.subTest(icon=v['id']):
                fg=v['resource']+'_foreground'
                bg=v['backgroundResource']
                paints=[]
                for name in (fg,bg):
                    if v['selectable'] and name==fg:
                        expected.add(name+'.webp')
                        self.assertTrue((night_dir/f'{name}.webp').exists())
                        continue
                    expected.add(name+'.xml')
                    light=ElementTree.parse(RES/'drawable'/f'{name}.xml').getroot()
                    dark=ElementTree.parse(night_dir/f'{name}.xml').getroot()
                    self.assertEqual([p.get(A+'pathData') for p in light.findall('path')],
                                     [p.get(A+'pathData') for p in dark.findall('path')])
                    paints.append((paint(light),paint(dark)))
                # At least one layer must change at night; the blue default
                # keeps its petals and deepens only the field.
                self.assertTrue(any(light!=dark for light,dark in paints))
                bg_xml=ElementTree.parse(night_dir/f'{bg}.xml').getroot()
                self.assertEqual(paint(bg_xml),[tuple('#'+c for c in v['night']['background'])])
                if not v['selectable']:
                    fg_xml=ElementTree.parse(night_dir/f'{fg}.xml').getroot()
                    expected_paint=[('#'+v['night']['petals'][0][0], '#'+v['night']['petals'][-1][1])]
                    self.assertEqual(paint(fg_xml),expected_paint)
        self.assertEqual({p.name for p in night_dir.glob('ic_launcher*.*')},expected)
        self.assertEqual(len(expected),40)
        appearance={'Blue','Spectrum','Nebula','Aurora','MonoAomori','Coral','Ink','Eclipse','Color01','Color02','Color05','Color07','WhiteColor09','MonoBlue','Gold','Sarah','Kirana','Aluna','Naya','Keira'}
        self.assertEqual({v['id'] for v in chosen},appearance)

    def test_fixed_appearance_aliases_are_not_night_qualified(self):
        chosen = [v for v in self.rows if v['night'] is not None]
        fixed = self.aliases[41:]
        self.assertEqual(len(fixed),40)
        for v, mode, alias in zip(
            [v for v in chosen for _ in range(2)], ['Light','Dark']*20, fixed
        ):
            with self.subTest(icon=v['id'], mode=mode):
                self.assertEqual(alias.get(A+'name'),'.RayaLauncher'+v['id']+mode)
                self.assertEqual(alias.get(A+'enabled'),'false')
                self.assertEqual(alias.get(A+'targetActivity'),'.MainActivity')
                name = v['resource']+'_fixed_'+mode.lower()
                self.assertEqual(alias.get(A+'icon'),'@mipmap/'+name)
                icon=ElementTree.parse(RES/'mipmap-anydpi-v26'/f'{name}.xml')
                for layer,auto in [('foreground',v['resource']+'_foreground'),('background',v['backgroundResource'])]:
                    resource=name+'_'+layer
                    self.assertEqual(icon.find(layer).get(A+'drawable'),'@drawable/'+resource)
                    if v['selectable'] and layer=='foreground':
                        self.assertTrue((RES/'drawable-nodpi'/f'{resource}.webp').exists())
                        continue
                    source=RES/('drawable' if mode=='Light' else 'drawable-night')/f'{auto}.xml'
                    self.assertEqual(source.read_bytes(),(RES/'drawable'/f'{resource}.xml').read_bytes())
                    self.assertFalse((RES/'drawable-night'/f'{resource}.xml').exists())
        self.assertEqual(self.catalog['appearanceModes'],['Auto','Light','Dark'])

    def test_default_icon_surfaces_and_no_legacy_png(self):
        app=ElementTree.parse(MANIFEST).find('./application')
        self.assertEqual(app.get(A+'icon'),'@mipmap/ic_launcher')
        self.assertEqual(app.get(A+'roundIcon'),'@mipmap/ic_launcher_round')
        round_icon=ElementTree.parse(RES/'mipmap-anydpi-v26/ic_launcher_round.xml')
        self.assertEqual(round_icon.find('background').get(A+'drawable'),'@drawable/ic_launcher_background')
        self.assertEqual(round_icon.find('foreground').get(A+'drawable'),'@drawable/ic_launcher_foreground')
        # minSdk 30 > 26, so adaptive XML is the only launcher surface;
        # a stray legacy PNG density would silently diverge from it.
        legacy=[str(p) for p in RES.glob('mipmap-*/ic_launcher*.png')]
        self.assertEqual(legacy,[])

    def test_picker_accent_binding_and_legacy(self):
        section=SETTINGS.read_text().split('private fun LauncherIconSetting(')[1].split('private fun ThemePreviewCarousel')[0]
        self.assertIn('RayaLauncherIcon.curatedEntries',section)
        self.assertIn('if (!failed && selection.icon == icon) icon.accentFor',section)
        self.assertIn('?.let(onAccent)',section)
        # Alias tidak pernah diterapkan selagi UI di depan (HyperOS
        # mengeluarkan aplikasi): picker mengantre, MainActivity.onStop
        # menjadwalkan penerapan bertahap sesudah benar-benar di latar
        # dan onStart membatalkannya bila pengguna kembali cepat.
        # Menerapkan seketika di onStop mematikan alias root task yang
        # masih hidup dan ketukan ikon berikutnya gagal sekali.
        self.assertIn('icon.enqueue(context, LauncherIconAppearance.Light)',section)
        self.assertNotIn('.set(context',section)
        main=(ROOT/'app/src/main/java/com/limaraya/raya/MainActivity.kt').read_text()
        self.assertEqual(main.count('RayaLauncherIcon.scheduleApplyPending(this, isChangingConfigurations)'),1)
        self.assertEqual(main.count('RayaLauncherIcon.cancelScheduledApply()'),1)
        self.assertNotIn('RayaLauncherIcon.applyPending(this)',main)
        self.assertIn('override fun onStop()',main)
        self.assertIn('override fun onStart()',main)
        for source in (ROOT/'app/src/main/java').rglob('*.kt'):
            if source.name=='RayaLauncherIcon.kt':
                continue
            text=source.read_text()
            self.assertNotIn('setComponentEnabledSetting',text,str(source))
            self.assertNotIn('.set(context, LauncherIconAppearance',text,str(source))
        self.assertIn('RayaLauncherArtwork(icon, Modifier.size(52.dp), LauncherIconAppearance.Light)',section)
        self.assertEqual(section.count('LauncherIconCarousel(choices'), 1)
        self.assertNotIn('SingleChoiceSegmentedButtonRow',section)
        self.assertNotIn('LauncherIconAppearance.entries',section)
        self.assertNotIn('setTheme(',section)
        self.assertNotIn('LauncherIconCategory.entries',section)

if __name__=='__main__':
    unittest.main()
