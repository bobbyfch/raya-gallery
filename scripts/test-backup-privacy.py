#!/usr/bin/env python3
"""Check both generations of Android backup rules without a device."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
XML = ROOT / "app/src/main/res/xml"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def excluded(section):
    return {(entry.get("domain"), entry.get("path")) for entry in section.findall("exclude")}


class BackupPrivacyTest(unittest.TestCase):
    def test_manifest_uses_both_rule_generations(self):
        app = ET.parse(ROOT / "app/src/main/AndroidManifest.xml").getroot().find("application")
        self.assertEqual(app.get(ANDROID + "fullBackupContent"), "@xml/backup_rules")
        self.assertEqual(app.get(ANDROID + "dataExtractionRules"), "@xml/data_extraction_rules")

    def test_user_photo_and_nonportable_vault_never_in_cloud(self):
        legacy = ET.parse(XML / "backup_rules.xml").getroot()
        cloud = ET.parse(XML / "data_extraction_rules.xml").getroot().find("cloud-backup")
        required = {("file", "vault/"), ("sharedpref", "raya_vault.xml"),
                    ("file", "profile/avatar.jpg"), ("file", "profile/avatar.jpg.bak"),
                    ("file", "profile/avatar.jpg.tmp")}
        self.assertEqual(cloud.get("disableIfNoEncryptionCapabilities"), "true")
        for section in (legacy, cloud):
            self.assertLessEqual(required, excluded(section))

    def test_device_transfer_keeps_committed_avatar_not_draft(self):
        transfer = ET.parse(XML / "data_extraction_rules.xml").getroot().find("device-transfer")
        paths = excluded(transfer)
        self.assertLessEqual({("file", "vault/"), ("sharedpref", "raya_vault.xml"),
                              ("file", "profile/avatar.jpg.bak"), ("file", "profile/avatar.jpg.tmp")}, paths)
        self.assertFalse(transfer.findall("include"), "An allowlist must preserve user settings deliberately")
        self.assertNotIn(("file", "profile/"), paths)
        self.assertNotIn(("file", "profile/avatar.jpg"), paths)


if __name__ == "__main__":
    unittest.main()
