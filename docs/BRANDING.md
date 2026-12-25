# Raya Bloom · 2027

Raya keeps its five-petal geometry and negative space. **Artistic Blue** is the default on its blue field (#2948B8 → #111B42, a step deeper at night) in both appearances; picker icons never use a white or near-white field; the retired white alias stays registered only so an enabled launcher entry never vanishes, and devices on it migrate to the blue default. Colors use [Kala](https://kala.limaraya.com/) Artistic Blue #2948B8 and periwinkle. The launcher owns the outer mask; the production vector has no baked rounded corners.

![Thirteen curated Raya Bloom icon pairs](assets/raya-icon-catalog.svg)

| Signature icon | Accent |
| --- | --- |
| Artistic Blue (default, blue field) | Artistic Blue |
| Anggrek | Orchid |
| Sakura | Pink |
| Toska | Teal |
| Rimba | Forest |
| Senja | Sunset |
| Ink | Monochrome |
| Sky (Langit) | Langit |

**Multicolor:** Color 01, 02, 05, 07 and 09. Each sits on Kala midnight, a step deeper at night. Their petals are intentionally different colors rather than a fixed UI palette. On Android 12+ choosing one selects Material You. Android 11 preserves the current accent because wallpaper dynamic color is unavailable. Users can override the accent afterward; switching an icon never changes System/Light/Dark/AMOLED, font or other display preferences. Accent changes only after a successful launcher switch.

- **Settings → Appearance → App icon:** one horizontal carousel with 13 choices, all on colored fields. A previously installed Auto or Dark alias stays active until the user intentionally chooses another icon.
- **Migration:** all 36 already-shipped component IDs remain registered, including 22 compatibility-only aliases. 28 opt-in fixed-appearance aliases supplement these IDs (64 total). Only Blue is enabled by default. Do not silently disable a previously selected launcher alias or change an existing accent on upgrade. The Blue alias displays its blue field in both appearances; the retired white MonoBlue alias is not offered and migrates to blue on launch.
- **Appearance:** the 14 choices have paired `drawable` and `drawable-night` foreground/background resources referenced from the same adaptive icon. Android resource selection supports night qualifiers (API 8+); all Raya-supported devices can resolve them, but actual home-screen redraw is controlled by the launcher. An OEM that ignores night qualification gets the default blue resources; an OEM cache may temporarily keep the last image until its normal refresh. Auto keeps the selected component ID. Fixed Light uses a separate alias with unqualified artwork (no night resource override). The switch requests launcher refresh, not a guarantee of timing. Raya never silently switches component IDs, kills the launcher or polls the device theme. Legacy dark and automatic aliases remain registered for upgrades; appearance reset does not silently switch the launcher alias. If Android themed icons are enabled on a supporting launcher, the shared monochrome layer takes precedence. In-app light/dark/OLED is separate from device icon appearance.
- **Android 11+:** adaptive 108 dp foreground and background, common 66 dp-safe monochrome silhouette and round default. Android applies the mask. API 33+ switches aliases atomically; older versions enable first and attempt recovery on failure.
- **Assets:** [artwork master](assets/raya-icon.svg), [catalog recipe](assets/raya-icon-catalog.json), [store icon](assets/raya-store-icon.png). Welcome uses the default artwork; About reflects the selected launcher icon and appearance. A launcher may cache icons or invalidate shortcuts; device behavior still needs verification.

Regenerate and check:
```sh
python3 scripts/generate-launcher-icons.py
python3 scripts/check-launcher-icons.py
```

README uses a raster preview derived from the generated catalog (not a separate artwork master). Refresh after catalog edits:

```sh
inkscape docs/assets/raya-icon-catalog.svg --export-type=png --export-filename=/tmp/raya-icon-catalog.png --export-width=1380
magick /tmp/raya-icon-catalog.png -quality 90 docs/assets/raya-icon-catalog.webp
```

[Android resource qualifiers](https://developer.android.com/guide/topics/resources/providing-resources) · [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) · [Material 3 dynamic color](https://developer.android.com/develop/ui/compose/designsystems/material3)
