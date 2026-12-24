"""Compile literal metadata regexes with ICU, the engine Android uses.
The desktop JVM accepts some patterns Android rejects (e.g. a literal right
brace). Check the sources used during thumbnail and detail scanning without
starting an emulator or changing the production parser.
"""
import ctypes as C
import ctypes.util
from pathlib import Path
import re
import sys

ROOT = Path(__file__).resolve().parent.parent
DATA = ROOT / "app/src/main/java/com/limaraya/raya/data"
# Optional explicit source path is used by local regression experiments.
if len(sys.argv) == 2:
    DATA = Path(sys.argv[1])
FILES = ("AiSource.kt", "AiProvenance.kt", "MediaSoftwareTrace.kt")
library = ctypes.util.find_library("icui18n")
if not library:
    raise SystemExit("Android regex check requires the system ICU library.")
icu = C.CDLL(library)
suffix = re.search(r"\.so\.(\d+)", library)
def symbol(name):
    for candidate in (name, name + "_" + suffix.group(1) if suffix else name):
        try:
            return getattr(icu, candidate)
        except AttributeError:
            continue
    raise RuntimeError(f"ICU symbol unavailable: {name}")

open_regex = symbol("uregex_open")
open_regex.argtypes = [C.POINTER(C.c_uint16), C.c_int32, C.c_uint32, C.c_void_p, C.POINTER(C.c_int32)]
open_regex.restype = C.c_void_p
close_regex = symbol("uregex_close")
close_regex.argtypes = [C.c_void_p]
close_regex.restype = None

def compile_icu(pattern):
    encoded = pattern.encode("utf-16-le")
    data = (C.c_uint16 * (len(encoded) // 2)).from_buffer_copy(encoded)
    error = C.c_int32()
    regex = open_regex(data, len(data), 0, None, C.byref(error))
    if regex:
        close_regex(regex)
    return error.value

# Self-test: JVM permits an unmatched literal }, ICU must reject it.
if compile_icu(r"\{x}") <= 0 or compile_icu(r"\{x\}") > 0:
    raise SystemExit("ICU regression fixture did not discriminate Android grammar.")

failures = []
count = 0
for filename in FILES:
    body = (DATA / filename).read_text(encoding="utf-8")
    for match in re.finditer(r'Regex\(\s*"""(.*?)"""', body, re.DOTALL):
        pattern = match.group(1)
        # Interpolated expressions are exercised by Kotlin unit tests separately.
        if re.search(r"\$(?:[A-Za-z_]|\{)", pattern):
            continue
        count += 1
        error = compile_icu(pattern)
        if error > 0:
            line = body.count("\n", 0, match.start()) + 1
            failures.append(f"{filename}:{line}: ICU error {error}")
if failures:
    raise SystemExit("\n".join(failures))
print(f"Android ICU compatibility: {count} literal metadata regexes passed.")
