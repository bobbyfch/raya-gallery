# Raya Gallery.
#
# WorkManager/Room hanya masuk lewat transitif runtime wajah Play services
# dan tidak dirujuk kode aplikasi, jadi R8 membuang konstruktor yang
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

# Akar NPE pemindaian wajah 26 Des 2026 (diagnostik tahap ModelHash,
# getClass() on null, build 9fccacf): ML Kit menemukan component
# registrar-nya (FaceRegistrar, VisionCommonRegistrar,
# CommonComponentRegistrar) lewat NAMA KELAS di meta-data manifest
# MlKitComponentDiscoveryService, bukan lewat rujukan kode. R8 membuang /
# mengganti nama registrar itu di build minified, MlKit.initialize tidak
# mendaftarkan apa pun, lalu FaceDetection.getClient() meledak NPE.
# Kelas yang ditemukan lewat nama di manifest wajib dipertahankan utuh.
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
-keep class com.google.mlkit.common.internal.MlKitComponentDiscoveryService { *; }
-keep class com.google.firebase.components.ComponentDiscoveryService { *; }
