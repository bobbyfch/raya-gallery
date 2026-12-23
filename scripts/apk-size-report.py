#!/usr/bin/env python3
"""Inspect a built APK without extracting entries or changing signing/packaging."""
import argparse
from collections import defaultdict
import hashlib
import json
from pathlib import Path
import zipfile

BUDGET = 12_000_000
PREFERRED = 8 * 1024 * 1024


def category(name):
    if name.endswith(".dex") and "/" not in name:
        return "dex"
    if name == "resources.arsc":
        return "resources.arsc"
    if "/" in name:
        return name.split("/", 1)[0]
    return "other"


def inspect(path):
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for block in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(block)
    size = path.stat().st_size
    groups = defaultdict(lambda: {"entries": 0, "compressed_bytes": 0, "raw_bytes": 0})
    abis = defaultdict(int)
    with zipfile.ZipFile(path) as apk:
        for item in apk.infolist():
            if item.is_dir():
                continue
            group = groups[category(item.filename)]
            group["entries"] += 1
            group["compressed_bytes"] += item.compress_size
            group["raw_bytes"] += item.file_size
            if item.filename.startswith("lib/") and item.filename.endswith(".so"):
                abis[item.filename.split("/")[1]] += item.compress_size
    payload = sum(group["compressed_bytes"] for group in groups.values())
    return {
        "apk_bytes": size,
        "budget_bytes": BUDGET,
        "preferred_bytes": PREFERRED,
        "preferred_headroom_bytes": PREFERRED - size,
        "headroom_bytes": BUDGET - size,
        "sha256": digest.hexdigest(),
        "zip_overhead_bytes": size - payload,
        "groups": dict(sorted(groups.items())),
        "native_abi_compressed_bytes": dict(sorted(abis.items())),
    }


def compare(current, baseline):
    return {
        "apk_bytes": current["apk_bytes"] - baseline["apk_bytes"],
        "zip_overhead_bytes": current["zip_overhead_bytes"] - baseline["zip_overhead_bytes"],
        "group_compressed_bytes": {
            category: current["groups"].get(category, {}).get("compressed_bytes", 0)
            - baseline["groups"].get(category, {}).get("compressed_bytes", 0)
            for category in sorted(set(current["groups"]) | set(baseline["groups"]))
        },
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--baseline", type=Path, help="Compare with an earlier APK")
    parser.add_argument("--json", action="store_true")
    args = parser.parse_args()
    result = inspect(args.apk)
    if args.baseline:
        result["delta_from_baseline"] = compare(result, inspect(args.baseline))
    if args.json:
        print(json.dumps(result, indent=2))
        return
    print(f"APK ZIP contents: {result['apk_bytes']:,} bytes; headroom {result['headroom_bytes']:,} bytes")
    print(f"{'Group':<22} {'Entries':>8} {'APK bytes':>13} {'Raw bytes':>13}")
    for name, values in sorted(result["groups"].items(), key=lambda item: -item[1]["compressed_bytes"]):
        print(f"{name:<22} {values['entries']:>8,} {values['compressed_bytes']:>13,} {values['raw_bytes']:>13,}")
    print(f"ZIP structures, signing and alignment: {result['zip_overhead_bytes']:,} bytes")
    print("Native ABIs: " + ", ".join(result["native_abi_compressed_bytes"]))
    print("SHA-256: " + result["sha256"])
    if args.baseline:
        delta = result["delta_from_baseline"]
        print(f"Compared with baseline: {delta['apk_bytes']:+,} bytes")
        for name, size in delta["group_compressed_bytes"].items():
            if size:
                print(f"  {name}: {size:+,} bytes")
        print(f"  ZIP overhead: {delta['zip_overhead_bytes']:+,} bytes")


if __name__ == "__main__":
    main()
