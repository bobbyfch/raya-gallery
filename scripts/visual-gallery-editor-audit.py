#!/usr/bin/env python3
"""Extended real-emulator editor and details checks; only a synthetic QA library.

This supplements, never replaces, visual-gallery-smoke.py. The report captures
actual screenshots and accessibility XML. It fails on unexpected missing
targets and separately verifies one original-preserving JPEG export.
"""
import argparse
import hashlib
import importlib.util
import json
import re
import sys
import time
from pathlib import Path

spec = importlib.util.spec_from_file_location("visual_gallery_smoke", Path(__file__).with_name("visual-gallery-smoke.py"))
smoke = importlib.util.module_from_spec(spec)
sys.modules[spec.name] = smoke
spec.loader.exec_module(smoke)
adb = smoke.adb
Reporter = smoke.Reporter
SmokeError = smoke.SmokeError

def tap(reporter, *labels):
    node, root = reporter.wait(*labels, click=True, seconds=12)
    x1, y1, x2, y2 = smoke.action_bounds(node, root, *smoke.display_config())
    adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
    time.sleep(.6)

def tap_editor_strip(reporter, strip_labels, *labels):
    # Locate the actual horizontally scrolling strip by its semantic children.
    dock_labels = set(strip_labels)
    for attempt in range(5):
        try:
            node, _ = reporter.wait(*labels, click=True, seconds=5)
            x1,y1,x2,y2 = smoke.check_bounds(node, *smoke.display_config(), click=True)
            adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
            time.sleep(.6)
            return
        except SmokeError:
            if attempt == 4 or not reporter.last_xml:
                raise
            root = smoke.ET.fromstring(reporter.last_xml)
            dock = []
            for node in root.iter("node"):
                if node.get("package") != smoke.PKG or node.get("scrollable") != "true":
                    continue
                visible = {label for child in node.iter("node") for label in smoke.exact_labels(child)}
                if len(visible & dock_labels) >= 2:
                    dock.append(node)
            if len(dock) != 1:
                raise SmokeError("Could not identify one semantic editor dock")
            x1,y1,x2,y2 = smoke.check_bounds(dock[0], *smoke.display_config())
            y = (y1+y2)//2
            adb("shell", "input", "swipe", str(x1+(x2-x1)*4//5), str(y),
                str(x1+(x2-x1)//5), str(y), "350")
            time.sleep(.5)
    raise SmokeError(f"Could not access editor tab {labels}")

def tap_editor_tab(reporter, *labels):
    tap_editor_strip(reporter, {"Presets", "Preset", "Light", "Cahaya", "Color", "Warna",
                                "Effects", "Efek", "Crop", "Potong"}, *labels)

def tap_grade_tab(reporter, *labels):
    tap_editor_strip(reporter, {"Balance", "Keseimbangan", "Split tone", "Rona terpisah", "HSL"}, *labels)

def assert_action(reporter, *labels):
    node, _ = reporter.wait(*labels, click=True, seconds=10)
    return smoke.check_bounds(node, *smoke.display_config(), click=True)


def assert_editor_preview(reporter):
    """The synthetic media are square; don't silently stretch or shrink the
    preview to make room for an empty inspector. Measure the real semantics
    rectangle rather than estimating from physical device dimensions."""
    node, _ = reporter.wait("Photo preview", "Pratinjau foto", seconds=15)
    w, h, density = smoke.display_config()
    x1, y1, x2, y2 = smoke.check_bounds(node, w, h, density)
    width_dp, height_dp = (x2 - x1) * 160 / density, (y2 - y1) * 160 / density
    if abs(width_dp - height_dp) > 2:
        raise SmokeError(f"Square fixture preview distorted: {width_dp:.1f}×{height_dp:.1f}dp")
    if min(width_dp, height_dp) < 72:
        raise SmokeError(f"Preview starved: {width_dp:.1f}×{height_dp:.1f}dp")
    if w < h and h * 160 / density >= 750 and w * 160 / density >= 380:
        if height_dp < min(w * 160 / density - 12, 300):
            raise SmokeError(f"Tall phone preview unnecessarily small: {height_dp:.1f}dp")
    return {"bounds": [x1, y1, x2, y2], "size_dp": [width_dp, height_dp]}


def assert_grain_slider_reachable(reporter):
    # Large-font/short-landscape panels intentionally scroll. Verify the actual
    # precise-value control can be reached without dragging across the photo.
    labels = ("Set Grain · Amount precisely · 0%", "Atur Grain · Intensitas dengan presisi · 0%")
    reporter.reveal_in_form(*labels)
    for _ in range(4):
        root = reporter.dump()
        detail = smoke.find_node(root, ("Detail",), click=True)
        if detail is not None:
            try:
                smoke.check_bounds(detail, *smoke.display_config(), click=True)
                return
            except SmokeError:
                pass
        x1, y1, x2, y2 = smoke.form_scroll_bounds(root, *smoke.display_config())
        x = (x1 + x2) // 2
        travel = y2 - y1
        adb("shell", "input", "swipe", str(x), str(y1 + travel//5), str(x), str(y1 + travel*4//5), "350")
        time.sleep(.4)
    raise SmokeError("Unable to restore editor panel to its top")


def assert_workspace_removed(reporter):
    tap(reporter, "More", "Lainnya")
    tree = reporter.dump()
    for node in tree.iter("node"):
        if any(label.startswith(("Workspace ·", "Area kerja ·", "Resize editor workspace",
                                 "Ubah ukuran area kerja editor")) for label in smoke.exact_labels(node)):
            raise SmokeError("Redundant workspace choice still present")
    reporter.back()

def write_issue(reporter, name, error):
    if reporter.last_xml:
        (reporter.out / f"{name}-failure.xml").write_bytes(reporter.last_xml)
    (reporter.out / f"{name}-failure.txt").write_text(str(error))
    try:
        data = adb("exec-out", "screencap", "-p", binary=True)
        if data.startswith(b"\x89PNG\r\n\x1a\n"):
            (reporter.out / f"{name}-failure.png").write_bytes(data)
    except Exception:
        pass

def open_photo(reporter):
    smoke.start_moments(reporter)
    photo = smoke.tap_synthetic_photo(reporter)
    reporter.wait("Edit", "Edit foto", click=True, seconds=20)
    return photo

def open_editor(reporter):
    photo = open_photo(reporter)
    reporter.capture("01-viewer", "Edit", "Edit foto")
    tap(reporter, "Edit", "Edit foto")
    reporter.wait("Close editor", "Tutup editor", seconds=25)
    reporter.wait("Compare with original", "Bandingkan dengan foto asli", seconds=20)
    return photo

def editor(reporter, full):
    open_editor(reporter)
    reporter.capture("02-presets", "Presets", "Preset")
    if full:
        tap(reporter, "Browse and search presets", "Jelajahi dan cari preset")
        reporter.capture("03-camera-lab", "Camera Lab", "Lab Kamera")
        reporter.back()
    tap_editor_tab(reporter, "Light", "Cahaya")
    reporter.capture("04-light", "Exposure", "Eksposur")
    tap(reporter, "Curves", "Kurva")
    reporter.capture("05-curves", "RGB")
    tap_editor_tab(reporter, "Color", "Warna")
    reporter.capture("06-color", "Color", "Warna")
    # Direct grading tabs replace nested Color grading -> Split tone/HSL.
    tap_grade_tab(reporter, "Split tone", "Rona terpisah")
    reporter.capture("07-color-grading", "Shadows", "Bayangan")
    tap_grade_tab(reporter, "HSL")
    reporter.capture("08-hsl", "Red", "Merah")
    tap_editor_tab(reporter, "Effects", "Efek")
    reporter.capture("09-effects", "Effects", "Efek")
    preview = assert_editor_preview(reporter)
    reporter.assert_label("Grain")
    assert_grain_slider_reachable(reporter)
    # On a tall phone, the exact reported regression is actionable without
    # vertical scrolling: named grain controls and (non-starved) live preview.
    w, h, density = smoke.display_config()
    if w < h and h * 160 / density >= 750 and w * 160 / density >= 380:
        reporter.assert_label("Grain · Amount", "Grain · Intensitas")
        tap(reporter, "Size", "Ukuran")
        reporter.assert_label("Grain · Size", "Grain · Ukuran")
        reporter.capture("09b-grain-size", "Grain · Size", "Grain · Ukuran")
        assert_editor_preview(reporter)
    (reporter.out / "editor-preview.json").write_text(json.dumps(preview, indent=2))
    if full:
        assert_workspace_removed(reporter)
    tap(reporter, "Detail")
    reporter.capture("10-detail", "Sharpness", "Tajam")
    tap_editor_tab(reporter, "Crop", "Potong")
    reporter.capture("11-crop", "Crop", "Potong")
    tap(reporter, "Export", "Ekspor")
    reporter.capture("12-export", "Save a copy", "Simpan salinan")
    assert_action(reporter, "Save", "Simpan")
    reporter.back()
    if full:
        tap(reporter, "Auto Enhance", "Sempurnakan otomatis")
        reporter.capture("13-auto", "Auto Enhance", "Sempurnakan otomatis")
        reporter.back()

def details(reporter):
    name = open_photo(reporter)
    tap(reporter, "Info", "Detail", "Informasi")
    # Filename exists in the inspector independently of date or locale.
    reporter.capture("14-info", "File options", "Opsi file")
    reporter.assert_label("Added · " + name, "Captured · " + name,
                          "Ditambahkan · " + name, "Diambil · " + name)
    tap(reporter, "File options", "Opsi file")
    reporter.capture("14b-file-options", "Copy file name", "Salin nama berkas")
    reporter.back()
    # Do not send a second Back while the first popup is still animating.
    reporter.wait_absent("Copy file name", "Salin nama berkas")
    reporter.assert_label("File options", "Opsi file")
    # Intentionally do not edit the original, enable Vault, or expose secure content.
    reporter.back()
    reporter.wait_absent("File options", "Opsi file")
    reporter.assert_label("Info", "Detail", "Informasi")
    # Repeat the historical crash path without recreating the process. Verify
    # each Back separately, plus the explicit X control; never retry a missed
    # Back blindly or treat a still-open sheet as a pass.
    for _ in range(3):
        tap(reporter, "Info", "Detail", "Informasi")
        reporter.assert_label("File options", "Opsi file")
        reporter.back()
        reporter.wait_absent("File options", "Opsi file")
        reporter.assert_label("Info", "Detail", "Informasi")
    tap(reporter, "Info", "Detail", "Informasi")
    reporter.tap("Close", "Tutup", described=True)
    reporter.wait_absent("File options", "Opsi file")
    reporter.assert_label("Edit", "Edit foto")

def screenshot_browsing(reporter):
    smoke.start_moments(reporter)
    tap(reporter, "Albums", "Album")
    reporter.capture("15-albums", "Album-000")
    tap(reporter, "Album-000")
    reporter.capture("16-album-detail", "Album-000")
    smoke.start_moments(reporter)
    tap(reporter, "Search", "Cari")
    reporter.capture("17-search", "Recently added", "Baru disimpan")
    tap(reporter, "Filters", "Filter")
    reporter.capture("18-search-filters", "Photos", "Foto")
    smoke.start_moments(reporter)
    tap(reporter, "You", "Kamu")
    reporter.capture("19-you", "You", "Kamu")
    tap(reporter, "Profile and shortcuts", "Profil dan pintasan")
    smoke.reveal_action(reporter, "Settings", "Pengaturan")
    reporter.wait_resource("raya-profile-drawer")
    reporter.capture("19b-profile-drawer", "Settings", "Pengaturan")
    tap(reporter, "Settings", "Pengaturan")
    reporter.wait_absent(resource_id="raya-profile-drawer")
    reporter.capture("20-settings", "Settings", "Pengaturan")
    smoke.reveal_action(reporter, "Appearance", "Tampilan")
    tap(reporter, "Appearance", "Tampilan")
    reporter.capture("21-appearance", "Appearance", "Tampilan")
    smoke.start_moments(reporter)
    tap(reporter, "You", "Kamu")
    smoke.reveal_action(reporter, "Vault", "Brankas")
    tap(reporter, "Vault", "Brankas")
    # FLAG_SECURE must remain effective; don't capture a private canvas.
    reporter.assert_label("Create a Vault PIN", "Buat PIN Brankas")
    (reporter.out / "22-vault-pin-structure.xml").write_bytes(reporter.last_xml)
    reporter.back()
    smoke.start_moments(reporter)
    tap(reporter, "You", "Kamu")
    smoke.reveal_action(reporter, "Trash", "Sampah")
    tap(reporter, "Trash", "Sampah")
    reporter.capture("23-trash", "Trash", "Sampah")

def layout(out, name, full):
    reporter = Reporter(out / name)
    errors = []
    for label, func in [("editor", lambda: editor(reporter, full)),
                        ("details", lambda: details(reporter))] + ([("browse", lambda: screenshot_browsing(reporter))] if full else []):
        try:
            func()
        except Exception as exc:
            errors.append({"step": label, "error": str(exc)})
            write_issue(reporter, label, exc)
    (reporter.out / "issues.json").write_text(json.dumps(errors, indent=2))
    return errors

def chrome_probe(out):
    """Exercise both opaque themes and scroll reversal; not a GPU benchmark."""
    smoke.set_display(780, 1688, 320)
    for theme, label in [("no", "light"), ("yes", "dark")]:
        smoke.set_appearance(theme, 1.0)
        reporter = Reporter(out / "chrome" / label)
        try:
            smoke.start_moments(reporter)
            reporter.capture("01-moments", "Moments", "Momen")
            w, h, density = smoke.display_config()
            # Require the first gesture to really hide the header before
            # sending the reversing contact. The old nav-label check was
            # true even at the initial scroll position on slow emulators.
            adb("shell", "input", "touchscreen", "swipe", str(w//2), str(h*72//100),
                str(w//2), str(h*28//100), "850")
            reporter.wait_absent("Moments options", "Tampilan Momen", seconds=40)
            reporter.capture("02-scroll", "Albums", "Album")
            y = h * 44 // 100
            adb("shell", "input", "touchscreen", "swipe", str(w//2), str(y), str(w//2),
                str(y + int(36 * density / 160)), "650")
            reporter.capture("03-reverse-overlay", "Moments options", "Tampilan Momen")
        except Exception as exc:
            write_issue(reporter, "chrome", exc)
            raise

def source_hash(path):
    data = adb("exec-out", "cat", path, binary=True)
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise SmokeError("Synthetic source is not a valid PNG")
    return hashlib.sha256(data).hexdigest()

def exported_rows():
    return adb("shell", 'content query --uri content://media/external/images/media --projection _display_name:mime_type:width:height:_size:is_pending --where "relative_path=\'Pictures/Raya/\'"')

def validate_export_rows(rows):
    row_lines = [line for line in rows.splitlines() if line.startswith("Row:")]
    named_rows = [line for line in row_lines if re.search(r"_display_name=raya-edit-\d+\.jpg\b", line)]
    if len(named_rows) != 1 or len(row_lines) != 1:
        raise SmokeError("Exactly one newly created export row expected")
    row = named_rows[0]
    name = re.search(r"_display_name=(raya-edit-\d+\.jpg)\b", row)[1]
    if "mime_type=image/jpeg" not in row or not re.search(r"\bis_pending=0(?:,|$)", row):
        raise SmokeError("Named export row is not a finalized JPEG")
    for col in ("width", "height", "_size"):
        m = re.search(rf"\b{col}=(\d+)(?:,|$)", row)
        if not m or int(m[1]) <= 0:
            raise SmokeError(f"Export missing valid {col}")
    return name


def export_once(out, expected):
    # Last test only; don't pollute corpus for earlier visual tests.
    smoke.ensure_disposable(expected)
    smoke.set_display(780, 1688, 320)
    smoke.set_appearance("no", 1.0)
    reporter = Reporter(out / "export-proof")
    name = open_editor(reporter)
    index = int(name.removeprefix("Photo-").removesuffix(".png"))
    source_path = f"/sdcard/Pictures/RayaSynthetic/Album-{index // 1000:03}/{name}"
    before = source_hash(source_path)
    if "raya-edit-" in exported_rows():
        raise SmokeError("Export proof requires a clean output folder")
    # Apply a real non-original look, then save an independent copy.
    tap(reporter, "Kodak Portra 400")
    tap(reporter, "Export", "Ekspor")
    reporter.capture("save-options", "Save a copy", "Simpan salinan")
    tap(reporter, "Save", "Simpan")
    end = time.monotonic() + 45
    while time.monotonic() < end:
        rows = exported_rows()
        try:
            output_name = validate_export_rows(rows)
            break
        except SmokeError:
            time.sleep(1)
    else:
        raise SmokeError("No finalized edited copy appeared in MediaStore")
    output_name = validate_export_rows(rows)
    output_data = adb("exec-out", "cat", f"/sdcard/Pictures/Raya/{output_name}", binary=True)
    if not output_data.startswith(b"\xff\xd8") or not output_data.endswith(b"\xff\xd9"):
        raise SmokeError("Export is not a complete JPEG")
    after = source_hash(source_path)
    if before != after:
        raise SmokeError("Source bytes changed")
    (reporter.out / "result.json").write_text(json.dumps({
        "PASS": True, "original": name, "sha256_before": before,
        "sha256_after": after, "output": output_name,
        "output_sha256": hashlib.sha256(output_data).hexdigest(),
        "output_bytes": len(output_data), "media_store": rows.strip(),
        "limits": "JPEG creation+original integrity only; not pixel-identical preview/export or RAW/HDR proof",
    }, indent=2))
    (reporter.out / "edited-copy.jpg").write_bytes(output_data)

def self_test():
    smoke.self_test()
    row = "Row: 0 _display_name=raya-edit-123.jpg, mime_type=image/jpeg, width=96, height=96, _size=1024, is_pending=0"
    assert validate_export_rows(row) == "raya-edit-123.jpg"
    for bad in ("No result found.", row.replace("is_pending=0", "is_pending=1"), row.replace("width=96", "width=0"), row + "\n" + row, row.replace("is_pending=0", "is_pending=1") + "\n" + row.replace("raya-edit-123.jpg", "unrelated.jpg")):
        try:
            validate_export_rows(bad)
        except SmokeError:
            continue
        raise AssertionError("Invalid export row accepted")
    print("PASS: exact one finalized JPEG row; pending/duplicate/invalid rejected")

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, nargs="?")
    parser.add_argument("--count", type=int, choices=[100, 1000, 5000, 10000, 25000, 50000, 100000], default=100)
    parser.add_argument("--self-test", action="store_true")
    parser.add_argument("--suite", choices=["all", "phone", "wide"], default="all")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    if args.output is None:
        parser.error("output directory required")
    smoke.ensure_disposable(args.count)
    args.output.mkdir(parents=True, exist_ok=False)
    night = smoke.night_mode()
    scale = adb("shell", "settings", "get", "system", "font_scale").strip()
    errors = []
    try:
        for name, w, h, density, theme, fs, full in [
            ("phone-320dp", 640, 1136, 320, "no", 1.0, True),
            ("phone-390dp", 780, 1688, 320, "no", 1.0, False),
            ("landscape-320dp", 1136, 640, 320, "no", 1.0, True),
            ("tablet-1280dp", 1600, 1200, 200, "no", 1.0, True),
            ("phone-320dp-dark", 640, 1136, 320, "yes", 1.0, False),
            ("phone-320dp-font-200", 640, 1136, 320, "no", 2.0, False),
        ]:
            if args.suite == "phone" and (name.startswith("landscape") or name.startswith("tablet")): continue
            if args.suite == "wide" and not (name.startswith("landscape") or name.startswith("tablet")): continue
            smoke.set_display(w, h, density)
            smoke.set_appearance(theme, fs)
            errors.extend({"layout": name, **error} for error in layout(args.output, name, full))
        if args.suite != "wide":
            try:
                chrome_probe(args.output)
            except Exception as exc:
                errors.append({"step": "chrome", "error": str(exc)})
            try:
                export_once(args.output, args.count)
            except Exception as exc:
                errors.append({"step": "export-proof", "error": str(exc)})
        (args.output / "issues.json").write_text(json.dumps(errors, indent=2))
    finally:
        try:
            smoke.restore_appearance(night, scale)
        finally:
            try:
                adb("shell", "wm", "size", "reset")
            finally:
                adb("shell", "wm", "density", "reset")
    if errors:
        raise SmokeError(f"Extended QA has {len(errors)} incomplete checks; review issues.json and captured states")
    print("Extended editor and details QA captured; inspect visual evidence. JPEG proof completed.")

if __name__ == "__main__":
    main()
