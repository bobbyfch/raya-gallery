package com.limaraya.raya.data

import android.content.Context
import java.io.DataInputStream
import java.io.DataOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal data class FolderRetryRow(
    val sourceRevision: String,
    val destination: SelectionFolder,
    val destinationVersion: String,
)

internal data class FolderTransferReceipt(
    val mode: SelectionTransferMode,
    val progress: SelectionTransferProgress,
    val inProgress: Boolean,
    val stopped: Boolean,
    val retry: List<FolderRetryRow> = emptyList(),
)

internal fun SelectionTransferStatus.canRetryFolderTransfer(): Boolean = when (this) {
    SelectionTransferStatus.ReadFailed, SelectionTransferStatus.WriteFailed,
    SelectionTransferStatus.VerificationFailed, SelectionTransferStatus.PermissionDenied -> true
    else -> false
}

/** Latest organizer run only. Keeps destination folders and progress, never media bytes or plaintext source identities. */
internal object FolderTransferReceipts {
    private const val schema = 1
    private const val maxRetryRows = 10_000
    private val lock = Mutex()

    internal fun read(input: DataInputStream): FolderTransferReceipt? {
        if (input.readInt() != schema) return null
        val mode = SelectionTransferMode.entries.getOrNull(input.readInt()) ?: return null
        val progress = SelectionTransferProgress(
            total = input.readInt(), processed = input.readInt(), succeeded = input.readInt(),
            failed = input.readInt(), skipped = input.readInt(),
        )
        require(progress.processed in 0..progress.total)
        require(progress.succeeded >= 0 && progress.failed >= 0 && progress.skipped >= 0)
        require(progress.succeeded.toLong() + progress.failed + progress.skipped == progress.processed.toLong())
        val active = input.readBoolean()
        val stopped = input.readBoolean()
        val count = input.readInt()
        require(count in 0..minOf(maxRetryRows, progress.failed))
        val retry = List(count) {
            val revision = input.readUTF()
            require(revision.length == 64)
            val volume = input.readUTF()
            val path = selectionFolderPath(input.readUTF()) ?: error("Invalid destination")
            val version = input.readUTF()
            require(volume.isNotBlank() && version.isNotBlank())
            FolderRetryRow(revision, SelectionFolder(volume, path, path.trimEnd('/').substringAfterLast('/')), version)
        }
        return FolderTransferReceipt(mode, progress, active, stopped, if (active) emptyList() else retry)
    }

    internal fun write(output: DataOutputStream, receipt: FolderTransferReceipt) {
        output.writeInt(schema)
        output.writeInt(receipt.mode.ordinal)
        with(receipt.progress) {
            output.writeInt(total)
            output.writeInt(processed)
            output.writeInt(succeeded)
            output.writeInt(failed)
            output.writeInt(skipped)
        }
        output.writeBoolean(receipt.inProgress)
        output.writeBoolean(receipt.stopped)
        val rows = if (receipt.inProgress) emptyList() else receipt.retry.take(maxRetryRows)
        output.writeInt(rows.size)
        rows.forEach { row ->
            output.writeUTF(row.sourceRevision)
            output.writeUTF(row.destination.volume)
            output.writeUTF(row.destination.path)
            output.writeUTF(row.destinationVersion)
        }
    }

    suspend fun load(context: Context): FolderTransferReceipt? = withContext(Dispatchers.IO) {
        lock.withLock {
            context.galleryToolFile("folder-transfer-receipt.bin").readToolState(::read)
        }
    }

    suspend fun save(context: Context, receipt: FolderTransferReceipt) = withContext(Dispatchers.IO) {
        lock.withLock {
            context.galleryToolFile("folder-transfer-receipt.bin").writeToolState { write(it, receipt) }
        }
    }

    suspend fun retryRoutes(
        context: Context, rows: List<FolderRetryRow>, library: List<MediaItem>,
    ): Pair<List<SelectionFolderRoute>, Map<String, String>> = withContext(Dispatchers.IO) {
        val eligible = library.filter { !it.trashed && it.volumeName.isNotBlank() && it.generationModified > 0L }
        val versions = mediaVolumeVersions(context, eligible.map(MediaItem::volumeName) + rows.map { it.destination.volume })
        val current = eligible.mapNotNull { item ->
            versions[item.volumeName]?.let { item.galleryToolRevision(it) to item }
        }.toMap()
        val routes = rows.mapNotNull { row ->
            if (versions[row.destination.volume] != row.destinationVersion) return@mapNotNull null
            current[row.sourceRevision]?.let { SelectionFolderRoute(it, row.destination) }
        }
        routes to versions
    }
}
