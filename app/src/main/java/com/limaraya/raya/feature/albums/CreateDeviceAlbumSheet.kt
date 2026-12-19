package com.limaraya.raya.feature.albums

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.limaraya.raya.data.DEVICE_ALBUM_AUTHORITY
import com.limaraya.raya.data.DeviceAlbumCreation
import com.limaraya.raya.data.DeviceAlbumParent
import com.limaraya.raya.data.DeviceAlbumsStore
import com.limaraya.raya.data.SelectionFolder
import com.limaraya.raya.data.inspectDeviceAlbumParent
import com.limaraya.raya.data.t
import com.limaraya.raya.data.validDeviceAlbumName
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateDeviceAlbumSheet(
    onDismiss: () -> Unit,
    onCreated: (SelectionFolder) -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { DeviceAlbumsStore(context) }
    val scope = rememberCoroutineScope()
    val createdCallback by rememberUpdatedState(onCreated)
    var name by rememberSaveable { mutableStateOf("") }
    var selectedTree by rememberSaveable { mutableStateOf<Uri?>(null) }
    var parentRevision by remember { mutableIntStateOf(0) }
    var parent by remember { mutableStateOf<DeviceAlbumParent?>(null) }
    var creationActive by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun notWritableMessage() = t(
        "Choose a writable Pictures or DCIM folder on this device or SD card.",
        "Pilih folder Pictures atau DCIM yang bisa ditulis di perangkat atau kartu SD.",
    )

    LaunchedEffect(selectedTree, parentRevision) {
        val tree = selectedTree ?: return@LaunchedEffect
        parent = inspectDeviceAlbumParent(context, tree)
        if (parent == null) {
            selectedTree = null
            error = notWritableMessage()
        }
    }
    val pickParent = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uri = data.data
        if (uri == null || data.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION == 0) {
            parent = null
            selectedTree = null
            error = notWritableMessage()
            return@rememberLauncherForActivityResult
        }
        error = null
        parent = null
        selectedTree = uri
        parentRevision++
    }
    val cleanName = validDeviceAlbumName(name)

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !creationActive },
    )
    ModalBottomSheet(onDismissRequest = { if (!creationActive) onDismiss() }, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                t("New device album", "Album perangkat baru"),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
            )
            val done = notice
            if (done != null) {
                Text(done, style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(t("Done", "Selesai"))
                }
            } else {
                OutlinedTextField(
                    value = name,
                    onValueChange = { value -> name = value.take(240); error = null },
                    enabled = !creationActive,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(t("Album name", "Nama album")) },
                    isError = name.isNotBlank() && cleanName == null,
                    supportingText = if (name.isNotBlank() && cleanName == null) {
                        { Text(t("Use up to 60 characters. No slashes or reserved names.",
                            "Maksimal 60 karakter. Jangan pakai garis miring atau nama khusus.")) }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                val location = parent?.location
                Text(
                    if (location != null) {
                        val volume = if (location.volume == "external_primary") t("Device", "Perangkat")
                            else t("SD card", "Kartu SD") + " · " + location.volume
                        "$volume / ${location.path.trimEnd('/')}"
                    } else if (selectedTree != null && error == null) {
                        t("Checking folder…", "Memeriksa folder…")
                    } else t("Choose Pictures or DCIM on your device.", "Pilih Pictures atau DCIM di perangkat."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    enabled = !creationActive,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        try {
                            val initial = parent?.let {
                                DocumentsContract.buildDocumentUriUsingTree(it.tree, it.documentId)
                            } ?: DocumentsContract.buildDocumentUri(DEVICE_ALBUM_AUTHORITY, "primary:Pictures")
                            pickParent.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                                putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                                putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                                    or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
                            })
                        } catch (_: ActivityNotFoundException) {
                            error = t("The system folder picker is unavailable.", "Pemilih folder sistem tidak tersedia.")
                        } catch (_: SecurityException) {
                            error = t("The system folder picker could not open.", "Pemilih folder sistem gagal dibuka.")
                        }
                    },
                ) {
                    Text(if (parent == null) t("Choose folder", "Pilih folder") else t("Change folder", "Ganti folder"))
                }
                error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Button(
                    enabled = cleanName != null && parent != null && !creationActive,
                    onClick = {
                        if (creationActive) return@Button
                        val tree = parent?.tree ?: return@Button
                        val title = cleanName ?: return@Button
                        creationActive = true
                        error = null
                        scope.launch {
                            try {
                                when (val result = store.create(tree, title)) {
                                    is DeviceAlbumCreation.Created -> createdCallback(result.folder)
                                    DeviceAlbumCreation.InvalidName ->
                                        error = t("Choose a valid album name.", "Pilih nama album yang valid.")
                                    DeviceAlbumCreation.InvalidParent -> {
                                        parent = null
                                        selectedTree = null
                                        error = notWritableMessage()
                                    }
                                    DeviceAlbumCreation.Duplicate ->
                                        error = t("That name is already in use in this folder.", "Nama itu sudah dipakai di folder ini.")
                                    DeviceAlbumCreation.Failed ->
                                        error = t("Couldn't create the folder. Check the location and try again.",
                                            "Folder gagal dibuat. Periksa lokasi lalu coba lagi.")
                                    DeviceAlbumCreation.CreatedWithoutListing ->
                                        notice = t("Folder created. It will appear in Raya once it contains photos or videos.",
                                            "Folder dibuat. Folder akan muncul di Raya setelah berisi foto atau video.")
                                    is DeviceAlbumCreation.ProviderRenamed ->
                                        notice = t("The device created ${result.actualName} instead. No empty album was saved in Raya.",
                                            "Perangkat membuat ${result.actualName}. Tidak ada album kosong yang disimpan di Raya.")
                                }
                            } finally {
                                creationActive = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (creationActive) t("Creating…", "Membuat…") else t("Create album", "Buat album")) }
            }
        }
    }
}
