# Raya Bloom · 2027

Raya keeps its five-petal geometry and negative space. **Artistic Blue** is the default on its blue field (#2948B8 → #111B42, a step deeper at night) in both appearances; picker icons never use a white or near-white field; the retired white alias stays registered only so an enabled launcher entry never vanishes, and devices on it migrate to the blue default. Colors use [Kala](https://kala.limaraya.com/) Artistic Blue #2948B8 and periwinkle. The launcher owns the outer mask; the production vector has no baked rounded corners.

![Six member Raya Bloom icon pairs](assets/raya-icon-catalog.svg)

| Member icon | Theme color | Seed |
| --- | --- | --- |
| Bobby (default, blue field) | Artistic Blue | #2948B8 |
| Sarah | Benang Merah | #8B263E |
| Kirana | Matahari | #E9BD42 |
| Aluna | Cahaya Persik | #914F69 |
| Naya | Glasier | #397579 |
| Keira | Ruang Hijau | #536B56 |

Exactly six launcher icons and six theme colors (26 Dec 2026), flower in
one color family over the theme-color field; Kirana's gold field takes
dark petals in light appearance and cream petals at night. Choosing a
member icon selects the matching theme color after a successful switch;
switching never changes System/Light/Dark/AMOLED, font or other display
preferences. No Material You, no custom color.

- **Settings → Appearance → App icon:** one horizontal carousel with the six member choices, all on colored fields. A previously installed legacy alias stays active until the user intentionally chooses a member icon; it is never force-changed.
- **Migration:** all 41 component IDs remain registered (36 shipped earlier plus five member editions), including compatibility-only legacy aliases. 38 opt-in fixed-appearance aliases supplement these IDs (79 total). Only Blue is enabled by default. Do not silently disable a previously selected launcher alias or change an existing accent on upgrade. The Blue alias displays its blue field in both appearances; the retired white MonoBlue alias is not offered and migrates to blue on launch.
- **Appearance:** the 19 appearance aliases (six member, twelve legacy curated, retired MonoBlue) have paired `drawable` and `drawable-night` foreground/background resources referenced from the same adaptive icon. Android resource selection supports night qualifiers (API 8+); all Raya-supported devices can resolve them, but actual home-screen redraw is controlled by the launcher. An OEM that ignores night qualification gets the default blue resources; an OEM cache may temporarily keep the last image until its normal refresh. Auto keeps the selected component ID. Fixed Light uses a separate alias with unqualified artwork (no night resource override). The switch requests launcher refresh, not a guarantee of timing. Raya never silently switches component IDs, kills the launcher or polls the device theme. Legacy dark and automatic aliases remain registered for upgrades; appearance reset does not silently switch the launcher alias. If Android themed icons are enabled on a supporting launcher, the shared monochrome layer takes precedence. In-app light/dark/OLED is separate from device icon appearance.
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

[Android resource qualifiers](https://developer.android.com/guide/topics/resources/providing-resources) · [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) · [Material 3](https://developer.android.com/develop/ui/compose/designsystems/material3)
