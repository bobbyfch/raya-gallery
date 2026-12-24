#!/usr/bin/env python3
"""App-lock picker broker anti-regression check (RC2 P1, wave 5).

Every external system UI registration must live above the lock gate in
the broker host, or in one of the two audited above-gate/separate
activities. A registration below the gate is disposed by an immediate
lock and loses its result. Likewise, cancelOwner must never be called
from onDispose: disposal is exactly what a lock does, and cancelling
there destroys the waiting result/draft the broker exists to preserve.
Explicit user dismiss is the only cancel path.

Allowlist (exact files, relative to app/src/main/java):
  - ui/components/RayaDocumentPickerHost.kt  (the broker itself)
  - MainActivity.kt                          (permission + maker audio,
                                              both above the gate)
  - feature/shortcuts/PhotoWidgetStudioActivity.kt
                                              (separate FLAG_SECURE
                                              activity, permission only)

Run with --self-test to prove the check catches planted violations.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java"
ALLOWLIST = {
    "com/limaraya/raya/ui/components/RayaDocumentPickerHost.kt",
    "com/limaraya/raya/MainActivity.kt",
    "com/limaraya/raya/feature/shortcuts/PhotoWidgetStudioActivity.kt",
}
REGISTRATION = re.compile(r"\b(rememberLauncherForActivityResult|registerForActivityResult)\b")
CANCEL = re.compile(r"\bcancelOwner\s*\(")
ON_DISPOSE = re.compile(r"\bonDispose\s*\{")


def strip_comments_and_strings(text):
    """Blank out comments and string literals, preserving offsets/lines."""
    out = list(text)
    i, n = 0, len(text)
    while i < n:
        if text.startswith("//", i):
            j = text.find("\n", i)
            j = n if j < 0 else j
            for k in range(i, j):
                out[k] = " "
            i = j
        elif text.startswith("/*", i):
            j = text.find("*/", i + 2)
            j = n if j < 0 else j + 2
            for k in range(i, j):
                if out[k] != "\n":
                    out[k] = " "
            i = j
        elif text.startswith('"""', i):
            j = text.find('"""', i + 3)
            j = n if j < 0 else j + 3
            for k in range(i, j):
                if out[k] != "\n":
                    out[k] = " "
            i = j
        elif text[i] == '"':
            j = i + 1
            while j < n and text[j] != '"':
                j += 2 if text[j] == "\\" else 1
            j = min(j + 1, n)
            for k in range(i, j):
                if out[k] != "\n":
                    out[k] = " "
            i = j
        else:
            i += 1
    return "".join(out)


def on_dispose_spans(text):
    """Character spans of onDispose { ... } blocks (balanced braces)."""
    spans = []
    for match in ON_DISPOSE.finditer(text):
        depth = 0
        end = match.end() - 1
        while end < len(text):
            if text[end] == "{":
                depth += 1
            elif text[end] == "}":
                depth -= 1
                if depth == 0:
                    break
            end += 1
        spans.append((match.start(), end))
    return spans


def check_file(rel_path, text):
    failures = []
    clean = strip_comments_and_strings(text)
    if rel_path not in ALLOWLIST:
        for match in REGISTRATION.finditer(clean):
            failures.append((rel_path, clean, match.start(),
                             f"{match.group(1)} outside the picker broker allowlist"))
    spans = on_dispose_spans(clean)
    for match in CANCEL.finditer(clean):
        if any(start <= match.start() <= end for start, end in spans):
            failures.append((rel_path, clean, match.start(),
                             "cancelOwner called from onDispose (lock disposal must not cancel)"))
    return failures


def run(root):
    failures = []
    for path in sorted(root.rglob("*.kt")):
        rel = path.relative_to(root).as_posix()
        failures += check_file(rel, path.read_text(errors="ignore"))
    return failures


def self_test():
    cases = [
        # Planted registration below the gate must fail.
        ("com/limaraya/raya/feature/tools/Evil.kt",
         "val x = rememberLauncherForActivityResult(contract) { }\n", 1),
        ("com/limaraya/raya/feature/tools/Evil.kt",
         "registerForActivityResult(contract) { }\n", 1),
        # Import alone below the gate must fail too (dead import hid one).
        ("com/limaraya/raya/feature/viewer/Evil.kt",
         "import androidx.activity.compose.rememberLauncherForActivityResult\n", 1),
        # Allowlisted files pass.
        ("com/limaraya/raya/ui/components/RayaDocumentPickerHost.kt",
         "val x = rememberLauncherForActivityResult(contract) { }\n", 0),
        ("com/limaraya/raya/MainActivity.kt",
         "val x = rememberLauncherForActivityResult(contract) { }\n", 0),
        ("com/limaraya/raya/feature/shortcuts/PhotoWidgetStudioActivity.kt",
         "val x = rememberLauncherForActivityResult(contract) { }\n", 0),
        # Mentions in comments/strings do not fail.
        ("com/limaraya/raya/feature/tools/Doc.kt",
         "// rememberLauncherForActivityResult lives in the broker\n"
         "val s = \"registerForActivityResult\"\n", 0),
        # cancelOwner from onDispose must fail, nested braces included.
        ("com/limaraya/raya/feature/tools/Evil.kt",
         "DisposableEffect(Unit) { onDispose { if (x) { host.cancelOwner(\"a\") } } }\n", 1),
        # cancelOwner from explicit dismiss passes.
        ("com/limaraya/raya/feature/tools/Good.kt",
         "fun dismiss() { host.cancelOwner(\"a\"); onDismiss() }\n"
         "DisposableEffect(Unit) { onDispose { stop.set(true) } }\n", 0),
    ]
    bad = 0
    for rel, text, expected in cases:
        got = len(check_file(rel, text))
        if got != expected:
            bad += 1
            print(f"self-test FAIL {rel}: expected {expected} failures, got {got}")
    if bad:
        sys.exit(1)
    print("picker broker self-test OK")


if __name__ == "__main__":
    if "--self-test" in sys.argv:
        self_test()
    failures = run(ROOT)
    for rel, text, start, message in failures:
        line = text[:start].count("\n") + 1
        print(f"{rel}:{line}: {message}")
    if failures:
        sys.exit(1)
    print("picker broker OK")
