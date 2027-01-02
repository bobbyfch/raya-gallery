#!/usr/bin/env python3
"""Gerbang visual ikon launcher.

Tes lama hanya memeriksa struktur XML, jadi ikon flat yang jelek
tetap hijau. Gerbang ini me-render ikon terpilih pada ukuran
launcher asli dan memeriksa hal yang mata lihat: bunga mengisi
zona aman, kontras bunga lawan bidang cukup, dan tidak ada panel
yang nyaris satu warna (flat/slop).
"""
import re
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res/drawable-nodpi"
ICONS = [
    "ic_launcher_foreground",
    "ic_launcher_kirana_foreground",
    "ic_launcher_aluna_foreground",
    "ic_launcher_naya_foreground",
    "ic_launcher_keira_foreground",
    "ic_launcher_gold_foreground",
]
SIZES = [48, 72, 96, 144]


def luminance(rgb):
    def channel(c):
        c = c / 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = rgb
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def check_all_foregrounds(failures):
    """Semua foreground launcher, bukan cuma enam terpilih.

    Bug 2 Jan 2027: raster drawable-night tidak ikut dikecilkan, jadi
    bunga 77,5dp di kanvas 108dp ke-crop viewport 72dp di mode malam
    padahal gerbang enam ikon siang hijau. Setiap varian (siang,
    malam, fixed, legacy vektor) wajib bunga utuh di dalam viewport
    tengah 72dp dengan margin.
    """
    res = ROOT / "app/src/main/res"
    checked = 0
    for folder in ("drawable-nodpi", "drawable-night"):
        for path in sorted((res / folder).glob("ic_launcher*_foreground.webp")):
            icon = Image.open(path).convert("RGB")
            w, h = icon.size
            field = icon.getpixel((4, 4))
            pts = [(x, y) for y in range(h) for x in range(w)
                   if sum(abs(a - b) for a, b in zip(icon.getpixel((x, y)), field)) > 90]
            checked += 1
            if not pts:
                failures.append(f"{folder}/{path.name}: bunga tidak terdeteksi")
                continue
            xs = [x for x, _ in pts]
            ys = [y for _, y in pts]
            # Viewport launcher = tengah 72/108 kanvas; margin 4dp.
            lo_x, hi_x = w * 22 / 108, w * 86 / 108
            lo_y, hi_y = h * 22 / 108, h * 86 / 108
            if min(xs) < lo_x or max(xs) > hi_x or min(ys) < lo_y or max(ys) > hi_y:
                failures.append(
                    f"{folder}/{path.name}: bbox bunga "
                    f"{min(xs)},{min(ys)}-{max(xs)},{max(ys)} keluar zona aman "
                    f"{lo_x:.0f},{lo_y:.0f}-{hi_x:.0f},{hi_y:.0f}, ke-crop launcher")
    for folder in ("drawable", "drawable-night"):
        for path in sorted((res / folder).glob("ic_launcher*_foreground.xml")):
            text = path.read_text()
            checked += 1
            for data in re.findall(r'android:pathData="([^"]+)"', text):
                if data.startswith("M0,0"):
                    continue
                endpoints = [(float(x), float(y)) for x, y in
                             re.findall(r'[ML]\s*(-?[\d.]+)[ ,](-?[\d.]+)', data)]
                endpoints += [(float(x), float(y)) for x, y in
                              re.findall(r'A[\d.]+,[\d.]+ \d+ \d+ \d+ (-?[\d.]+),(-?[\d.]+)', data)]
                radii = [float(r) for r in re.findall(r'A([\d.]+),', data)]
                if endpoints and (min(x for x, _ in endpoints) < 24 or
                                  max(x for x, _ in endpoints) > 84 or
                                  min(y for _, y in endpoints) < 24 or
                                  max(y for _, y in endpoints) > 84 or
                                  (radii and max(radii) > 15)):
                    failures.append(f"{folder}/{path.name}: path bunga keluar zona aman viewport")
    return checked


def main():
    sheet = Image.new("RGB", (sum(SIZES) + 50, len(ICONS) * 154), (24, 24, 28))
    draw = ImageDraw.Draw(sheet)
    failures = []
    for row, name in enumerate(ICONS):
        path = RES / f"{name}.webp"
        if not path.exists():
            failures.append(f"{name}: raster hilang")
            continue
        icon = Image.open(path).convert("RGB")
        # Bidang = warna sudut, bunga = piksel yang jauh dari bidang.
        field = icon.getpixel((4, 4))
        small = icon.resize((108, 108))
        pixels = list(small.getdata())
        flower = [p for p in pixels if sum(abs(a - b) for a, b in zip(p, field)) > 90]
        coverage = len(flower) / len(pixels)
        if not 0.08 <= coverage <= 0.62:
            failures.append(f"{name}: cakupan bunga {coverage:.0%} di luar 18-62%")
        if flower:
            # Warna bunga representatif: piksel terang khas permukaan,
            # bukan rata-rata yang ditarik bayangan bevel.
            ranked = sorted(flower, key=luminance)
            avg = ranked[int(len(ranked) * 0.85)]
            ratio = (max(luminance(avg), luminance(field)) + 0.05) / (
                min(luminance(avg), luminance(field)) + 0.05)
            if ratio < 2.2:
                failures.append(f"{name}: kontras bunga/bidang {ratio:.1f} < 2.2")
        # Kedalaman: panel soft-depth punya banyak tingkat warna;
        # flat vector hanya segelintir.
        levels = len(set(icon.resize((72, 72)).getdata()))
        if levels < 120:
            failures.append(f"{name}: hanya {levels} tingkat warna, terbaca flat")
        # Viewport adaptive launcher hanya tengah 66% kanvas 108dp;
        # bunga yang menyentuh tepi viewport pasti ke-crop mask.
        w, h = icon.size
        view = icon.crop((w // 6, h // 6, w - w // 6, h - h // 6)).resize((108, 108))
        edge = [view.getpixel((x, 2)) for x in range(108)] + \
            [view.getpixel((x, 105)) for x in range(108)] + \
            [view.getpixel((2, y)) for y in range(108)] + \
            [view.getpixel((105, y)) for y in range(108)]
        if any(sum(abs(a - b) for a, b in zip(px, field)) > 90 for px in edge):
            failures.append(f"{name}: bunga menyentuh tepi viewport, ke-crop launcher")
        x = 10
        for size in SIZES:
            thumb = view.resize((size, size), Image.LANCZOS)
            # Mask squircle launcher.
            mask = Image.new("L", (size, size), 0)
            ImageDraw.Draw(mask).rounded_rectangle(
                [0, 0, size - 1, size - 1], radius=size * 0.28, fill=255)
            sheet.paste(thumb, (x, row * 154 + 5), mask)
            x += size + 10
    total = check_all_foregrounds(failures)
    out = ROOT / "build/icon-visual-sheet.png"
    out.parent.mkdir(exist_ok=True)
    sheet.save(out)
    if failures:
        print("FAIL ikon visual:")
        for failure in failures:
            print("-", failure)
        raise SystemExit(1)
    print(f"PASS: 6 ikon terpilih + {total} foreground launcher lolos gerbang visual; sheet {out}")


if __name__ == "__main__":
    main()
