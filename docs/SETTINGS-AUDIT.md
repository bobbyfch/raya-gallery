# Settings audit

Audited 2026-12-19 (wave C). Every `RayaSettings` field (56) was
traced to a code consumer outside Settings/Prefs. Result:
56 works, 0 dead, 0 removed. Verification method per group:

| Group | Consumer | How verified |
|---|---|---|
| Language | I18n, MainActivity | code trace + instant switch |
| Grid (corner/spacing/header/layout/badges) | MediaGrid | code trace |
| Album columns | AlbumsScreen, RayaViewModel | code trace |
| Bottom bar labels, motif, touch targets | MainActivity, TimelineScreen | code trace |
| Font scale, custom accent, high contrast | Theme | code trace |
| Motion | Theme, BottomBar, MediaGrid, MainActivity | code trace |
| Haptics + intensity | BottomBar, MediaGrid, Albums, Viewer, Tools | code trace |
| Viewer (swipe sensitivity, double tap, filmstrip, info panel, max zoom) | ViewerScreen | code trace |
| Video (autoplay, loop, mute, PiP, seek, volume/brightness gestures, keep screen on) | ViewerScreen, MainActivity | code trace |
| GIF autoplay | MediaGrid, ViewerScreen (Coil AnimatedImageDecoder, repeatCount) | code trace; device check pending |
| Share Aman strip toggles + Aman+ size/quality/format + GPS warning | ShareAmanPlus, ShareSheet | code trace |
| App lock, auto-lock, screenshot blocking | MainActivity | code trace |
| Hide hidden from search, smart albums, trash days, delete confirm, pinch month | Search, Albums, MediaGrid | code trace |
| Search history toggle | Prefs.addSearchHistory checks toggle atomically | code trace |
| Fuzzy search | SearchScreen | code trace |
| Thumbnail cache limit | RayaApplication disk cache + SharedPreferences bridge | code trace; note: local URIs rarely use disk cache, memory cache matters more |

Recommended values: `data/Recommendations.kt`. Design defaults are
the recommendation; device-adaptive rules (RAM → cache/GIF/Aman+
size, refresh rate → motion, density → album columns) are unit
tested per device class. Settings root has "Apply all
recommendations"; rows at the recommended value show a
"✓ Recommended" chip; section reset returns to defaults.

Preview: the sticky live preview is gone. Visual submenus show the
preview inline at the top; it scrolls away with the list.
