# Raya Gallery mark

Five blue-porcelain petals and one small center on Samudra blue (`#214A8E`).
The petals keep the original outline. The shaded edge is the only decorative
layer; no nested tile, gloss streak, or lettering.

- **Launcher:** full-bleed solid background + transparent sculpted foreground.
  Android masks the 108dp vectors; keep the mark inside the central 66dp circle.
- **Themed icon:** the same silhouette without depth or color. Android supplies
  the wallpaper tint.
- **Startup and UI:** the splash uses the low-detail silhouette. Welcome uses
  the launcher face on a small tile. Headers and states use the theme-tinted
  `FlowerMotif`, not the full launcher badge.
- **Docs:** [raya-icon.svg](assets/raya-icon.svg) is the masked presentation asset;
  never use it as the launcher input.

References: [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) and [Apple app-icon guidance](https://developer.apple.com/design/human-interface-guidelines/app-icons/).

## Ikon Raya

**Biru Limaraya** adalah ikon bawaan Raya: lima kelopak dengan gradasi biru dan latar putih. Ikon aplikasi ini tidak mengubah logo induk Limaraya. Android menentukan bentuk luar ikon dan bisa menerapkan warna sistem.

Di **Pengaturan → Tampilan → Ikon aplikasi**, seri utama juga memilih aksen warna pasangannya, tanpa mengubah mode Terang, Gelap, Sistem atau OLED. Aksen bisa diganti sendiri. Seri **Ikon warna-warni** hanya mengganti ikon. Lapisan vektor 108 dp dibuat dengan `python scripts/generate-launcher-icons.py`; tidak perlu aset raster atau paket ikon baru.
