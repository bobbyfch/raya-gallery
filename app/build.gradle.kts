import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// The generated asset source is declared through AGP's Variant API so build
// ordering, incremental inputs and the editor treat cached documents correctly.
abstract class SyncRayaAboutAssets : DefaultTask() {
    @get:InputFile abstract val releaseNotes: RegularFileProperty
    @get:InputFile abstract val apacheLicense: RegularFileProperty
    @get:InputFile abstract val projectNotice: RegularFileProperty
    @get:OutputDirectory abstract val outputDirectory: DirectoryProperty

    @TaskAction fun generate() {
        val target = outputDirectory.get().asFile.resolve("about")
        target.mkdirs()
        releaseNotes.get().asFile.copyTo(target.resolve("release-notes.md"), overwrite = true)
        // Remove the obsolete historical photo-credit asset from incremental builds.
        target.resolve("filter-photo-credits.md").delete()
        apacheLicense.get().asFile.copyTo(target.resolve("apache-2.0.txt"), overwrite = true)
        projectNotice.get().asFile.copyTo(target.resolve("notice.txt"), overwrite = true)
    }
}
val syncRayaAboutAssets = tasks.register<SyncRayaAboutAssets>("syncRayaAboutAssets") {
    releaseNotes.set(rootProject.layout.projectDirectory.file("docs/CHANGELOG.md"))
    apacheLicense.set(rootProject.layout.projectDirectory.file("LICENSE"))
    projectNotice.set(rootProject.layout.projectDirectory.file("NOTICE"))
    outputDirectory.set(layout.buildDirectory.dir("generated/assets/rayaAbout"))
}
androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(syncRayaAboutAssets, SyncRayaAboutAssets::outputDirectory)
    }
}
android {
    namespace = "com.limaraya.raya"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.limaraya.raya"
        minSdk = 30
        targetSdk = 37
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val baseVersion = providers.gradleProperty("raya.baseVersion").get()
        val buildVersion = providers.gradleProperty("raya.versionName").orElse(baseVersion).get()
        val versionParts = buildVersion.substringBefore('-').split('.').map(String::toInt)
        require(versionParts.size == 3 && versionParts.drop(1).all { it in 0..99 }) {
            "Raya version must be major.minor.patch, with minor/patch below 100."
        }
        val baseCode = versionParts[0] * 10_000L + versionParts[1] * 100 + versionParts[2]
        val runNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        // Run numbers are global to this workflow. A future base bump may
        // advance the offset to the last run of the previous base.
        val runBase = providers.gradleProperty("raya.nightlyRunBase").orElse("0").get().toInt()
        require(runBase >= 0) { "Invalid nightly run base." }
        val computedCode = when {
            runNumber <= 0 -> baseCode
            "-nightly." in buildVersion || "-rc." in buildVersion -> {
                val offsetRun = runNumber - runBase
                require(offsetRun in 1..998) { "Prerelease range exhausted; bump raya.baseVersion and set raya.nightlyRunBase to the last run of the old base." }
                baseCode * 1_000 + offsetRun
            }
            else -> baseCode * 1_000 + 999
        }
        val overrideCode = providers.gradleProperty("raya.versionCode").orNull?.toLong()
        val resolvedCode = overrideCode ?: computedCode
        require(resolvedCode in 1..2_100_000_000L) { "Invalid Raya Android versionCode." }
        versionName = buildVersion
        versionCode = resolvedCode.toInt()
    }

    // Signing rilis resmi hanya aktif bila keystore lokal + password tersedia.
    // Keystore dan password TIDAK ada di repo (signing/ dan local.properties
    // di-gitignore): clone publik tetap bisa build debug dengan debug key
    // bawaan, sedangkan build resmi Bobby memakai keystore persisten yang
    // sama sejak v0.2.0 agar update in-place selalu bisa.
    // Password dibaca dari local.properties (raya.storePassword /
    // raya.keyPassword) atau environment RAYA_STORE_PASSWORD /
    // RAYA_KEY_PASSWORD.
    val localProps = Properties().apply {
        val f = rootProject.file("local.properties")
        if (f.exists()) f.inputStream().use { load(it) }
    }
    val rayaKeystore = file("../signing/raya.keystore")
    val rayaStorePassword =
        System.getenv("RAYA_STORE_PASSWORD") ?: localProps.getProperty("raya.storePassword")
    val rayaKeyPassword =
        System.getenv("RAYA_KEY_PASSWORD") ?: localProps.getProperty("raya.keyPassword")
    val hasRayaSigning =
        rayaKeystore.exists() && !rayaStorePassword.isNullOrBlank() && !rayaKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasRayaSigning) {
            create("raya") {
                storeFile = rayaKeystore
                storePassword = rayaStorePassword
                keyAlias = "raya"
                keyPassword = rayaKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            if (hasRayaSigning) signingConfig = signingConfigs.getByName("raya")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            if (hasRayaSigning) signingConfig = signingConfigs.getByName("raya")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    lint {
        checkReleaseBuilds = true
    }
    androidResources {
        ignoreAssetsPattern += "third_party_licenses.txt"
        ignoreAssetsPattern += "third_party_licenses.json"
        ignoreAssetsPattern += "THIRD_PARTY_NOTICE.txt"
    }
    packaging {
        jniLibs {
            // Runtime wajah hanya untuk ARM; x86 emulator tidak dibundel
            // agar APK universal tetap di bawah 12 MB.
            excludes += "lib/x86/liblitert*.so"
            excludes += "lib/x86_64/liblitert*.so"
            excludes += "lib/x86/libtensorflowlite*.so"
            excludes += "lib/x86_64/libtensorflowlite*.so"
            excludes += "lib/armeabi-v7a/liblitert*.so"
            excludes += "lib/armeabi-v7a/libtensorflowlite*.so"
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Bukti lisensi runtime sudah dibundel terstruktur di
            // assets/licenses; salinan mentah AAR tidak perlu dobel.
            excludes += "third_party_licenses.txt"
            excludes += "third_party_licenses.json"
            excludes += "THIRD_PARTY_NOTICE.txt"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Ikon memakai subset vector drawable lokal, berbasis Iconoir;
// material-icons tidak boleh ikut (ukuran dex belasan MB).
configurations.configureEach {
    exclude(group = "androidx.compose.material", module = "material-icons-core")
    exclude(group = "androidx.compose.material", module = "material-icons-core-android")
    exclude(group = "androidx.compose.material", module = "material-icons-extended")
    exclude(group = "androidx.compose.material", module = "material-icons-extended-android")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.ui)
    implementation(libs.androidx.media3.transformer)
    implementation(libs.androidx.media3.effect)
    // Coil tanpa artifact network; INTERNET hanya untuk updater.
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.coil.gif)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.coroutines.android)
    // People: deteksi + runtime dari Play services. Transitif berat yang
    // tidak dipakai jalur ini dibuang agar APK tetap di bawah 12 MB:
    // WorkManager/Room (unduh aset Play), fragment/viewpager lama.
    implementation(libs.play.services.mlkit.face.detection) {
        exclude(group = "androidx.fragment")
        exclude(group = "androidx.loader")
        exclude(group = "androidx.viewpager")
    }
    implementation(libs.play.services.litert) {
        exclude(group = "androidx.fragment")
        exclude(group = "androidx.loader")
        exclude(group = "androidx.viewpager")
        exclude(group = "androidx.work")
        exclude(group = "androidx.room")
        exclude(group = "androidx.sqlite")
        exclude(group = "com.google.android.play", module = "ai-delivery")
        exclude(group = "com.google.android.play", module = "asset-delivery")
        exclude(group = "com.google.android.play", module = "core-common")
        // API lama TFLite + Guava tidak dipakai jalur CompiledModel.
        exclude(group = "com.google.android.gms", module = "play-services-litert-compatibility")
        exclude(group = "com.google.guava")
        exclude(group = "com.google.errorprone")
        exclude(group = "com.google.j2objc")
        exclude(group = "org.jspecify")
    }
    implementation(libs.kotlinx.coroutines.play.services)
    // Unit test JVM murni (logika pengaturan + parser pencarian).
    testImplementation("junit:junit:4.13.2")
    // Host-JVM implementation of Android's org.json API.
    testImplementation("org.json:json:20240303")
    // Instrumented tests only; nothing here enters the release runtime.
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // Empty host activity for createComposeRule(); debug builds only.
    debugImplementation(platform(libs.androidx.compose.bom))
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
