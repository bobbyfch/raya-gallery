#!/usr/bin/env python3
"""Every custom clickable must expose a semantics role.

TalkBack only announces the button action for controls that carry a role;
a bare Modifier.clickable reads its text but never says it can be pressed.
Material components (Button, IconButton, ListItem onClick, selectable,
toggleable) set their own role and are not matched here.
"""
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1] / "app/src/main/java"
failures = []
for path in sorted(ROOT.rglob("*.kt")):
    text = path.read_text(errors="ignore")
    for match in re.finditer(r"\.(?:combined)?[Cc]lickable\s*(\(|\{)", text):
        if match.group(1) == "{":
            failures.append((path, text, match.start()))
            continue
        # Scan the argument list with balanced parentheses.
        depth = 0
        end = match.end() - 1
        while end < len(text):
            if text[end] == "(":
                depth += 1
            elif text[end] == ")":
                depth -= 1
                if depth == 0:
                    break
            end += 1
        if "role" not in text[match.start():end]:
            failures.append((path, text, match.start()))

for path, text, start in failures:
    line = text[:start].count("\n") + 1
    print(f"{path.relative_to(ROOT)}:{line}: clickable without semantics role")
if failures:
    sys.exit(1)
print("clickable roles OK")
