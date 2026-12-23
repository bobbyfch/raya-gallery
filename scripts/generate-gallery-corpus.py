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
    rows = []
    for y in range(size):
        row = bytearray([0])
        for x in range(size):
            f = ((x // 16 + y // 16 + index) % 2)
            row.extend((colors[3*f], (colors[3*f+1]+y) % 256, (colors[3*f+2]+x) % 256))
        rows.append(bytes(row))
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 2, 0, 0, 0)) +
            chunk(b"tEXt", b"FixtureID\x00" + str(index).encode("ascii")) +
            chunk(b"IDAT", zlib.compress(b"".join(rows), 6)) + chunk(b"IEND", b""))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("output", type=Path, help="New directory, e.g. RayaSynthetic")
    parser.add_argument("--count", type=int, choices=[100, 10000, 100000], default=10000)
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
