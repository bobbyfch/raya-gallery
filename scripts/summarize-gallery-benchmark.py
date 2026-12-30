#!/usr/bin/env python3
"""Summarize existing ADB gallery benchmark artifacts (no device operations).

Values are observations from am start -W and recent gfxinfo frames, not
Macrobenchmark, measured time-to-library-ready, peak memory or battery results.
An absent, malformed or incomplete measurement remains unavailable.
"""
import argparse
import csv
import json
import math
from pathlib import Path
import re


def percentile(values, percent):
    """Nearest rank: a low-sample tail is a sample maximum, not a stable estimate."""
    ordered = sorted(values)
    return ordered[max(0, math.ceil(percent * len(ordered) / 100) - 1)]


def metrics(values, *, unit):
    if not values:
        return {"unit": unit, "samples": 0, "status": "unavailable"}
    return {"unit": unit, "samples": len(values),
            "min": round(min(values), 3), "max": round(max(values), 3),
            **{f"p{p}": round(percentile(values, p), 3) for p in (50, 95, 99)},
            "small_sample_tail": len(values) < 100}


def startup_total_ms(text, expected):
    # Error/timeout output can include TotalTime too; only successful launches
    # count. Android versions without LaunchState still permit the original
    # force-stop cold harness (not warm/hot inference).
    if not re.search(r"(?m)^Status:\s*ok\s*$", text, re.I):
        return None, "status_not_ok"
    declared = re.search(r"(?m)^LaunchState:\s*(\S+)\s*$", text)
    if declared and declared.group(1).lower() != expected:
        return None, "unexpected_launch_state"
    if not declared and expected != "cold":
        return None, "missing_launch_state"
    total = re.search(r"(?m)^TotalTime:\s*(\d+)\s*$", text)
    if not total:
        return None, "missing_total_time"
    # Zero can be a valid already-visible start but is not valid here: even a
    # HOT bring-to-front has a nonzero elapsed measurement for this metric.
    time_ms = int(total.group(1))
    return (time_ms, None) if time_ms > 0 else (None, "not_measured")


def frames_ms(text):
    """Read recent framestats; skip flagged, unfinished and malformed frames.

    ADB names columns across Android versions. Use names rather than hardcoded
    positions. Wall time from IntendedVsync to FrameCompleted is not CPU time
    or actual presentation. Do not derive 60/90/120 Hz jank from a fixed budget.
    """
    values = []
    skipped = 0
    header = None
    for line in text.splitlines():
        fields = next(csv.reader([line.strip()]), [])
        if fields and fields[0].strip("\ufeff") == "Flags":
            header = {name.strip(): i for i, name in enumerate(fields)}
            if not {"Flags", "IntendedVsync", "FrameCompleted"} <= header.keys():
                header = None
            continue
        if not header:
            continue
        if not fields or line.startswith("---") or not fields[0].strip().lstrip("-").isdigit():
            header = None
            continue
        try:
            flags = int(fields[header["Flags"]])
            start = int(fields[header["IntendedVsync"]])
            end = int(fields[header["FrameCompleted"]])
        except (ValueError, IndexError):
            skipped += 1
            continue
        # Android uses Long.MAX_VALUE / zero for missing timestamps.
        if flags != 0 or not 0 < start < end < (1 << 63) - 1:
            skipped += 1
            continue
        values.append((end - start) / 1_000_000)
    return values, skipped


def pss_kib(text):
    # Only an unambiguous sampled TOTAL PSS is useful; never infer peak PSS.
    matches = re.findall(r"(?im)^\s*TOTAL PSS:\s*(\d+)\b", text)
    return int(matches[0]) if len(matches) == 1 else None


def jank_counts(text):
    totals = re.findall(r"(?im)^\s*Total frames rendered:\s*(\d+)\s*$", text)
    janks = re.findall(r"(?im)^\s*Janky frames:\s*(\d+)\s*(?:\([^\n]*\))?\s*$", text)
    if len(totals) == len(janks) == 1:
        frames, janky = int(totals[0]), int(janks[0])
        if 0 < frames and 0 <= janky <= frames:
            return {"total_frames": frames, "janky_frames": janky,
                    "janky_percent": round(janky * 100 / frames, 3)}
    return {"status": "unavailable"}


def summarize(directory):
    def read(name):
        path = directory / name
        return path.read_text(encoding="utf-8", errors="replace") if path.is_file() else ""

    indexed = directory / "indexed.txt"
    media_count = len(re.findall(r"(?m)^Row:", read("indexed.txt"))) if indexed.is_file() else None
    report = {"schema": 1, "source": "adb_raw_observations", "device": read("model.txt").strip() or None,
              "android_api": read("api.txt").strip() or None, "version": read("version.txt").strip() or None,
              "display": read("display.txt").strip() or None, "indexed_images": media_count,
              "startup_total_time": {}, "skipped_startup": {},
              "limitations": ["TotalTime from am start -W is not time to media ready or TTFD.",
                              "FrameCompleted minus IntendedVsync is recent frame wall time, not FrameTimingMetric.",
                              "PSS is sampled, not peak; no battery, CPU, GPU or search timings are inferred.",
                              "Nearest-rank percentiles with fewer than 100 samples have coarse tails."]}
    for kind in ("cold", "warm", "hot"):
        samples = []
        rejected = []
        for path in sorted(directory.glob(f"{kind}-*.txt")):
            value, reason = startup_total_ms(read(path.name), kind)
            if value is None:
                rejected.append({"file": path.name, "reason": reason})
            else:
                samples.append(value)
        report["startup_total_time"][kind] = metrics(samples, unit="ms")
        report["skipped_startup"][kind] = rejected
    frames, skipped = frames_ms(read("framestats.txt"))
    report["recent_frame_wall_time"] = metrics(frames, unit="ms")
    report["recent_frame_rows_skipped"] = skipped
    report["gfxinfo_jank"] = jank_counts(read("gfx-after.txt"))
    report["memory_pss_sample_kib"] = {"before": pss_kib(read("memory-before.txt")),
                                        "after": pss_kib(read("memory-after.txt"))}
    return report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, help="Existing per-run output directory")
    args = parser.parse_args()
    if not args.directory.is_dir():
        parser.error("directory does not exist")
    print(json.dumps(summarize(args.directory), indent=2, allow_nan=False))


if __name__ == "__main__":
    main()
