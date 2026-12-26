# Raya Gallery.
#
# WorkManager/Room diinstansiasi lewat refleksi, jadi R8 bisa membuang
# konstruktor yang
# diinstansiasi lewat refleksi (WorkDatabase_Impl, InputMerger). Akibatnya
# InitializationProvider meledak sebelum Activity dan aplikasi crash saat
# dibuka (Nightly 41a98a3, 25 Des 2026). Konstruktor itu wajib dipertahankan.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.InputMerger { <init>(); }
# Konfigurasi WorkManager on-demand dipanggil lewat antarmuka ini.
-keep class * implements androidx.work.Configuration$Provider {
    public androidx.work.Configuration getWorkManagerConfiguration();
}
# Worker koleksi otomatis diinstansiasi WorkManager lewat refleksi dengan
# nama kelas dari WorkRequest; konstruktornya wajib selamat dari R8.
-keep class * extends androidx.work.ListenableWorker {
    <init>(android.content.Context, androidx.work.WorkerParameters);
}
