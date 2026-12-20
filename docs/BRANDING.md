# Ikon Raya Gallery

**Biru Limaraya** adalah ikon bawaan Raya: lima kelopak dengan gradasi biru di atas latar putih. Ikon aplikasi ini tidak mengubah logo induk Limaraya.

- **Launcher.** Dua lapisan vektor 108 dp, tanpa bentuk luar atau bayangan bawaan. Android menentukan mask; kelopak berada dalam area aman 66 dp. Ikon bertema sistem menggunakan siluet monokrom yang sama.
- **Aplikasi.** Splash memakai siluet ringan; Welcome dan Tentang memakai ikon Biru Limaraya. Dekorasi di dalam app tetap mengikuti aksen tema.
- **Pengaturan → Tampilan → Ikon aplikasi.** Seri utama mengatur ikon dan aksen pasangannya tanpa mengubah mode Terang, Gelap, Sistem atau OLED. Aksen bisa diganti sendiri. Seri **Ikon warna-warni** hanya mengganti ikon.
- **Dokumentasi.** [Ikon Raya untuk presentasi](assets/raya-icon.svg) memakai bentuk luar sendiri; jangan gunakan aset ini sebagai lapisan launcher.

Regenerasi XML dan lembar preview dengan `python scripts/generate-launcher-icons.py --preview /tmp/raya-icons.svg`.

Referensi: [Android adaptive icons](https://developer.android.com/develop/ui/compose/system/icon_design_adaptive) dan [Apple app-icon guidance](https://developer.apple.com/design/human-interface-guidelines/app-icons/).
