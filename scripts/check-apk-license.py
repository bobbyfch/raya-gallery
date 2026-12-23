#!/usr/bin/env python3
"""Verify exact project and bundled third-party license/notice assets in an APK."""
import argparse
import hashlib
from pathlib import Path
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/main/assets"

def expected_assets():
    yield "assets/about/apache-2.0.txt", ROOT / "LICENSE"
    yield "assets/about/notice.txt", ROOT / "NOTICE"
    for src in sorted((ASSETS / "licenses").rglob("*")):
        if src.is_file():
            yield "assets/" + src.relative_to(ASSETS).as_posix(), src
    yield "assets/film-stock/NOTICE.md", ASSETS / "film-stock/NOTICE.md"
    for table in sorted((ASSETS / "film-stock").glob("*.rgb")):
        yield "assets/" + table.relative_to(ASSETS).as_posix(), table

def check(apk):
    count=0
    with zipfile.ZipFile(apk) as f:
        for path, source in expected_assets():
            want=source.read_bytes()
            if f.namelist().count(path)!=1 or hashlib.sha256(f.read(path)).digest()!=hashlib.sha256(want).digest():
                raise ValueError("Missing, duplicate or changed asset: " + path)
            count+=1
    print(f"PASS: {count} packaged license/notice/table files match source bytes.")

if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    check(parser.parse_args().apk)
