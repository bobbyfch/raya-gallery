#!/usr/bin/env python3
"""Create deterministic unique PNG fixtures; never writes into an existing folder."""
import argparse
import hashlib
import json
from pathlib import Path
import random
import struct
import zlib


def chunk(kind, payload):
    return struct.pack(">I", len(payload)) + kind + payload + struct.pack(">I", zlib.crc32(kind + payload))


def image(index, size):
    rng = random.Random(index)
    colors = [rng.randrange(256) for _ in range(6)]
    # Two alternating scanlines share red/blue values. Only green changes
    # between rows of a band. Slice assignment avoids a Python loop per pixel.
    phases = []
    for parity in (0, 1):
        row = bytearray(1 + 3 * size)
        for x in range(size):
            base = 3 * ((x // 16 + parity + index) % 2)
            row[1 + 3*x] = colors[base]
            row[3 + 3*x] = (colors[base + 2] + x) % 256
        phases.append(row)
    rows = []
    for y in range(size):
        parity = (y // 16) % 2
        row = phases[parity]
        first = (parity + index) % 2
        green = bytes([(colors[3*first + 1] + y) % 256]) * 16
        other = bytes([(colors[3*(1-first) + 1] + y) % 256]) * 16
        row[2::3] = ((green + other) * ((size + 31) // 32))[:size]
        rows.append(bytes(row))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)) +
            chunk(b"tEXt", b"FixtureID\x00" + str(index).encode("ascii")) +
            chunk(b"IDAT", zlib.compress(b"".join(rows), 6)) + chunk(b"IEND", b""))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="New directory, e.g. RayaSynthetic")
    parser.add_argument("--count", type=int, choices=[100, 1000, 5000, 10000, 25000, 50000, 100000], default=10000)
    parser.add_argument("--size", type=int, choices=[64, 96, 128], default=96)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=False)
    # Generate a unique PNG per item without a dataset dependency. Keep file
    # system buckets small and predictable, for realistic album traversal.
    total = 0
    digest = hashlib.sha256()
    for index in range(args.count):
        album = args.output / f"Album-{index // 1000:03}"
        album.mkdir(exist_ok=True)
        data = image(index, args.size)
        target = album / f"Photo-{index:06}.png"
        target.write_bytes(data)
        total += len(data)
        digest.update(hashlib.sha256(data).digest())
    result = {"count": args.count, "dimensions": [args.size]*2, "bytes": total,
              "ordered_sha256": digest.hexdigest()}
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
