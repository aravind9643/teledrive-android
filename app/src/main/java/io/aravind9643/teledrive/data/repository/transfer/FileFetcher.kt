package io.aravind9643.teledrive.data.repository.transfer

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.remote.telegram.MediaContent
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.RemoteReader
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import io.aravind9643.teledrive.util.Formatters
import io.aravind9643.core.format.formatFileSize
import android.os.ParcelFileDescriptor
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File
import java.io.FileOutputStream

class TransferException(message: String) : Exception(message)

/** Gets files out of Telegram, putting split ones back together. */
class FileFetcher(
    private val context: Context,
    private val gateway: TelegramGateway,
    private val dao: DriveDao,
    private val chatId: suspend () -> Long,
) {
    private val thumbnailSlots = Semaphore(6)
    private val offlineDir get() = File(context.filesDir, "offline").apply { mkdirs() }
    private val assembledDir get() = File(context.cacheDir, "assembled").apply { mkdirs() }

    /** One Telegram message's share of a file. */
    data class Segment(val messageId: Long, val start: Long, val size: Long)

    suspend fun segments(file: DriveFile): List<Segment> {
        if (file.partCount <= 1) return listOf(Segment(file.messageId, 0, file.sizeBytes))
        val parts = dao.parts(file.id)
        if (parts.map { it.partIndex } != (0 until file.partCount).toList()) {
            val found = parts.size.coerceAtMost(file.partCount)
            throw TransferException("Only $found of ${file.partCount} parts are in the channel, so this file can't be put together.")
        }
        var start = 0L
        return parts.map { part -> Segment(part.messageId, start, part.sizeBytes).also { start += part.sizeBytes } }
    }

    /** TDLib's file ids don't outlive the process, so they are looked up from the message each time. */
    suspend fun media(messageId: Long): MediaContent =
        gateway.callOrNull(TdApi.GetMessage(chatId(), messageId))?.let(MessageCodec::media)
            ?: throw TransferException("This file is no longer in your Telegram channel.")

    /** A copy to open or share. It lives in the cache unless the file is kept offline. */
    suspend fun fetch(file: DriveFile, onProgress: (Long) -> Unit = {}): File = withContext(Dispatchers.IO) {
        existingCopy(file)?.let { return@withContext it }
        val segments = segments(file)
        if (segments.size == 1) {
            return@withContext download(media(segments.first().messageId).file, onProgress)
        }
        val target = File(assembledDir, "${file.id}_${file.safeName}")
        if (target.length() == file.sizeBytes) return@withContext target
        if (!assembledDir.hasRoomFor(file.sizeBytes)) throw TransferException("This needs ${formatFileSize(file.sizeBytes)} of free space on the phone.")
        val partial = File(target.path + ".partial")
        try {
            FileOutputStream(partial).use { out ->
                for (segment in segments) {
                    val remote = media(segment.messageId).file
                    download(remote) { onProgress(segment.start + it) }.inputStream().use { it.copyTo(out, BUFFER) }
                    gateway.callOrNull(TdApi.DeleteFile(remote.id))
                }
            }
            if (!partial.renameTo(target)) throw TransferException("The phone couldn't save this file.")
        } finally {
            partial.delete()
        }
        target
    }

    /** Opens a file for reading anywhere in it. What isn't on the phone comes from Telegram as it is read. */
    suspend fun descriptor(file: DriveFile): ParcelFileDescriptor {
        existingCopy(file)?.let { return ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
        segments(file) // Says now if a part is missing, rather than halfway through.
        return RemoteReader(file, this, gateway).descriptor(context)
    }

    /** Lets go of the copy Telegram keeps after a file was fetched only to be looked at once. */
    suspend fun forget(file: DriveFile) {
        if (file.isOffline || file.partCount > 1) return
        gateway.callOrNull(TdApi.GetMessage(chatId(), file.messageId))?.let(MessageCodec::media)?.let { gateway.callOrNull(TdApi.DeleteFile(it.file.id)) }
    }

    /** Lets go of everything fetched for a file that has been saved somewhere else. */
    suspend fun release(file: DriveFile) {
        if (file.isOffline) return
        forget(file)
        File(assembledDir, "${file.id}_${file.safeName}").delete()
    }

    suspend fun keepOffline(file: DriveFile, onProgress: (Long) -> Unit = {}) = withContext(Dispatchers.IO) {
        val target = File(offlineDir, "${file.id}_${file.safeName}")
        val source = fetch(file, onProgress)
        if (source != target) {
            val partial = File(target.path + ".partial")
            try {
                source.inputStream().use { input -> FileOutputStream(partial).use { input.copyTo(it, BUFFER) } }
                if (!partial.renameTo(target)) throw TransferException("The phone couldn't save this file.")
            } finally {
                partial.delete()
            }
        }
        dao.setOffline(file.id, target.path, true)
    }

    suspend fun removeOffline(file: DriveFile) = withContext(Dispatchers.IO) {
        file.localPath?.let { File(it).delete() }
        dao.setOffline(file.id, null, false)
    }

    /** Path of the preview picture, or null when Telegram has none. */
    suspend fun thumbnail(file: DriveFile): String? {
        file.thumbnailPath?.takeIf { File(it).exists() }?.let { return it }
        if (file.messageId == 0L) return null
        return thumbnailSlots.withPermit {
            val picture = gateway.callOrNull(TdApi.GetMessage(chatId(), file.messageId))?.let(MessageCodec::media)?.thumbnail
                ?: return@withPermit null
            val path = gateway.callOrNull(TdApi.DownloadFile(picture.id, 8, 0L, 0L, true))?.local?.path?.takeIf { it.isNotBlank() }
            path?.also { dao.setThumbnail(file.id, it) }
        }
    }

    private fun existingCopy(file: DriveFile): File? = file.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0 }

    private suspend fun download(remote: TdApi.File, onProgress: (Long) -> Unit): File = coroutineScope {
        val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
            gateway.updates.collect { if (it is TdApi.UpdateFile && it.file.id == remote.id) onProgress(it.file.local.downloadedSize) }
        }
        try {
            val done = gateway.call(TdApi.DownloadFile(remote.id, 24, 0L, 0L, true))
            if (!done.local.isDownloadingCompleted) throw TransferException("The download stopped before it was done.")
            File(done.local.path)
        } catch (e: CancellationException) {
            withContext(NonCancellable) { runCatching { gateway.call(TdApi.CancelDownloadFile(remote.id, false)) } }
            throw e
        } finally {
            watcher.cancel()
        }
    }

    companion object {
        const val BUFFER = 256 * 1024
        private val UNSAFE = Regex("[^\\p{L}\\p{N}._ -]")
        val DriveFile.safeName: String get() = name.replace(UNSAFE, "_").takeLast(120)
    }
}
