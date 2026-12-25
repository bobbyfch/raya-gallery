# Tab Kamu / profil lokal — keputusan IA (25 Des 2026)

Bobby bertanya apakah Orang + Sumber AI sekalian masuk menu **+**, lalu
meminta redesain total halaman profil (avatar lokal, backup, pairing QR),
techstack terbaru, dan ATM (amati–tiru–modifikasi) layout app matang.

## Keputusan penempatan Orang + Sumber AI

**Bukan menu +.** Menu + adalah aksi *membuat* (koleksi manual, album
pintar). Orang dan Sumber AI adalah koleksi yang *dibuka* —
memasukkannya ke + mengaburkan makna + dan mengubur fitur di balik menu.
**Bukan chip, bukan ikon bilah atas** (dobel entri membingungkan).
Rumah utamanya satu: bagian **Temukan** (Orang, Sumber AI) berdampingan,
berlabel teks + penjelasan satu baris. Pola ini meniru Google Photos
(People/Places sebagai koleksi yang dibuka) dimodifikasi ke privasi
lokal Raya.

## Penyederhanaan 25 Des 2026 malam (screenshot Bobby)

- Nama tidak lagi tabrakan: **Temukan** (Orang/Sumber AI) vs **Album
  pintar** (smart album) vs **Koleksi saya** (manual); dulu dua-duanya
  "Otomatis".
- Menu ⋮ di Koleksi dihapus: isinya tumpang tindih — cadangan koleksi
  sudah terhubung dari kartu Cadangan lokal, "Atur tampilan" pindah jadi
  tombol **Atur** terlihat di kepala Pintasan.
- **Pintasan** (dulu Akses cepat) ubin ringkas 48dp; kartu aksi satu
  baris ikon+teks; ikon Pasangkan HP beda dari Sumber AI (perangkat,
  bukan sparkle); statistik profil satu baris.
- Avatar bawaan ilustrasi semi-Ghibli lima member Limaraya
  (`avatar_sarah/kirana/aluna/naya/keira.webp`, 512px, total ±141 KB,
  digenerate dari anchor wajah member, contact sheet
  `docs/assets/limaraya-avatars-contact-sheet.png`); default Sarah,
  foto sendiri tetap bisa dan menggantikan bawaan, hapus foto kembali
  ke bawaan. Pilihan tersimpan lokal (`ProfileStore`), tidak diunggah.

## Struktur tab Kamu

1. **Kepala profil lokal** — avatar bawaan/foto sendiri, nama tampilan
   opsional, statistik nyata satu baris, tanpa akun.
2. **Pintasan** — Favorit, Brankas, Arsip, Sampah, Tinjau cepat,
   Kenangan + tombol Atur.
3. **Koleksi** — bagian Temukan (Orang, Sumber AI), Koleksi saya,
   Album pintar; menu + tetap khusus membuat.
4. **Perangkat & cadangan** — cadangan lokal, pasangkan HP.

Preview mock dari token persis: `docs/assets/profile-redesign-preview.png`
(dark+light ±390px; metode render mock, bukan screenshot perangkat).

## Techstack + ATM (riset 25 Des 2026, sumber primer)

Referensi yang diamati: Google Photos Collections + chip status backup,
Samsung Gallery Menu/koleksi otomatis, Immich layar backup, Ente status
backup (selesai/menunggu/gagal), LocalSend kirim/terima + PIN, Quick Share
QR fallback + visibilitas berjangka. Ditiru: kartu status, konfirmasi
penerima berisi siapa/berapa, QR sebagai jalur setara, empty state yang
menjelaskan penyebab. Ditolak: avatar-akun + kuota cloud, auto-accept
default, mode link HTTP polos, visibilitas permanen.

Keputusan stack (ukuran/lisensi dari dokumentasi resmi 25 Des 2026):
- QR scan: ML Kit Barcode bundled +2,4 MB vs unbundled +200 KB (model
  unduhan pertama) vs Google Code Scanner tanpa izin kamera (modul Play
  services, UI Google). Dipilih jalur paling kecil yang jalan di POCO
  Bobby dengan kegagalan jujur bila modul belum siap.
- QR generate: qrcode-kotlin ±115 KB MIT / Nayuki MIT satu berkas /
  ZXing core ±589 KB maintenance mode.
- Transport: Nearby Connections (enkripsi + authentication digits, wajib
  GMS, izin nearby + ACCESS_LOCAL_NETWORK target 37) vs LAN HTTPS ala
  LocalSend (prepare-upload, token, sha256, fingerprint sertifikat) vs
  Wi-Fi Direct/Aware (UX/dukungan hardware bermasalah). QR berisi token
  sekali pakai + sidik jari kunci untuk autentikasi.
- Backup terenkripsi: age v1 scrypt (interop CLI, kage masih 0.x),
  libsodium Argon2id (native besar, format yatim), Tink (tanpa KDF
  passphrase), AES-GCM + PBKDF2 platform (nol dependensi, OWASP 600 ribu
  iterasi), security-crypto dideprecate total 2025 — ditolak.
- Stack Raya saat ini sudah mutakhir (AGP 9.5.3, Kotlin 2.5.0, Compose BOM
  2026.12.00, Coil 3.7.0, DataStore 1.3.0); tidak ada upgrade membabi
  buta di gelombang fitur.

## Backup + pairing yang diterapkan

- Cadangan `.rayabak`: AES-256-GCM, kunci PBKDF2-HMAC-SHA256 600.000
  iterasi, header sebagai AAD; isi koleksi (referensi+hash), album
  pintar, nama profil, opsional nama/centroid orang. Impor pratinjau +
  gabung, tidak menimpa. Ditolak: security-crypto (deprecated),
  libsodium/age untuk gelombang ini (dependensi native/format yatim
  vs nol dependensi platform; interop age dicatat sebagai kandidat).
- Pairing: QR berisi alamat LAN + port + token 256-bit sekali pakai
  10 menit; token tidak melintasi jaringan (bukti HMAC dua arah),
  frame AES-256-GCM kunci turunan token, kode konfirmasi 6 digit di
  kedua HP, penerima menyetujui daftar berkas, sha256 per berkas,
  masuk album "Raya Masuk". Scan QR Google Code Scanner (tanpa izin
  kamera, modul Play services), generate qrcode-kotlin MIT ±115 KB.
  Android 17: ACCESS_LOCAL_NETWORK. Belum teruji dua perangkat fisik.
