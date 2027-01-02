package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadSource
import android.content.Context
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/**
 * Gives photos and videos the preview they're missing. Telegram takes a preview only together with
 * its file, so each one comes down and goes back into the same message.
 */
class PreviewMaker(private val context: Context, private val fetcher: FileFetcher, private val source: UploadSource, private val transfers: TransferQueue) {
    data class Progress(val done: Int, val total: Int, val failed: Int = 0)

    private val _progress = MutableStateFlow<Progress?>(null)
    val progress: StateFlow<Progress?> = _progress

    /** Returns how many couldn't be given one. */
    suspend fun make(files: List<DriveFile>): Int = withContext(Dispatchers.IO) {
        var failed = 0
        // Joining a split file only to look at it costs more than a picture is worth.
        val worth = files.filter { it.partCount == 1 }.sortedBy { it.sizeBytes }
        try {
            worth.forEachIndexed { index, file ->
                _progress.value = Progress(index, worth.size, failed)
                val picture = File(context.cacheDir, "preview-${file.id}.jpg")
                try {
                    // A file Telegram doesn't hand over shouldn't hold up the rest.
                    val body = withTimeoutOrNull(60_000 + file.sizeBytes / 50) { fetcher.fetch(file) }
                    val preview = body?.let { source.preview(it.toUri(), file.kind, picture) }
                    if (preview == null) failed++ else transfers.replaceContents(file, body, preview)
                    fetcher.forget(file)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed++
                } finally {
                    picture.delete()
                }
            }
        } finally {
            _progress.value = null
        }
        failed + files.size - worth.size
    }
}
