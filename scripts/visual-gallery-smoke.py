#!/usr/bin/env python3
"""Opt-in synthetic-only emulator screenshots and deterministic accessibility navigation."""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

PKG = "com.limaraya.raya"
BOUNDS = re.compile(r"^\[(\d+),(\d+)\]\[(\d+),(\d+)\]$")
MONTHS_ID = ["Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des"]


class SmokeError(RuntimeError):
    pass


class OccludedAction(SmokeError):
    pass


class TransientDump(RuntimeError):
    pass


def adb(*args, timeout=30, binary=False):
    result = subprocess.run(["adb", *args], capture_output=True, timeout=timeout)
    if result.returncode:
        raise SmokeError(f"ADB {args[0]} failed: {result.stderr.decode(errors='replace')}")
    return result.stdout if binary else result.stdout.decode(errors="replace")


def bounds(node):
    match = BOUNDS.fullmatch(node.get("bounds", ""))
    if not match:
        raise SmokeError("UI target has invalid bounds")
    return tuple(map(int, match.groups()))


def exact_labels(node):
    result = set()
    for attr in ("text", "content-desc"):
        raw = node.get(attr, "")
        # Compose may merge a title and subtitle; match independent label
        # tokens only, never arbitrary substring or partial word matching.
        result.add(raw)
        result.update(token.strip() for token in re.split(r"\n|, ", raw) if token.strip())
    return result


def _ancestors(node, parent):
    while node in parent:
        node = parent[node]
        yield node


def find_node(root, labels, click=False, described=False):
    candidates = []
    exact_candidates = []
    parent = {child: node for node in root.iter() for child in node}
    for node in root.iter("node"):
        if node.get("package") != PKG or not (set(labels) & exact_labels(node)):
            continue
        if described and node.get("content-desc") not in labels:
            continue
        if click:
            target = node
            while target is not None and target.get("clickable") != "true":
                target = parent.get(target)
            if target is None or target.get("enabled") != "true":
                continue
        else:
            target = node
        if target not in candidates:
            candidates.append(target)
        if (node.get("text") in labels or node.get("content-desc") in labels) and target not in exact_candidates:
            exact_candidates.append(target)
    # A duplicated label in title and navigation is okay for assertions;
    # an ambiguous tap is not. Try the most precise full label first.
    if not click and len(candidates) > 1:
        # Prefer the actual screen heading over the similarly labeled tab.
        headings = [n for n in candidates if n.get("clickable") != "true" and
                    not any(p.get("clickable") == "true" for p in _ancestors(n, parent))]
        if headings:
            return headings[0]
    if click and len(candidates) > 1:
        # Prefer an actual exact child title over a token in another tile's subtitle.
        if len(exact_candidates) == 1:
            return exact_candidates[0]
        raise SmokeError(f"Ambiguous clickable UI target: {labels}")
    return candidates[0] if candidates else None


def check_bounds(node, width, height, density, click=False):
    x1, y1, x2, y2 = bounds(node)
    if not (0 <= x1 < x2 <= width and 0 <= y1 < y2 <= height):
        raise SmokeError(f"Visible node outside screen: {node.get('text') or node.get('content-desc')} {(x1,y1,x2,y2)}")
    # UIAutomator reports accessibility bounds, not the full expanded touch
    # region. Flag visibly small actionable nodes rather than claim audited
    # hit-area size; use 44dp as smoke floor, not an accessibility conformance test.
    if click and min(x2 - x1, y2 - y1) * 160 / density < 44:
        raise SmokeError(f"Small actionable node (<44dp visible accessibility bounds): {node.get('text') or node.get('content-desc')}")
    return x1, y1, x2, y2


def action_bounds(node, root, width, height, density):
    """Accessibility bounds may include nodes hidden beneath edge-to-edge chrome."""
    rect = check_bounds(node, width, height, density, click=True)
    x1, y1, x2, y2 = rect
    cx, cy = (x1+x2)//2, (y1+y2)//2
    parent = {child: item for item in root.iter() for child in item}
    # A scrollable gallery's children can be reported in the transparent
    # bottom bar / system navigation region even when not actually visible.
    # Only apply to scroll content; real navigation and modal actions are
    # not themselves scroll children. Use live app navigation bounds.
    if any(p.get("scrollable") == "true" for p in _ancestors(node, parent)):
        if cy >= height - int(48*density/160):
            raise OccludedAction("Action hidden under Android navigation; scroll to reveal")
        if cy < int(24*density/160):
            raise OccludedAction("Action hidden under Android status bar; scroll to reveal")
        for labels in (("Moments", "Momen"), ("Search", "Cari"), ("Tools", "Alat")):
            try:
                chrome = find_node(root, labels, click=True)
            except SmokeError:
                continue
            if chrome is None or chrome is node:
                continue
            a,b,c,d = bounds(chrome)
            # Bottom bar or leading navigation rail, not a content item.
            at_rail = width > height and a <= width*.15 and c <= width*.35 and d-b <= height*.45
            at_bottom = not at_rail and b >= height*.70 and c-a <= width*.45
            if (at_bottom and cy >= b) or (at_rail and a <= cx < c and b <= cy < d):
                raise OccludedAction("Action hidden under gallery navigation; scroll to reveal")
    return rect


def form_scroll_bounds(root, width, height, density):
    candidates = [n for n in root.iter("node")
                  if n.get("package") == PKG and n.get("scrollable") == "true"
                  and n.get("class") == "android.widget.ScrollView"]
    if len(candidates) != 1:
        raise SmokeError("Expected exactly one visible app form ScrollView")
    rect = check_bounds(candidates[0], width, height, density)
    if (rect[3] - rect[1]) * 160 / density < 72:
        raise SmokeError("Form viewport too short to safely scroll")
    return rect


def display_config():
    sizes = re.findall(r"(?:Physical|Override) size: (\d+)x(\d+)", adb("shell", "wm", "size"))
    densities = re.findall(r"(?:Physical|Override) density: (\d+)", adb("shell", "wm", "density"))
    if not sizes or not densities:
        raise SmokeError("Cannot read effective emulator display size/density")
    width, height = map(int, sizes[-1])
    return width, height, int(densities[-1])


def parse_main_pid(raw):
    if not re.fullmatch(r"[1-9][0-9]*", raw.strip()):
        raise SmokeError("Raya main process missing or ambiguous")
    return int(raw.strip())


def main_pid():
    return parse_main_pid(adb("shell", f"pidof {PKG} || true"))


class Reporter:
    def __init__(self, out):
        self.out = out
        out.mkdir(parents=True, exist_ok=False)
        self.steps = []
        self.last_xml = None
        self.pid = None

    def check_process(self):
        current = main_pid()
        if self.pid is not None and current != self.pid:
            raise SmokeError(f"Unexpected Raya process restart: {self.pid} -> {current}")
        self.pid = current

    def dump(self):
        self.check_process()
        dump_path = "/sdcard/raya-visual-smoke.xml"
        adb("shell", "rm", "-f", dump_path)
        result = adb("shell", "uiautomator", "dump", dump_path, timeout=30)
        if "dumped to:" not in result.lower():
            raise TransientDump("UIAutomator did not report a fresh dump")
        raw = adb("exec-out", "cat", dump_path, binary=True)
        self.last_xml = raw
        self.check_process()
        return ET.fromstring(raw)

    def wait(self, *labels, click=False, seconds=40, described=False):
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            try:
                root = self.dump()
                for alert in root.iter("node"):
                    if alert.get("package") == "android" and any(
                        "isn't responding" in label or "keeps stopping" in label
                        for label in exact_labels(alert) if "Raya Gallery" in label
                    ):
                        raise SmokeError("Android reported Raya Gallery ANR/crash")
                found = find_node(root, labels, click, described)
                if found is not None:
                    return found, root
            except (ET.ParseError, subprocess.TimeoutExpired, TransientDump):
                pass
            time.sleep(1)
        raise SmokeError(f"Expected UI target not visible: {labels}")

    def wait_resource(self, resource_id, seconds=10):
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            try:
                root = self.dump()
                nodes = [n for n in root.iter("node") if n.get("package") == PKG
                         and n.get("resource-id") == resource_id]
                if len(nodes) == 1:
                    return check_bounds(nodes[0], *display_config())
                if len(nodes) > 1:
                    raise SmokeError(f"Ambiguous UI resource: {resource_id}")
            except (ET.ParseError, subprocess.TimeoutExpired, TransientDump):
                pass
            time.sleep(.5)
        raise SmokeError(f"Expected UI resource not visible: {resource_id}")

    def wait_absent(self, *labels, seconds=15, resource_id=None):
        """Wait for an actual fresh hierarchy after a dismiss/navigation."""
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            try:
                root = self.dump()
                if resource_id:
                    present = any(n.get("package") == PKG and n.get("resource-id") == resource_id
                                  for n in root.iter("node"))
                else:
                    present = find_node(root, labels) is not None
                if not present:
                    return
            except (ET.ParseError, subprocess.TimeoutExpired, TransientDump):
                pass
            time.sleep(.5)
        raise SmokeError(f"UI did not dismiss: {resource_id or labels}")

    def wait_after_drawer(self, *labels, seconds=40):
        end = time.monotonic() + seconds
        while time.monotonic() < end:
            try:
                root = self.dump()
                drawer = any(n.get("package") == PKG and
                             n.get("resource-id") == "raya-profile-drawer"
                             for n in root.iter("node"))
                target = find_node(root, labels)
                if target is not None and not drawer:
                    return check_bounds(target, *display_config())
            except (ET.ParseError, subprocess.TimeoutExpired, TransientDump):
                pass
            time.sleep(.5)
        raise SmokeError(f"Drawer navigation did not expose destination without stale pane: {labels}")

    def assert_label(self, *labels):
        node, _ = self.wait(*labels)
        return check_bounds(node, *display_config())

    def tap(self, *labels, described=False):
        for attempt in range(4):
            node, root = self.wait(*labels, click=True, described=described)
            try:
                x1, y1, x2, y2 = action_bounds(node, root, *display_config())
                break
            except OccludedAction:
                if attempt == 3:
                    raise
                self.swipe()
        adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
        time.sleep(.6)
        self.check_process()

    def swipe(self):
        w, h, _ = display_config()
        adb("shell", "input", "swipe", str(w//2), str(h*72//100), str(w//2), str(h*32//100), "300")
        time.sleep(.5)

    def reveal_in_form(self, *labels, attempts=5, click=True):
        # A short modal can contain a perfectly functional scrolling form.
        # Only swipe the one visible app ScrollView, never the sheet handle,
        # OS bar, or an underlying gallery. Re-check the exact target after
        # each movement and require a fully actionable accessibility bound.
        for attempt in range(attempts):
            try:
                node, _ = self.wait(*labels, click=click, seconds=7)
                return check_bounds(node, *display_config(), click=click)
            except SmokeError:
                if attempt + 1 == attempts or self.last_xml is None:
                    raise
                root = ET.fromstring(self.last_xml)
                box = form_scroll_bounds(root, *display_config())
                x1, y1, x2, y2 = box
                x = (x1 + x2) // 2
                travel = y2 - y1
                adb("shell", "input", "swipe", str(x), str(y1 + travel*4//5), str(x), str(y1 + travel//5), "450")
                time.sleep(.5)
        raise SmokeError(f"Could not reveal form target: {labels}")

    def tap_in_form(self, *labels):
        x1, y1, x2, y2 = self.reveal_in_form(*labels)
        adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
        time.sleep(.6)

    def capture(self, name, *labels):
        target, _ = self.wait(*labels)
        w, h, d = display_config()
        rect = check_bounds(target, w, h, d)
        (self.out / f"{name}.xml").write_bytes(self.last_xml)
        png = adb("exec-out", "screencap", "-p", binary=True)
        if not png.startswith(b"\x89PNG\r\n\x1a\n"):
            raise SmokeError("Screenshot was not a PNG")
        (self.out / f"{name}.png").write_bytes(png)
        self.steps.append({"capture": name, "label": labels, "bounds": rect, "display": [w,h,d]})
        (self.out / "steps.json").write_text(json.dumps(self.steps, indent=2))

    def back(self):
        adb("shell", "input", "keyevent", "4")
        time.sleep(.5)
        self.check_process()


def start_moments(reporter):
    activity = adb("shell", "cmd", "package", "resolve-activity", "--brief", "-a",
                   "android.intent.action.MAIN", "-c", "android.intent.category.LAUNCHER", PKG).strip().splitlines()[-1]
    if not activity.startswith(PKG + "/"):
        raise SmokeError("Could not resolve Raya launcher")
    if reporter.pid is not None:
        reporter.check_process()
    adb("shell", "am", "force-stop", PKG)
    reporter.pid = None  # explicit restart is the only reset boundary
    adb("shell", "am", "start", "-W", "-n", activity)
    # If an update/permission dialog is blocking the already-prepared QA app,
    # stop rather than pressing arbitrary buttons or bypassing the dialog.
    reporter.assert_label("Moments", "Momen")


def assert_tool_row_alignment(first, second):
    if first[0] != second[0] and abs(first[1] - second[1]) <= 1:
        if abs(first[3] - second[3]) > 1:
            raise SmokeError(f"Tool rows sharing a line have mismatched heights: {first}, {second}")


def reveal_rail_destination(reporter, *labels):
    w, h, density = display_config()
    for attempt in range(4):
        try:
            node, root = reporter.wait(*labels, click=True, seconds=5)
            action_bounds(node, root, w, h, density)
            return
        except SmokeError:
            if attempt == 3 or w <= h or reporter.last_xml is None:
                raise
            root = ET.fromstring(reporter.last_xml)
            rails = [n for n in root.iter("node") if n.get("package") == PKG
                     and n.get("scrollable") == "true"
                     and bounds(n)[0] == 0 and bounds(n)[2] <= w*.25]
            if len(rails) != 1:
                raise SmokeError("Could not locate the visible navigation rail")
            x1,y1,x2,y2 = bounds(rails[0])
            x = (x1+x2)//2
            adb("shell", "input", "swipe", str(x), str(y1+(y2-y1)*4//5),
                str(x), str(y1+(y2-y1)*2//5), "650")
            time.sleep(.5)


def smoke_tools_and_favorites(reporter, prefix):
    # Start from known root to avoid storage-dependent scroll positions.
    start_moments(reporter)
    reveal_rail_destination(reporter, "Tools", "Alat")
    reporter.tap("Tools", "Alat")
    # Compact landscape starts with only Organize rows visible.
    reveal_action(reporter, "Collage", "Kolase", attempts=11)
    reporter.capture(f"{prefix}-tools", "Collage", "Kolase")
    tile, root = reporter.wait("Collage", "Kolase", click=True)
    check_bounds(tile, *display_config(), click=True)
    # Side-by-side utility rows (landscape/expanded) must share one height.
    # Portrait is a single list column, so stacked rows are valid too.
    screenshot_tile = find_node(root, ("Long screenshot", "Screenshot panjang"), click=True)
    if screenshot_tile is not None:
        assert_tool_row_alignment(bounds(tile), bounds(screenshot_tile))
    # A real unique screen heading distinguishes an actual navigated surface
    # from the persistent bottom/rail tab label.
    start_moments(reporter)
    reporter.tap("You", "Kamu")
    reveal_action(reporter, "Favorites", "Favorit")
    reporter.tap("Favorites", "Favorit")
    reporter.capture(f"{prefix}-favorites", "No favorites yet", "Belum ada favorit")
    reporter.back()
    reporter.assert_label("You", "Kamu")


def visible_selectable_photos(root, w, h, density):
    names = dict.fromkeys(label for node in root.iter("node")
                          if node.get("package") == PKG
                          for label in exact_labels(node)
                          if re.fullmatch(r"Photo-\d{6}\.png", label))
    cells = []
    # Avoid partially occluded photos underneath the edge-attached bars.
    for name in names:
        node = find_node(root, (name,), click=True)
        if node is None or node.get("long-clickable") != "true":
            continue
        rect = bounds(node)
        if (0 <= rect[0] < rect[2] <= w and h * .2 <= rect[1] < rect[3] <= h * .78 and
            min(rect[2]-rect[0], rect[3]-rect[1]) * 160 / density >= 44):
            cells.append((name, rect))
    return sorted(cells, key=lambda cell: (cell[1][1], cell[1][0]))


def adjacent_photo_pair(cells):
    # Stay in one row: two adjacent cells allow us to assert exactly two
    # selections from one continuous horizontal hold+drag.
    for first, second in zip(cells, cells[1:]):
        a, b = first[1], second[1]
        if abs(a[1]-b[1]) <= 2 and b[0] >= a[2] and b[0] - a[2] <= 32:
            return first, second
    raise SmokeError("No fully visible adjacent synthetic photo pair")


def photo_is_marked(root, name):
    target = find_node(root, (name,), click=True)
    if target is None:
        return False
    for node in target.iter("node"):
        if node.get("selected") == "true" or node.get("checked") == "true":
            return True
        if exact_labels(node).intersection({"selected", "terpilih"}):
            return True
    return False


def smoke_drag_marking(reporter, prefix):
    pair = None
    for _ in range(5):
        root = reporter.dump()
        try:
            pair = adjacent_photo_pair(visible_selectable_photos(root, *display_config()))
            break
        except SmokeError:
            time.sleep(.6)
    if pair is None:
        raise SmokeError("No ready synthetic photo pair for drag marking")
    (start_name, start), (end_name, end) = pair
    # Start inside the trailing edge of the first tile, where the former
    # content-padding hit test could disagree with the actual held cell.
    x0 = start[2] - 1
    y0 = (start[1] + start[3]) // 2
    x1 = (end[0] + end[2]) // 2
    y1 = (end[1] + end[3]) // 2
    # AOSP input draganddrop sends DOWN, waits for long-press timeout, then
    # MOVE events and UP with the same pointer. Not two taps or a fresh swipe.
    adb("shell", "input", "touchscreen", "draganddrop",
        str(x0), str(y0), str(x1), str(y1), "850")
    reporter.capture(f"{prefix}-drag-marking", "2 selected", "2 terpilih")
    root = ET.fromstring(reporter.last_xml)
    if not all(photo_is_marked(root, name) for name in (start_name, end_name)):
        raise SmokeError(f"Marking count changed but actual held/target files not selected: {start_name}, {end_name}")
    # A second contact explicitly waits, then traverses small MOVE steps.
    # Start from an already-selected tile: holding must add, not erase.
    points = [(x1, y1), ((x0+x1)//2, y1+2), (x0, y0)]
    proc = subprocess.run(["python3", str(Path(__file__).with_name("marking-hold-stroke.py")),
        *(f"{x},{y}" for x,y in points)], capture_output=True, timeout=45)
    if proc.returncode:
        raise SmokeError("Continuous hold fixture failed: " + proc.stderr.decode(errors="replace"))
    reporter.capture(f"{prefix}-held-stroke", "2 selected", "2 terpilih")
    root = ET.fromstring(reporter.last_xml)
    if not all(photo_is_marked(root, name) for name in (start_name, end_name)):
        raise SmokeError("Second marking stroke did not preserve the selection")
    # A short tap remains available in selection mode after lifting.
    reporter.tap(start_name)
    reporter.capture(f"{prefix}-tap-marking", "1 selected", "1 terpilih")
    root = ET.fromstring(reporter.last_xml)
    if photo_is_marked(root, start_name) or not photo_is_marked(root, end_name):
        raise SmokeError("Single tap did not toggle the held photo")
    reporter.tap("Close selection", "Tutup seleksi")
    # Explicit close must clear marking before a fresh contact.
    root = reporter.dump()
    if any(photo_is_marked(root, name) for name in (start_name, end_name)):
        raise SmokeError("Close selection left marked synthetic photos")


def tap_synthetic_photo(reporter, exclude=()):
    # Compose publishes the name on a nonclickable child; find_node resolves
    # the actual actionable ancestor, exactly as for other merged semantics.
    for attempt in range(5):
        root = reporter.dump()
        names = dict.fromkeys(label for node in root.iter("node")
                              if node.get("package") == PKG
                              for label in exact_labels(node)
                              if re.fullmatch(r"Photo-\d{6}\.png", label) and label not in exclude)
        for name in names:
            node = find_node(root, (name,), click=True)
            if node is None:
                continue
            try:
                x1,y1,x2,y2 = action_bounds(node, root, *display_config())
            except SmokeError:
                continue
            adb("shell", "input", "tap", str((x1+x2)//2), str((y1+y2)//2))
            return name
        time.sleep(1)
    raise SmokeError("No selectable synthetic photo")


def smoke_local_pickers(reporter):
    # The only files in the QA emulator are synthetic corpus rows.
    for label, localized, picker, picker_id in (
        ("Collage", "Kolase", "Choose photos", "Pilih foto"),
        ("Long screenshot", "Screenshot panjang", "Choose screenshots", "Pilih screenshot"),
    ):
        start_moments(reporter)
        reporter.tap("Tools", "Alat")
        for attempt in range(6):
            try:
                tile, root = reporter.wait(label, localized, click=True, seconds=5)
                action_bounds(tile, root, *display_config())
                break
            except SmokeError:
                if attempt == 5:
                    raise
                reporter.swipe()
        print(f"Picker: open {label}", flush=True)
        reporter.tap(label, localized)
        reporter.capture(f"12-{label.split()[0].lower()}-picker", picker, picker_id)
        if label != "Collage":
            reporter.tap("Photos", "Foto")
        first = tap_synthetic_photo(reporter)
        reporter.assert_label("Use 1 photo", "Gunakan 1 foto")
        reporter.tap("Albums", "Album")
        reporter.capture(f"13-{label.split()[0].lower()}-albums", "Album-000")
        reporter.tap("Album-000")
        reporter.capture(f"14-{label.split()[0].lower()}-album", "Use 1 photo", "Gunakan 1 foto")
        tap_synthetic_photo(reporter, exclude=(first,))
        print(f"Picker: apply two photos in {label}", flush=True)
        reporter.tap("Use 2 photos", "Gunakan 2 foto")
        reporter.wait_absent("Use 2 photos", "Gunakan 2 foto")
        selected_label = ("2/9 photos", "2/9 foto") if label == "Collage" else (
            "Order · 2 screenshots", "Urutan · 2 screenshot")
        reporter.capture(f"15-{label.split()[0].lower()}-selected", *selected_label)
        if label == "Collage":
            reporter.tap("Style", "Gaya", described=True)
            reporter.capture("15-collage-style", "Spacing", "Jarak")
            reporter.tap("Layout", "Tata letak", described=True)
            reporter.capture("15-collage-layout", "Photo booth", "Bilik foto")
        print(f"Picker: Back from {label}", flush=True)
        reporter.back()
        reporter.wait_absent(*selected_label)
        reporter.wait("Tools", "Alat")
        reporter.check_process()


def reveal_action(reporter, *labels, attempts=7):
    for attempt in range(attempts):
        try:
            node, root = reporter.wait(*labels, click=True, seconds=5)
            return action_bounds(node, root, *display_config())
        except SmokeError:
            if attempt + 1 == attempts:
                raise
            w, h, density = display_config()
            root = ET.fromstring(reporter.last_xml) if reporter.last_xml else None
            drawer = find_node(root, ("Close navigation menu", "Tutup menu navigasi"), click=True) if root is not None else None
            drawer_node = [n for n in root.iter("node") if n.get("package") == PKG
                           and n.get("resource-id") == "raya-profile-drawer"] if root is not None else []
            if drawer_node or drawer is not None:
                # A full-width drawer has no exposed scrim. Its explicit,
                # non-verbal automation tag identifies the intended viewport.
                if drawer_node:
                    drawer_scroll = [n for n in drawer_node if n.get("scrollable") == "true"]
                else:
                    scrims = bounds(drawer)
                    drawer_scroll = [n for n in root.iter("node")
                                     if n.get("package") == PKG and n.get("scrollable") == "true"
                                     and bounds(n)[2] <= scrims[0]]
                if len(drawer_scroll) != 1:
                    raise SmokeError(f"Drawer target absent; expected one scrollable profile drawer: {labels}")
                x1,y1,x2,y2 = check_bounds(drawer_scroll[0], w,h,density)
                x=(x1+x2)//2; travel=y2-y1
                adb("shell", "input", "swipe", str(x), str(y1+travel*4//5),
                    str(x), str(y1+travel//5), "550")
                time.sleep(.5)
            elif w > h and h * 160 / density < 420:
                # In landscape the sticky header occupies much of the screen.
                # A normal full-screen swipe jumped over the Trash row entirely.
                # Slow, short movements reveal a row without flinging past it.
                if attempt < attempts - 2:
                    start = h * 75 // 100
                    delta = int(38 * density / 160)
                    adb("shell", "input", "swipe", str(w//2), str(start),
                        str(w//2), str(start-delta), "650")
                else:
                    # Recover if the previous motion continued past the target.
                    start = h * 62 // 100
                    delta = int(26 * density / 160)
                    adb("shell", "input", "swipe", str(w//2), str(start),
                        str(w//2), str(start+delta), "650")
                time.sleep(.5)
            else:
                reporter.swipe()


def smoke_settings_hierarchy(reporter):
    """Inspect each Settings category on the disposable 320dp portrait."""
    start_moments(reporter)
    reporter.tap("You", "Kamu")
    reporter.tap("Profile and shortcuts", "Profil dan pintasan")
    reveal_action(reporter, "Settings", "Pengaturan")
    reporter.wait_resource("raya-profile-drawer")
    reporter.capture("settings-drawer", "Settings", "Pengaturan")
    reporter.tap("Settings", "Pengaturan")
    reporter.wait_after_drawer("Appearance", "Tampilan")
    # The current Settings architecture has five sections; content is
    # grouped inside each. Test the actual navigation, not retired routes.
    categories = [
        ("Appearance", "Tampilan"), ("Viewer & motion", "Viewer & gerak"),
        ("Privacy & sharing", "Privasi & berbagi"),
        ("Collections & delete", "Koleksi & hapus"),
        ("Device & about", "Perangkat & tentang"),
    ]
    for i, (name, local) in enumerate(categories):
        for attempt in range(4):
            try:
                node, root = reporter.wait(name, local, click=True, seconds=5)
                action_bounds(node, root, *display_config())
                break
            except SmokeError:
                if attempt == 3:
                    raise
                reporter.swipe()
        reporter.tap(name, local)
        reporter.capture(f"settings-{i+1:02d}-top", name, local)
        if i == 0:
            # The new single white icon rail must be visible in either theme;
            # old two-section and appearance selector labels must be absent.
            for attempt in range(4):
                try:
                    reporter.wait("App icon", "Ikon aplikasi", seconds=4)
                    break
                except SmokeError:
                    if attempt == 3: raise
                    reporter.swipe()
            reporter.capture("settings-appearance-icon-row", "App icon", "Ikon aplikasi")
            root = ET.fromstring(reporter.last_xml)
            for obsolete in ("Signature colors", "Multicolor", "Warna khas", "Warna-warni"):
                if find_node(root, (obsolete,)) is not None:
                    raise SmokeError("Old split icon carousel still visible: " + obsolete)
        reporter.swipe()
        reporter.capture(f"settings-{i+1:02d}-scroll", name, local)
        reporter.back()


def run_layout(out, name, focused=False, picker_only=False):
    reporter = Reporter(out / name)
    try:
        # Full-frame screenshot after the display override has settled.
        # Statusbar contrast or clipping must be visually reviewed, not
        # inferred from UIAutomator's clipped accessibility rectangles.
        (reporter.out / "display.txt").write_text(
            adb("shell", "wm", "size") + adb("shell", "wm", "density") +
            adb("shell", "dumpsys", "display") +
            adb("shell", "cmd", "uimode", "night") +
            adb("shell", "settings", "get", "system", "font_scale")
        )
        if picker_only:
            smoke_local_pickers(reporter)
            smoke_settings_hierarchy(reporter)
            return reporter.steps
        start_moments(reporter)
        time.sleep(3)
        reporter.capture("01-moments", "Moments", "Momen")
        if not focused and name == "phone-320dp":
            smoke_drag_marking(reporter, "01a-moments")
            reporter.tap("Albums", "Album")
            reporter.tap("Album-000")
            reporter.assert_label("Album-000")
            smoke_drag_marking(reporter, "01a-album")
            start_moments(reporter)
        if focused:
            smoke_tools_and_favorites(reporter, "02")
            return reporter.steps
        # Small vertical drag reproduces Bobby's report: header disappears
        # before the old lazy-grid top padding has been consumed.
        w, h, density = display_config()
        delta = int(85 * density / 160)
        start = h * 70 // 100
        adb("shell", "input", "swipe", str(w//2), str(start), str(w//2), str(start-delta), "350")
        time.sleep(.5)
        reporter.capture("01b-moments-short-scroll", "You", "Kamu")
        adb("shell", "input", "swipe", str(w//2), str(start-delta), str(w//2), str(start), "350")
        time.sleep(.5)
        reporter.capture("01c-moments-reverse", "Moments options", "Tampilan Momen")
        start_moments(reporter)
        reporter.tap("Moments options", "Tampilan Momen")
        reporter.tap("Jump to date", "Lompat ke tanggal")
        reporter.capture("02-date", "Jump to date", "Lompat ke tanggal")
        reporter.tap("Year", "Tahun")
        reporter.capture("03-year", "Year in pictures", "Setahun dalam foto")
        reporter.back()
        reporter.assert_label("Moments", "Momen")
        reporter.tap("You", "Kamu")
        reporter.capture("04-you", "You", "Kamu")
        # On the current You screen, Collections is itself a shelf tab.
        # Open the actual create control before switching shelves (which
        # may also have an empty-state create control).
        reporter.tap("New collection", "Koleksi baru", described=True)
        reporter.capture("05a-collection-create-menu", "Regular collection", "Koleksi biasa")
        reporter.tap("Regular collection", "Koleksi biasa")
        reporter.capture("05b-collection-name", "Name", "Nama")
        reporter.back()
        # Exercise the second form affected by the same scroll ownership bug.
        reporter.tap("New collection", "Koleksi baru", described=True)
        reporter.tap("Smart album", "Album pintar")
        reporter.reveal_in_form("Search rule", "Filter pencarian", click=False)
        reporter.capture("05b-smart-album-rule", "Search rule", "Filter pencarian")
        reporter.back()
        reporter.tap("Collections", "Koleksi")
        reveal_action(reporter, "Favorites", "Favorit")
        reporter.capture("05-collections-root", "Favorites", "Favorit")
        # Backup lives in the profile drawer -> Device & about, not in a
        # removed root collection overflow. Open the actual encrypted dialog.
        reporter.tap("Profile and shortcuts", "Profil dan pintasan")
        reveal_action(reporter, "Backup and pairing", "Cadangan dan pairing")
        reporter.wait_resource("raya-profile-drawer")
        reporter.capture("05c-profile-drawer", "Backup and pairing", "Cadangan dan pairing")
        reporter.tap("Backup and pairing", "Cadangan dan pairing")
        reporter.wait_after_drawer("Device & about", "Perangkat & tentang")
        reveal_action(reporter, "Open backup", "Buka cadangan")
        reporter.tap("Open backup", "Buka cadangan")
        reporter.capture("05c-collections-backup", "Backup password", "Kata sandi cadangan")
        reporter.back()
        # Return to the top via force-stop/restart so the personal shortcut
        # can be found regardless of where the collections header was.
        start_moments(reporter)
        reporter.tap("You", "Kamu")
        # Landscape evidence #37: the small drags moved the shortcut grid
        # only 166px net before the reverse; Memories is the third row.
        # Allow enough bounded forward steps to reach it without replacing
        # the actual grid journey with a drawer shortcut.
        reveal_action(reporter, "Memories", "Kenangan", attempts=11)
        reporter.tap("Memories", "Kenangan")
        reporter.capture("06-memories", "Memories", "Kenangan")
        reporter.tap("Time capsules", "Kapsul waktu")
        reporter.capture("07-capsules", "Time capsules", "Kapsul waktu")
        try:
            reporter.tap("Create time capsule", "Buat kapsul waktu")
        except SmokeError:
            reporter.tap("Create capsule", "Buat kapsul")
        reporter.capture("08-capsule-draft", "Create capsule", "Buat kapsul waktu")
        day = dt.date.fromisoformat(adb("shell", "date", "+%Y-%m-%d").strip()) + dt.timedelta(days=1)
        english = f"{day.strftime('%b')} {day.day}, {day.year}"
        indonesian = f"{day.day} {MONTHS_ID[day.month-1]} {day.year}"
        reporter.tap_in_form(english, indonesian)
        # The native date picker may choose a system-language title; confirm
        # against the app's explicit localized action rather than a guessed text.
        reporter.capture("09-native-date-picker", "Choose", "Pilih")
        reporter.tap("Choose", "Pilih")
        # The draft may remain scrolled below its heading. Verify the date
        # field instead of requiring the non-sticky heading to be onscreen.
        reporter.tap_in_form(english, indonesian)
        reporter.tap("Cancel", "Batal")
        reporter.reveal_in_form(english, indonesian)
        reporter.tap("Cancel draft", "Batalkan draf")
        reporter.capture("10-cancelled-capsule", "Time capsules", "Kapsul waktu")
        smoke_tools_and_favorites(reporter, "11")
        if name == "phone-320dp":
            smoke_local_pickers(reporter)
            smoke_settings_hierarchy(reporter)
        return reporter.steps
    except Exception as error:
        if reporter.last_xml:
            (reporter.out / "failure-last.xml").write_bytes(reporter.last_xml)
        try:
            (reporter.out / "failure.png").write_bytes(adb("exec-out", "screencap", "-p", binary=True))
        except Exception:
            pass
        (reporter.out / "failure.txt").write_text(str(error))
        raise


def corpus_count(uri, where=None):
    command = f"content query --uri {uri} --projection _id"
    if where:
        command += f' --where "{where}"'
    return sum(line.startswith("Row:") for line in adb("shell", command, timeout=60).splitlines())


def ensure_disposable(expected):
    if os.environ.get("GITHUB_ACTIONS") != "true":
        raise SmokeError("Display overrides are restricted to a disposable GitHub Actions runner")
    if os.environ.get("RAYA_QA_DEVICE") != "disposable" or os.environ.get("RAYA_QA_AUTOMATION") != "emulator":
        raise SmokeError("Explicit disposable emulator guard required")
    if not re.fullmatch(r"emulator-\d+", os.environ.get("ANDROID_SERIAL", "")):
        raise SmokeError("Explicit emulator ANDROID_SERIAL required")
    if adb("shell", "getprop", "ro.kernel.qemu").strip() != "1":
        raise SmokeError("Device is not identified as an emulator")
    api = adb("shell", "getprop", "ro.build.version.sdk").strip()
    if api != "35":
        raise SmokeError(f"Expected API 35 dedicated emulator; got {api}")
    uri = "content://media/external/images/media"
    synthetic = corpus_count(uri, "relative_path LIKE 'Pictures/RayaSynthetic/%'")
    total = corpus_count(uri)
    videos = corpus_count("content://media/external/video/media")
    if synthetic != expected or total != expected or videos != 0:
        raise SmokeError(f"Unsafe/non-synthetic library (fixture={synthetic}, total images={total}, videos={videos}, expected={expected})")


def self_test():
    assert parse_main_pid("142\n") == 142
    for bad in ("", "0", "1 2", "error", "-1"):
        try:
            parse_main_pid(bad)
        except SmokeError:
            continue
        raise AssertionError("Invalid PID accepted")
    from unittest.mock import patch
    reporter = Reporter.__new__(Reporter)
    reporter.pid = 42
    with patch(__name__ + ".main_pid", return_value=42):
        reporter.check_process()
    with patch(__name__ + ".main_pid", return_value=43):
        try:
            reporter.check_process()
        except SmokeError:
            pass
        else:
            raise AssertionError("Silent process restart accepted")
    open_drawer = ET.fromstring('<hierarchy><node package="com.limaraya.raya" resource-id="raya-profile-drawer" scrollable="true" bounds="[0,0][640,896]"/></hierarchy>')
    closed_drawer = ET.fromstring('<hierarchy><node package="com.limaraya.raya" text="Appearance" bounds="[0,0][640,96]"/></hierarchy>')
    with patch.object(reporter, "dump", return_value=open_drawer), patch(__name__ + ".display_config", return_value=(640,1136,320)):
        assert reporter.wait_resource("raya-profile-drawer") == (0,0,640,896)
    with patch.object(reporter, "dump", side_effect=[open_drawer, closed_drawer]), patch(__name__ + ".time.sleep"):
        reporter.wait_absent(resource_id="raya-profile-drawer")
    with patch.object(reporter, "dump", return_value=open_drawer), patch(__name__ + ".time.monotonic", side_effect=[0,0,20]), patch(__name__ + ".time.sleep"):
        try:
            reporter.wait_absent(resource_id="raya-profile-drawer", seconds=15)
        except SmokeError:
            pass
        else:
            raise AssertionError("Still-open drawer incorrectly passed dismissal gate")
    root = ET.fromstring('<hierarchy><node package="com.limaraya.raya" clickable="true" enabled="true" bounds="[0,0][96,96]"><node package="com.limaraya.raya" text="Time capsules&#10;Save a memory" bounds="[5,5][85,40]"/></node></hierarchy>')
    found = find_node(root, ["Time capsules"], click=True)
    assert check_bounds(found, 640, 1136, 320, click=True) == (0,0,96,96)
    assert find_node(root, ["Time"]) is None
    try:
        check_bounds(found, 80, 100, 320)
        raise AssertionError("overflow should fail")
    except SmokeError:
        pass
    # Reject ambiguous click labels and preserve full label matching on a
    # merged tool row; no substring fallback.
    tools = ET.fromstring('<hierarchy><node package="com.limaraya.raya" clickable="true" enabled="true" bounds="[0,0][96,96]" text="Collage, Combine photos"/></hierarchy>')
    assert find_node(tools, ["Collage"], click=True) is not None
    assert find_node(tools, ["Coll"], click=True) is None
    # Actual tablet XML separates titles and subtitles under clickable rows.
    split_tools = ET.fromstring('<hierarchy>'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" bounds="[265,308][840,388]"><node package="com.limaraya.raya" text="Collage"/></node>'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" bounds="[265,488][840,568]"><node package="com.limaraya.raya" text="Collage, story, and zine"/></node>'
        '</hierarchy>')
    assert bounds(find_node(split_tools, ["Collage"], click=True)) == (265,308,840,388)
    assert_tool_row_alignment((32,258,312,527), (328,258,608,527))
    assert_tool_row_alignment((32,258,608,527), (32,533,608,700))
    try:
        assert_tool_row_alignment((32,258,312,491), (328,258,608,527))
        raise AssertionError("uneven tool row heights should fail")
    except SmokeError:
        pass
    photos = ET.fromstring('<hierarchy>'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" long-clickable="true" checked="true" bounds="[4,378][212,586]"><node package="com.limaraya.raya" content-desc="Photo-000018.png, selected"/></node>'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" long-clickable="true" bounds="[216,378][424,586]"><node package="com.limaraya.raya" content-desc="Photo-000099.png"/></node>'
        '</hierarchy>')
    pair = adjacent_photo_pair(visible_selectable_photos(photos, 640, 1136, 320))
    assert [cell[0] for cell in pair] == ["Photo-000018.png", "Photo-000099.png"]
    assert photo_is_marked(photos, "Photo-000018.png")
    assert not photo_is_marked(photos, "Photo-000099.png")
    for mode in ("yes", "no", "auto"):
        assert parse_night_mode(f"Night mode: {mode}") == mode
    try:
        parse_night_mode("Night mode: custom")
        raise AssertionError("unsupported restore mode should fail")
    except SmokeError:
        pass
    form = ET.fromstring('<hierarchy><node package="com.limaraya.raya" class="android.widget.ScrollView" scrollable="true" bounds="[32,160][1104,528]"/></hierarchy>')
    assert form_scroll_bounds(form, 1136, 640, 320) == (32,160,1104,528)
    try:
        form_scroll_bounds(root, 640, 1136, 320)
        raise AssertionError("unverified scroll target must fail")
    except SmokeError:
        pass
    covered = ET.fromstring('<hierarchy><node package="com.limaraya.raya" scrollable="true"><node package="com.limaraya.raya" clickable="true" enabled="true" text="Memories" bounds="[32,1040][608,1136]"/></node><node package="com.limaraya.raya" clickable="true" enabled="true" text="Moments" bounds="[0,912][128,1040]"/></hierarchy>')
    target = find_node(covered, ("Memories",), click=True)
    try:
        action_bounds(target, covered, 640, 1136, 320)
        raise AssertionError("system navigation obscures this target")
    except SmokeError:
        pass
    target.set("bounds", "[32,600][608,712]")
    assert action_bounds(target, covered, 640, 1136, 320) == (32,600,608,712)
    target.set("bounds", "[32,910][608,1022]")
    # A full-width row beneath the app nav may not share the same
    # clickable center as Moments; add the actual center covering tab.
    ET.SubElement(covered, "node", {"package":PKG, "clickable":"true", "enabled":"true","text":"Search","bounds":"[128,912][384,1040]"})
    try:
        action_bounds(target, covered, 640, 1136, 320)
        raise AssertionError("app navigation obscures this target")
    except SmokeError:
        pass
    # Actual landscape QA7: the last rail destination starts at y448,
    # not a bottom dock across the media grid. Never reject the visible photo.
    rail_scene = ET.fromstring('<hierarchy>'
        '<node package="com.limaraya.raya" scrollable="true" bounds="[144,0][1136,544]">'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" bounds="[148,377][391,544]"><node package="com.limaraya.raya" content-desc="Photo-000018.png"/></node></node>'
        '<node package="com.limaraya.raya" clickable="true" enabled="true" content-desc="Tools" bounds="[0,448][144,544]"/>'
        '</hierarchy>')
    photo = find_node(rail_scene, ("Photo-000018.png",), click=True)
    assert action_bounds(photo, rail_scene, 1136,640,320) == (148,377,391,544)
    from unittest.mock import patch, call
    with patch(__name__ + ".adb") as fake:
        restore_appearance("auto", "null")
        assert fake.call_args_list == [
            call("shell", "cmd", "uimode", "night", "auto"),
            call("shell", "settings", "delete", "system", "font_scale"),
        ]
        fake.reset_mock()
        restore_appearance("no", "1.15")
        assert fake.call_args_list[-1] == call("shell", "settings", "put", "system", "font_scale", "1.15")
        fake.reset_mock()
        fake.side_effect = [SmokeError("night failed"), ""]
        try:
            restore_appearance("no", "1.15")
            raise AssertionError("cleanup failure must propagate")
        except SmokeError:
            pass
        assert fake.call_count == 2
    # QA #37: a compact landscape shortcut target is deeper than the
    # default five forward swipes. With an extended budget the reverse
    # must not occur at swipe five. Assert actual harness direction and
    # still fail if the exact target never appears.
    from unittest.mock import Mock
    missing = Mock(last_xml=b'<hierarchy/>')
    missing.wait.side_effect = SmokeError("target absent")
    with patch(__name__ + ".display_config", return_value=(1136,640,320)), \
         patch(__name__ + ".adb") as taps, patch(__name__ + ".time.sleep"):
        try:
            reveal_action(missing, "Memories", attempts=11)
            raise AssertionError("absent target must fail")
        except SmokeError:
            pass
        swipes = [c.args for c in taps.call_args_list]
        assert len(swipes) == 10
        assert all(int(c[4]) > int(c[6]) for c in swipes[:9])
        assert int(swipes[-1][4]) < int(swipes[-1][6])
    # Tablet QA #39: never accept an old drawer hierarchy or a
    # destination whose drawer remains accessible. Wait for both signals
    # in the same fresh accessibility tree.
    drawer_tree = ET.fromstring('<hierarchy><node package="com.limaraya.raya" resource-id="raya-profile-drawer" bounds="[0,64][400,1040]"/><node package="com.limaraya.raya" text="Device &amp; about" bounds="[500,200][800,260]"/></hierarchy>')
    destination_tree = ET.fromstring('<hierarchy><node package="com.limaraya.raya" text="Device &amp; about" bounds="[500,200][800,260]"/></hierarchy>')
    probe = Mock()
    probe.dump.side_effect = [drawer_tree, destination_tree]
    with patch(__name__ + ".display_config", return_value=(1600,1200,200)), patch(__name__ + ".time.sleep"):
        assert Reporter.wait_after_drawer(probe, "Device & about") == (500,200,800,260)
        assert probe.dump.call_count == 2
    print("PASS: merged semantics, exact matching, ancestor tap, bounds, theme parsing and cleanup guards")


def set_display(width, height, density):
    adb("shell", "wm", "size", f"{width}x{height}")
    adb("shell", "wm", "density", str(density))
    time.sleep(3)
    first = display_config()
    time.sleep(2)
    if first != (width, height, density) or display_config() != first:
        raise SmokeError("Emulator display override did not stabilize; visual QA not completed")


def parse_night_mode(raw):
    match = re.search(r"Night mode:\s*(auto|yes|no)\b", raw, re.IGNORECASE)
    if not match:
        raise SmokeError(f"Unsupported original emulator night mode: {raw}")
    return match[1].lower()


def night_mode():
    return parse_night_mode(adb("shell", "cmd", "uimode", "night").strip())


def set_appearance(night, scale):
    adb("shell", "cmd", "uimode", "night", night)
    adb("shell", "settings", "put", "system", "font_scale", str(scale))
    time.sleep(2)
    if night_mode() != night or float(adb("shell", "settings", "get", "system", "font_scale").strip()) != scale:
        raise SmokeError("Emulator theme or font-scale override did not apply")


def restore_appearance(night, scale):
    try:
        adb("shell", "cmd", "uimode", "night", night)
    finally:
        if scale == "null":
            adb("shell", "settings", "delete", "system", "font_scale")
        else:
            adb("shell", "settings", "put", "system", "font_scale", scale)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, nargs="?")
    parser.add_argument("--count", type=int, choices=[100, 1000, 5000, 10000, 25000, 50000, 100000], default=100)
    parser.add_argument("--self-test", action="store_true")
    parser.add_argument("--suite", choices=["all", "phone", "wide", "picker"], default="all")
    args = parser.parse_args()
    if args.self_test:
        self_test()
        return
    if args.output is None:
        parser.error("output directory required")
    ensure_disposable(args.count)
    args.output.mkdir(parents=True, exist_ok=False)
    original_night = night_mode()
    original_scale = adb("shell", "settings", "get", "system", "font_scale").strip()
    try:
        set_appearance("no", 1.0)
        failures = []
        for name, width, height, density in [("phone-320dp",640,1136,320),("landscape-320dp",1136,640,320),("tablet-1280dp",1600,1200,200)]:
            if args.suite in ("phone", "picker") and name != "phone-320dp": continue
            if args.suite == "wide" and name == "phone-320dp": continue
            set_display(width, height, density)
            try:
                run_layout(args.output, name, picker_only=args.suite == "picker")
            except SmokeError as error:
                failures.append(f"{name}: {error}")
                print(f"FAIL {failures[-1]}", flush=True)
        # A focused pass isolates theme and large-text regressions without
        # rerunning every capsule/date operation at each appearance setting.
        if args.suite != "wide": set_display(640, 1136, 320)
        for name, theme, scale in (("phone-320dp-dark", "yes", 1.0), ("phone-320dp-font-200", "no", 2.0)):
            if args.suite in ("wide", "picker"): continue
            set_appearance(theme, scale)
            try:
                run_layout(args.output, name, focused=True)
            except SmokeError as error:
                failures.append(f"{name}: {error}")
                print(f"FAIL {failures[-1]}", flush=True)
        if failures:
            raise SmokeError("Visual layout failures: " + "; ".join(failures))
    finally:
        # Each cleanup is attempted even if another fails; an incomplete
        # restore must not be reported as a successful smoke.
        try:
            restore_appearance(original_night, original_scale)
        finally:
            try:
                adb("shell", "wm", "size", "reset")
            finally:
                adb("shell", "wm", "density", "reset")
    print("Visual smoke passed. Inspect screenshots; not a pixel-level, TalkBack, real-device or full accessibility certification.")


if __name__ == "__main__":
    main()
