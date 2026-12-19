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
fun UpdateDialog(info: ReleaseInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf("ask") }
    var progress by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf<String?>(null) }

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
                        .onSuccess { onDismiss() }
                }
                is Updater.Result.Failed -> {
                    error = t(result.reasonEn, result.reasonId)
                    phase = "error"
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (phase != "downloading") onDismiss() },
        title = {
            Text(
                t("Update available", "Pembaruan tersedia") + " · " + info.title,
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                when (phase) {
                    "permission" -> Text(
                        t(
                            "Android needs your permission to let Raya install updates. " +
                                "Allow it on the next screen, come back, and tap Update again. " +
                                "Nothing is downloaded before that.",
                            "Android butuh izinmu agar Raya bisa memasang pembaruan. " +
                                "Izinkan di layar berikutnya, kembali, lalu tap Update lagi. " +
                                "Tidak ada yang diunduh sebelum itu.",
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
                    else -> Text(
                        info.notes.ifBlank {
                            t(
                                "A newer Raya build is on GitHub.",
                                "Build Raya yang lebih baru ada di GitHub.",
                            )
                        },
                    )
                }
            }
        },
        confirmButton = {
            when (phase) {
                "permission" -> TextButton(onClick = {
                    Updater.requestInstallPermission(context)
                    phase = "ask"
                }) { Text(t("Open permission settings", "Buka pengaturan izin")) }
                "downloading", "installing" -> {}
                "error" -> TextButton(onClick = {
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
                }) { Text(t("Update", "Update")) }
            }
        },
        dismissButton = {
            if (phase != "downloading") {
                TextButton(onClick = onDismiss) {
                    Text(t("Later", "Nanti"))
                }
            }
        },
    )
}
