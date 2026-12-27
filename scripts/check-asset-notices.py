#!/usr/bin/env python3
"""Check supplemental license sources and font attribution."""
import hashlib
import json
from pathlib import Path

def sha(b):return hashlib.sha256(b).hexdigest()

def main():
    root=Path(__file__).resolve().parent.parent
    notices=root/"app/src/main/assets/licenses"
    sources=json.loads((root/"docs/RUNTIME-LICENSE-SOURCES.json").read_text())
    for name,source in sources.items():
        raw=(notices/name).read_bytes()
        if sha(raw)!=source["sha256"]:raise ValueError(f"Source drift: {name}")
    fonts=(notices/"font-attribution.txt").read_text()
    for marker in ["Mark Davis","Raya Cal Display","Raya Cal Heading","2014 The DM Sans Project Authors","2020 The Newsreader Project Authors","Raya Cal Text UI","OFL 1.1"]:
        if marker not in fonts:raise ValueError(f"Missing font attribution: {marker}")
    print(f"Verified {len(sources)} pinned source texts and font attribution.")
if __name__=="__main__":main()
