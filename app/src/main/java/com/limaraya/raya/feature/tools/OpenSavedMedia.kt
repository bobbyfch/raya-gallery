package com.limaraya.raya.feature.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.limaraya.raya.data.t

/** Only grants read access to the one export explicitly selected by the user. */
internal fun openSavedMedia(context: Context, uri: Uri, mimeType: String) {
    val request = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(request) }.onFailure {
        Toast.makeText(
            context,
            t("Open your copy in Pictures/Raya.", "Buka salinannya di Pictures/Raya."),
            Toast.LENGTH_SHORT,
        ).show()
    }
}
