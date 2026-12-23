#!/usr/bin/env python3
"""Static source and license integrity guard for offline About."""
from pathlib import Path
import hashlib
import re
import unittest
ROOT = Path(__file__).resolve().parents[1]
KOTLIN = ROOT / "app/src/main/java/com/limaraya/raya/feature/settings"
ASSETS = ROOT / "app/src/main/assets"
EXPECTED = {
    "CC-BY-SA-4.0.txt": "28a9529c7d0bb4dc51f4bf5c116a3d16ef247a052f7591466768ddf563fd1cf5",
    "CC0-1.0.txt": "a2010f343487d3f7618affe54f789f5487602331c0a8d03f49e9a7c547cf0499",
}

class AboutContentTest(unittest.TestCase):
    def test_all_native_documents_are_bundled_or_generated(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        for source, target in (("docs/CHANGELOG.md","release-notes.md"),("LICENSE","apache-2.0.txt")):
            self.assertTrue((ROOT / source).is_file())
            self.assertIn(f'rootProject.layout.projectDirectory.file("{source}")',gradle)
            self.assertIn(f'target.resolve("{target}")',gradle)
        self.assertIn('addGeneratedSourceDirectory(syncRayaAboutAssets, SyncRayaAboutAssets::outputDirectory)',gradle)
        document = (KOTLIN / "RayaAboutDocumentDialog.kt").read_text()
        for asset in re.findall(r'\("((?:licenses|film-stock)/[^"]+)"', document):
            self.assertTrue((ASSETS / asset).is_file(), asset)
        self.assertIn('context.assets.open(path)',document)

    def test_license_text_hashes(self):
        for file_name, expected in EXPECTED.items():
            with self.subTest(license=file_name):
                payload = (ASSETS / "licenses" / file_name).read_bytes()
                self.assertEqual(hashlib.sha256(payload).hexdigest(), expected)
                self.assertGreater(len(payload), 6000)

    def test_film_notice_contains_all_adapted_tables(self):
        notice = (ASSETS / "film-stock/NOTICE.md").read_text()
        rows = re.findall(r"^\| (FL-\d\d) \|.*?\x60([a-f0-9]{64})\x60 \|$",notice,re.M)
        self.assertEqual(len(rows),6)
        for code,sha in rows:
            table=(ASSETS/"film-stock"/f"{code.lower()}.rgb").read_bytes()
            self.assertEqual(hashlib.sha256(table).hexdigest(),sha)
        self.assertIn("Current builds no longer bundle these photos.",(ROOT/"docs/FILTER-PHOTO-CREDITS.md").read_text())

    def test_historical_photo_credits_are_repo_only(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        settings = (KOTLIN / "SettingsScreen.kt").read_text()
        documents = (KOTLIN / "RayaAboutDocumentDialog.kt").read_text()
        self.assertNotIn("photoCredits.set", gradle)
        self.assertIn('target.resolve("filter-photo-credits.md").delete()', gradle)
        self.assertNotIn("PhotoCredits", settings + documents)
        self.assertNotIn("Licenses and credits", settings + documents)
        self.assertNotIn("kredit-foto-filter", settings)
        for filename, sha in {
            "CC-BY-4.0.txt": "9ba9550ad48438d0836ddab3da480b3b69ffa0aac7b7878b5a0039e7ab429411",
            "CC-BY-2.0.txt": "f892996eb4b6f2e54241432ed67b743772224e191ba3a0ae595eb4feca3df4c5",
        }.items():
            self.assertFalse((ASSETS / "licenses" / filename).exists())
            self.assertEqual(hashlib.sha256((ROOT / "docs/licenses" / filename).read_bytes()).hexdigest(), sha)
        # The shipped CC BY-SA Film Lab adaptations still require attribution.
        self.assertTrue((ASSETS / "film-stock/NOTICE.md").is_file())
        self.assertTrue((ASSETS / "licenses/CC-BY-SA-4.0.txt").is_file())
        self.assertIn("../app/src/main/assets/film-stock/NOTICE.md", (ROOT / "docs/ABOUT-CONTENT.md").read_text())
        self.assertIn("docs/ABOUT-CONTENT.md", (ROOT / "README.md").read_text())

    def test_app_license_excludes_stack_and_component_index(self):
        documents = (KOTLIN / "RayaAboutDocumentDialog.kt").read_text()
        primary = documents.split("private fun LicenseIndex(", 1)[1].split("private fun DocumentDestination(", 1)[0]
        self.assertIn('DocumentDestination(RayaAboutPage.Apache', primary)
        self.assertNotIn("ThirdPartyNotices", documents)
        self.assertNotIn("Pemberitahuan pihak ketiga", documents)
        for term in ("Kotlin", "AndroidX", "FilmLab", "CalSans", "Phosphor", "Iconoir"):
            self.assertNotIn(term, primary)
        self.assertIn('t("App license", "Lisensi aplikasi")', documents)

    def test_about_opens_native_and_explicit_sources_only(self):
        settings = (KOTLIN/"SettingsScreen.kt").read_text()
        for page in ("Notes","Licenses"):
            self.assertIn(f"openAbout(RayaAboutPage.{page})",settings)
        self.assertIn("RayaAboutDocumentDialog(",settings)
        self.assertNotIn("raya-gallery/releases\"",settings)
        self.assertNotIn("FILTER-PHOTO-CREDITS.md",settings)
        self.assertNotIn("film-stock/NOTICE.md",settings)
        self.assertIn("Updater.checkStatus(context",settings)

if __name__ == "__main__":
    unittest.main()
