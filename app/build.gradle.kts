import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.limaraya.raya"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "com.limaraya.raya"
        minSdk = 30
        targetSdk = 36
        // versionCode selalu naik: nightly = basis*1000 + nomor run
        // GitHub Actions, milestone Release = basis*1000 + 999 (di
        // atas nightly basis sama). Workflow lama hanya mengirim
        // kode basis, jadi hitungan final di sini.
        val rayaVersionName =
            (findProperty("raya.versionName") as String?) ?: "0.5.0"
        val rayaBaseCode =
            (findProperty("raya.versionCode") as String?)?.toInt() ?: 500
        val rayaRunNumber =
            System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
        versionName = rayaVersionName
        versionCode = when {
            rayaRunNumber <= 0 -> rayaBaseCode
            rayaVersionName.contains("nightly") ->
                rayaBaseCode * 1000 + rayaRunNumber
            else -> rayaBaseCode * 1000 + 999
        }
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
                "proguard-rules.pro"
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
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Ikon memakai subset Material Symbols sebagai vector drawable sendiri;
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
    // Coil tanpa artifact network; INTERNET hanya untuk updater.
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.coil.gif)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.kotlinx.coroutines.android)
    // Unit test JVM murni (logika pengaturan + parser pencarian).
    testImplementation("junit:junit:4.13.2")
    // Host-JVM implementation of Android's org.json API.
    testImplementation("org.json:json:20240303")
}
