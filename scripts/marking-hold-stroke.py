#!/usr/bin/env python3
"""Manual ADB fixture: one DOWN, 600 ms dwell, timed bent path, one UP.

Pass centers of a visible photo, its horizontal neighbor, and a photo below
(at least three x,y arguments). For edge testing, finish inside the bottom
edge of the grid, not the tab bar, and set --edge-dwell=900. Screen must be
unlocked, permissions granted, app idle, marking initially off. Compare
selection/names and scroll position afterwards; repeat in active selection
and with an ordinary non-held swipe. Android shell injects events individually
(not physical digitizer samples); physical-device QA remains necessary.
"""
import argparse
import subprocess

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("points", nargs="+", help="Touch coordinates as x,y")
parser.add_argument("--edge-dwell", type=int, default=0)
parser.add_argument("-s", "--serial")
args = parser.parse_args()
try:
    points = [tuple(map(int, point.split(","))) for point in args.points]
    if len(points) < 3 or any(len(pair) != 2 or min(pair) < 0 for pair in points):
        raise ValueError()
    if not 0 <= args.edge_dwell <= 5000:
        raise ValueError()
except ValueError:
    parser.error("provide at least three nonnegative x,y pairs and edge dwell 0–5000")

def event(action, point):
    return f"input touchscreen motionevent {action} {point[0]} {point[1]}"

def move_steps(a, b):
    for i in range(1, 5):
        yield tuple(round(x + (y - x) * i / 4) for x, y in zip(a, b))

cmd = [event("DOWN", points[0]), "sleep .600"]
for a, b in zip(points, points[1:]):
    for point in move_steps(a, b):
        cmd.extend((event("MOVE", point), "sleep .025"))
if args.edge_dwell:
    cmd.append(f"sleep {args.edge_dwell / 1000:.3f}")
cmd.append(event("UP", points[-1]))
adb = ["adb"] + (["-s", args.serial] if args.serial else [])
subprocess.run(adb + ["shell", "; ".join(cmd)], check=True)
