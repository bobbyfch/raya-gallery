"""Guard the deliberate no-animation defaults on the hot browsing path."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1] / "app/src/main/java/com/limaraya/raya"
tools = (root / "feature/tools/ToolsScreen.kt").read_text()
grid = (root / "ui/components/MediaGrid.kt").read_text()
you = (root / "feature/collections/CollectionsScreen.kt").read_text()
thumb = (root / "ui/components/Thumb.kt").read_text()
prefs = (root / "data/Prefs.kt").read_text()
main = (root / "MainActivity.kt").read_text()

assert "columns = GridCells.Fixed(2)" in tools
assert not re.search(r"items\([^\n]*span\s*=", tools)
assert all('contentType = "heading"' in line for line in tools.splitlines() if "GridItemSpan(maxLineSpan)" in line)
# Personal shortcuts use the same lazy grid, never a full-width last row.
assert "columns = GridCells.Fixed(columns)" in you
personal = [line for line in you.splitlines() if 'key = "personal:' in line]
assert len(personal) == 6 and all("span" not in line for line in personal)
assert 'key = "personal:quick-review"' in you and 'key = "personal:memories"' in you
assert 'R.drawable.ic_raya_check_square_light' in you
assert ".animateItem(" not in tools and ".animateItem(" not in grid and ".animateItem(" not in you
assert "SharedTransitionLayout(" not in main and ".sharedBounds(" not in grid
assert ".crossfade(false)" in thumb
assert "val gifGridAutoplay: Boolean = false" in prefs
assert "settings.gifGridAutoplay" in grid and "gridState.isScrollInProgress" in grid
assert "thumbnailRevisionKey()" in grid and "thumbnailRevisionKey()" in thumb
print("PASS: two-column Tools and You; instantaneous thumbnails; idle-only optional gallery animation; revision-aware cache.")
