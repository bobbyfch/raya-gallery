package com.limaraya.raya.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.RELEASES_PAGE
import com.limaraya.raya.data.ReleaseInfo
import com.limaraya.raya.data.Updater
import com.limaraya.raya.data.t
import kotlinx.coroutines.launch

/**
 * Popup versi baru. Alur persis: Update -> izin install dulu ->
 * unduh -> verifikasi -> install sistem.
 */
@Composable
fun UpdateDialog(info: ReleaseInfo, required: Boolean = false, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember(info.apkName) { mutableStateOf("ask") }
    var progress by remember(info.apkName) { mutableFloatStateOf(0f) }
    var error by remember(info.apkName) { mutableStateOf<String?>(null) }

    fun startDownload() {
        phase = "downloading"
        scope.launch {
            when (val result = Updater.downloadAndVerify(context, info) {
                progress = it
            }) {
                is Updater.Result.Ready -> {
                    phase = "installing"
                    runCatching { Updater.install(context, result.file) }
                        .onFailure {
                            error = t(
                                "Could not open the installer. Get the APK from GitHub Releases instead.",
                                "Tidak bisa membuka pemasang. Ambil APK dari GitHub Releases saja.",
                            )
                            phase = "error"
                        }
                        .onSuccess { if (required) phase = "awaitInstall" else onDismiss() }
                }
                is Updater.Result.Failed -> {
                    error = t(result.reasonEn, result.reasonId)
                    phase = "error"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!required && phase != "downloading") onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !required, dismissOnClickOutside = !required),
        title = { Text(if (required) t("Update required", "Pembaruan diperlukan") else t("Update available", "Pembaruan tersedia")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (phase) {
                    "permission" -> Text(
                        t(
                            "Allow Raya to install apps from this source. Then come back and tap Update.",
                            "Izinkan Raya memasang aplikasi dari sumber ini. Setelah kembali, ketuk Perbarui.",
                        ),
                    )
                    "downloading" -> {
                        Text(t("Downloading update…", "Mengunduh pembaruan…"))
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    "error" -> Text(error ?: "")
                    "awaitInstall" -> Text(t("Confirm installation in Android. If you cancelled, you can retry.",
                        "Konfirmasi pemasangan di Android. Kalau tadi dibatalkan, kamu bisa coba lagi."))
                    else -> Text(info.title)
                }
            }
        },
        confirmButton = {
            when (phase) {
                "permission" -> TextButton(onClick = {
                    if (Updater.requestInstallPermission(context)) {
                        phase = "ask"
                    } else {
                        error = t(
                            "Couldn't open install settings on this device.",
                            "Pengaturan izin pemasangan tidak bisa dibuka di perangkat ini.",
                        )
                        phase = "error"
                    }
                }) { Text(t("Open permission settings", "Buka pengaturan izin")) }
                "downloading", "installing" -> {}
                "error" -> if (required) TextButton(onClick = { phase = "ask"; error = null }) {
                    Text(t("Retry", "Coba lagi"))
                } else TextButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)),
                        )
                    }
                    onDismiss()
                }) { Text(t("Open GitHub Releases", "Buka GitHub Releases")) }
                else -> TextButton(onClick = {
                    if (!Updater.canInstall(context)) {
                        phase = "permission"
                    } else {
                        startDownload()
                    }
                }) { Text(t("Update", "Perbarui")) }
            }
        },
        dismissButton = {
            if (phase != "downloading") {
                TextButton(onClick = onDismiss) {
                    Text(if (required) t("Exit", "Keluar") else t("Later", "Nanti"))
                }
            }
        },
    )
}
