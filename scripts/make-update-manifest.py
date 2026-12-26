#!/usr/bin/env python3
"""Tulis update.json untuk satu APK rilis.

Aplikasi mengunduh berkas tetap ini dari aset rilis, bukan GitHub API,
jadi tidak ada kuota API per IP dan tidak ada token di aplikasi.
Skema (persis yang divalidasi Updater.kt):
  tag, title, notes, apkName, apkUrl, apkSize, sha256,
  uploadedAtMs, channel ("nightly" | "rc" | "release")
"""
import argparse
import hashlib
import json
import os
import pathlib
import re
import sys
import time

MAX_APK_BYTES = 64 * 1024 * 1024
NIGHTLY_APK = re.compile(r"raya-gallery-nightly-\d{8}-[0-9a-f]{7}\.apk")
RC_TAG = re.compile(r"v\d+\.\d+\.\d+-rc\.[1-9]\d*")
RELEASE_TAG = re.compile(r"v\d+\.\d+\.\d+")
REPO = re.compile(r"[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")


def fail(message):
    raise SystemExit(f"make-update-manifest: {message}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--channel", required=True,
                        choices=["nightly", "rc", "release"])
    parser.add_argument("--tag", required=True)
    parser.add_argument("--title", required=True)
    parser.add_argument("--notes-file",
                        help="berkas catatan rilis; ringkas 1200 karakter")
    parser.add_argument("--apk", required=True)
    parser.add_argument("--repo", default=os.environ.get("GITHUB_REPOSITORY", ""))
    parser.add_argument("--uploaded-at-ms", type=int,
                        default=int(time.time() * 1000))
    parser.add_argument("--output", default="update.json")
    args = parser.parse_args()

    apk = pathlib.Path(args.apk)
    apk_name = apk.name
    matches = (
        (args.channel == "nightly" and args.tag == "nightly"
         and NIGHTLY_APK.fullmatch(apk_name))
        or (args.channel == "rc" and RC_TAG.fullmatch(args.tag)
            and apk_name == f"raya-gallery-{args.tag[1:]}.apk")
        or (args.channel == "release" and RELEASE_TAG.fullmatch(args.tag)
            and apk_name == f"raya-gallery-{args.tag[1:]}.apk")
    )
    if not matches:
        fail(f"channel/tag/APK tidak cocok: {args.channel} {args.tag} {apk_name}")
    if not REPO.fullmatch(args.repo):
        fail("repo tidak valid; set --repo atau GITHUB_REPOSITORY")
    title = args.title.strip()
    if not title:
        fail("title kosong")
    if args.uploaded_at_ms <= 0:
        fail("uploaded-at-ms harus positif")
    if not apk.is_file():
        fail(f"APK tidak ada: {apk}")
    size = apk.stat().st_size
    if not 1 <= size <= MAX_APK_BYTES:
        fail(f"ukuran APK di luar batas: {size}")
    digest = hashlib.sha256()
    with apk.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1024 * 1024), b""):
            digest.update(chunk)
    notes = ""
    if args.notes_file:
        notes = pathlib.Path(args.notes_file).read_text(encoding="utf-8")
    manifest = {
        "tag": args.tag,
        "title": title[:200],
        "notes": notes[:1200],
        "apkName": apk_name,
        "apkUrl": (f"https://github.com/{args.repo}/releases/download/"
                   f"{args.tag}/{apk_name}"),
        "apkSize": size,
        "sha256": digest.hexdigest(),
        "uploadedAtMs": args.uploaded_at_ms,
        "channel": args.channel,
    }
    pathlib.Path(args.output).write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8")
    print(f"{args.output}: {args.channel} {args.tag} {apk_name} {size} byte")


if __name__ == "__main__":
    main()
