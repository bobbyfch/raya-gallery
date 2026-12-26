# Settings audit

Current state: 26 Dec 2026 simplification (less is more). Static audit of
stored settings, real call sites, UI, serialization and reset paths.
Runtime/visual checks are separate; this is not a claim that every setting
passed on a physical device.

Design direction: Material 3 standard + Kala tokens + Apple principles
(clarity, deference, depth only where needed), not Material Expressive,
not an iOS clone. The photo is the hero; chrome defers to it. Good
defaults are chosen for the user, system settings are respected, and
frequent/contextual actions live near their feature.

## Five sections, 41 rows

| Section | Rows |
| --- | --- |
| Tampilan (12) | Bahasa, Ikon aplikasi, Tema, Warna tema, Jenis huruf (Limaraya/Sistem), Kolom Momen, Layout grid, Kepala tanggal (Lengkap/Ringkas), Ukuran huruf, Kontras tinggi, Target sentuh besar, Gerak antarmuka (Penuh/Ringan/Mati; reduce-motion sistem tetap menang) |
| Viewer & gerak (7) | Getaran sentuh, Ketuk dua kali (Zoom/Favorit), Jeda slideshow, Video diputar otomatis, GIF animasi diputar otomatis, Filmstrip, Putar GIF di grid |
| Privasi & berbagi (4) | Mode bagikan bawaan, Kunci Raya, Kunci otomatis, Blokir screenshot seluruh aplikasi (termasuk screenshot sendiri; Brankas selalu terblokir) |
| Koleksi & hapus (7) | Pengelompokan otomatis (Orang + Sumber AI on/off; off keeps existing groups), Kelompokkan foto mirip (one toggle: bursts + similar), Kenangan (pintasan di Momen), Saat menghapus (one choice incl. no-ask), Izin kelola media, Simpan riwayat pencarian (off keeps existing history), Hapus riwayat pencarian |
| Perangkat & tentang (11) | Widget foto, Cadangan lokal, Pasangkan HP, Tentang Raya Gallery, Tautan kreator dan proyek, Cek pembaruan otomatis (launch only; manual check always works), Cek pembaruan, Catatan rilis, Laporan crash, Lisensi aplikasi, Privasi local-first |

Section id `perangkat-cadangan` is kept for source-check stability; the
visible title is "Perangkat & tentang".

Removed: settings search, the recommendation system and its chips,
settings export/import JSON (redundant with `.rayabak` backup), tab
reorder (long-press scrub navigation remains), custom accent picker,
Material You, DM Sans font choice, and roughly sixty toggles/sliders.

## Returned choices (26 Dec 2026, after Bobby: too sparse)

Eight rows came back because behavior genuinely differs between people
and the code already honored the fields: interface motion, double-tap
action, filmstrip, GIF playback in the grid, app-wide screenshot
blocking, Memories shortcut, saving search history, and automatic
update checks. Everything else removed stays absolute (pinned below):
half-safe sharing, badge/spacing/tab-order cosmetics, performance and
cache numbers, and the update channel are design decisions, not
preferences. Search-history saving is honored inside the DataStore edit
in `PrefsStore.addSearchHistory`; turning it off keeps existing history.
Automatic update checking gates only the launch check in MainActivity.

## Pinning

`RayaSettings` fields stay for backup compatibility; removed choices are
pinned to design decisions and old stored values are normalized at one
door, `RayaSettings.fromMap`. Examples: badges duration/AI/favorite on,
quality/app/format off; thumbnail corner/spacing 2dp/2dp; tab labels on,
order fixed; flower motif on; info panel default off; max zoom
6; resume on, loop off, start-muted off, auto PiP on, HDR and editor
suggestions on, seek step 10s, volume/brightness gestures on, keep
screen on during video; Safe sharing strips GPS, device
EXIF, XMP/IPTC, AI label and filename as one package (never half-safe);
Void fixed 2048px/JPEG/quality 85; GPS warning in Original always on;
Vault screenshot blocking always on; hidden albums hidden from
search; automatic collections has its own on/off switch (default on) plus a persistent pause; pinch-by-month
and fuzzy search on; Trash days-left shown;
gallery performance Automatic, thumbnail cache 256 MB.

Still contextual, not Settings rows: album columns (pinch in the album
list writes `albumColumns`, separate from Moments columns because album
covers need a different base density) and hide screenshots/downloads in
Moments.

## Six colors, six icons, six avatars

Theme colors and launcher icons are exactly six, named for Bobby and the
five members, seeds from kala.limaraya.com/warna: Bobby Artistic Blue
#2948B8, Sarah Benang Merah #8B263E, Kirana Matahari #E9BD42, Aluna
Cahaya Persik #914F69, Naya Glasier #397579, Keira Ruang Hijau #536B56.
Kirana's seed stays exact; `accentScheme` contrast-adjusts the scheme
to 4.5:1 and the picker swatch shows the seed with a luminance-aware
checkmark. Old accents migrate to the nearest member color (Material
You/custom/monochrome/blues to Bobby). Legacy launcher aliases stay
registered with fixed Light/Dark variants; a legacy installed icon
stays until its owner picks a member icon. Built-in avatars are the five
members + Bobby; a stored animal/fantasy slug migrates to Bobby. Upload
own photo remains.

## Updates

The update channel is derived from the installed build's versionName
(`-nightly.` / `-rc.N` / plain), never a user setting, so Nightly users
keep receiving Nightly and Stable users stay on Stable. Launch checking
runs only when "Cek pembaruan otomatis" is on (default on); the manual
check in Settings always works.

## Reset

Per-section reset is kept where simple and only covers fields still
offered. Privacy reset returns sharing to Safe, turns app-wide screenshot
blocking off, and never touches the app lock; collections reset never
deletes search history; device/about reset only turns automatic update
checks back on.

## Verification

- Static trace from `RayaSettings`/`SettingsScreen` to consumers,
  source-check scripts, and unit tests for pinning, migration, reset
  scope, six colors/icons/avatars and build-derived channel.
- CI is the compile gate; physical-device QA (POCO F6) is separate and
  still required for launcher redraw, TalkBack, font scale and playback.
