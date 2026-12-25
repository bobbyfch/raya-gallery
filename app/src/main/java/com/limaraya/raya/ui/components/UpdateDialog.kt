package com.limaraya.raya.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import kotlinx.coroutines.CancellationException

/**
 * Popup versi baru. Alur persis: Update -> izin install dulu ->
 * unduh -> verifikasi -> install sistem.
 */
@Composable
fun UpdateDialog(
    info: ReleaseInfo, required: Boolean = false,
    onRetryRequired: (suspend () -> Unit)? = null,
    onDismiss: () -> Unit,
) {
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

    val releaseLabel = remember(info.title, info.tag) {
        info.title.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: info.tag
    }
    val locale = com.limaraya.raya.data.I18n.locale
    val packageSize = remember(info.apkSize, locale) {
        java.text.NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 1 }
            .format(info.apkSize / 1_000_000.0) + " MB"
    }
    RayaDialog(
        contextLabel = "Raya Gallery",
        onDismissRequest = { if (!required && phase != "downloading") onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !required, dismissOnClickOutside = !required),
        title = if (required) t("Update required", "Pembaruan diperlukan") else t("Update available", "Pembaruan tersedia"),
        message = {
            val body = when (phase) {
                "permission" -> t(
                    "Allow installs from Raya, then come back and update.",
                    "Izinkan pemasangan dari Raya, lalu kembali dan ketuk Perbarui.",
                )
                "downloading" -> t("Downloading update…", "Mengunduh pembaruan…")
                "refreshing" -> t("Checking current release…", "Memeriksa rilis terbaru…")
                "installing" -> t("Opening Android installer…", "Membuka pemasang Android…")
                "error" -> error.orEmpty()
                "awaitInstall" -> t("Confirm the install in Android. You can retry if cancelled.",
                    "Konfirmasi pemasangan di Android. Coba lagi jika dibatalkan.")
                else -> "$releaseLabel · $packageSize"
            }
            if (phase == "ask") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 38.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(releaseLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (info.apkSize > 0) Text(packageSize, style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else Text(body, color = if (phase == "error") MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant)
            if (phase == "downloading") {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        actions = {
            when (phase) {
                "permission" -> RayaDialogPrimary(t("Open install settings", "Buka pengaturan izin"), onClick = {
                    if (Updater.requestInstallPermission(context)) {
                        phase = "ask"
                    } else {
                        error = t(
                            "Couldn't open install settings on this device.",
                            "Pengaturan izin pemasangan tidak bisa dibuka di perangkat ini.",
                        )
                        phase = "error"
                    }
                })
                "downloading", "installing", "refreshing" -> Unit
                "error" -> if (required) {
                    RayaDialogPrimary(t("Retry", "Coba lagi"), onClick = {
                        if (onRetryRequired == null) { phase = "ask"; error = null }
                        else {
                            phase = "refreshing"
                            scope.launch {
                                try {
                                    onRetryRequired()
                                    phase = "ask"
                                    error = null
                                } catch (cancel: CancellationException) { throw cancel }
                                catch (_: Exception) {
                                    phase = "error"
                                    error = t("Could not check the current release.", "Rilis terbaru tidak dapat diperiksa.")
                                }
                            }
                        }
                    })
                } else {
                    RayaDialogPrimary(t("Open releases", "Buka catatan rilis"), onClick = {
                        val opened = runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_PAGE)),
                            )
                        }.isSuccess
                        if (!opened) android.widget.Toast.makeText(context, t(
                            "Could not open the releases page.", "Catatan rilis tidak dapat dibuka."),
                            android.widget.Toast.LENGTH_SHORT).show()
                        onDismiss()
                    })
                }
                else -> RayaDialogPrimary(
                    if (phase == "awaitInstall") t("Retry install", "Coba pasang lagi") else t("Update", "Perbarui"),
                    onClick = {
                        if (!Updater.canInstall(context)) {
                            phase = "permission"
                        } else {
                            startDownload()
                        }
                    },
                )
            }
            if (phase != "downloading") {
                RayaDialogSecondary(if (required) t("Exit Raya", "Keluar dari Raya") else t("Later", "Nanti"),
                    onClick = onDismiss)
            }
        },
    )
}
