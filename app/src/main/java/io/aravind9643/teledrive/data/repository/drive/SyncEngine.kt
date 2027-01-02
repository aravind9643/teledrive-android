package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.local.DriveAlbumEntity
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.DriveFileEntity
import io.aravind9643.teledrive.data.local.DriveFilePartEntity
import io.aravind9643.teledrive.data.local.DriveFolderEntity
import io.aravind9643.teledrive.data.local.inChunks
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFilePart
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.protocol.IndexSnapshot
import io.aravind9643.teledrive.data.remote.telegram.DriveRecord
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi
import java.io.File

/** Keeps the index on the phone in step with the channel. The channel is always the truth. */
class SyncEngine(
    private val context: Context,
    private val gateway: TelegramGateway,
    private val sender: MessageSender,
    private val db: DriveDatabase,
    private val checkpoints: CheckpointStore,
) {
    private val dao = db.driveDao()
    private val reading = Mutex()

    /** Reads what is new, or the whole channel when that is due. [onProgress] counts messages. */
    suspend fun sync(anchor: DriveAnchor, full: Boolean = false, onProgress: (Int) -> Unit = {}) = reading.withLock {
        val checkpoint = checkpoints.read()
        val now = System.currentTimeMillis()
        val readAll = full ||
            checkpoint.indexerVersion != INDEXER_VERSION ||
            checkpoint.newestMessageId == 0L ||
            now - checkpoint.lastFullSyncAt > DAY_MS

        if (readAll && anchor.indexMessageId != 0L && dao.files().isEmpty()) restoreSnapshot(anchor)

        val newest = if (readAll) readEverything(anchor.chatId, onProgress)
        else readSince(anchor.chatId, checkpoint.newestMessageId, onProgress)

        checkpoints.update {
            it.copy(
                newestMessageId = maxOf(it.newestMessageId, newest),
                lastFullSyncAt = if (readAll) now else it.lastFullSyncAt,
                indexerVersion = INDEXER_VERSION,
            )
        }
    }

    private suspend fun readSince(chatId: Long, since: Long, onProgress: (Int) -> Unit): Long {
        var newest = since
        var count = 0
        pages(chatId) { page ->
            val fresh = page.filter { it.id > since }
            index(fresh)
            newest = maxOf(newest, fresh.maxOfOrNull { it.id } ?: 0L)
            count += fresh.size
            onProgress(count)
            fresh.size == page.size
        }
        return newest
    }

    private suspend fun readEverything(chatId: Long, onProgress: (Int) -> Unit): Long {
        val seenMessages = HashSet<Long>()
        val seenRecords = HashSet<String>()
        var newest = 0L
        pages(chatId) { page ->
            // Newest first, so if a record was ever posted twice the later message wins.
            index(page, seenRecords)
            page.mapTo(seenMessages) { it.id }
            newest = maxOf(newest, page.maxOf { it.id })
            onProgress(seenMessages.size)
            true
        }
        readGaps(chatId, seenMessages, newest)
        settleMissing(chatId, seenMessages)
        return newest
    }

    /**
     * When Telegram counts more files than were read, TDLib paged over a hole. Message numbers run
     * without gaps, so every one that was passed over is asked for directly.
     */
    private suspend fun readGaps(chatId: Long, seen: MutableSet<Long>, newest: Long) {
        val counted = gateway.callOrNull(TdApi.GetChatMessageCount(chatId, null, TdApi.SearchMessagesFilterDocument(), false))?.count ?: return
        if (counted <= dao.countMessagesOfFiles()) return
        val passed = (1..(newest shr NUMBER_BITS)).map { it shl NUMBER_BITS }.filter { it !in seen }
        for (ids in passed.chunked(100)) {
            val found = gateway.call(TdApi.GetMessages(chatId, ids.toLongArray())).messages.filterNotNull()
            index(found)
            found.mapTo(seen) { it.id }
        }
    }

    /** Calls [block] with each page, newest first, until the channel ends or it returns false. */
    private suspend fun pages(chatId: Long, block: suspend (List<TdApi.Message>) -> Boolean) {
        var from = 0L
        while (true) {
            // A short page isn't the last one: TDLib answers with whatever it has at hand.
            val page = gateway.call(TdApi.GetChatHistory(chatId, from, 0, 100, false)).messages.filterNotNull().filter { it.id != from }
            if (page.isEmpty() || !block(page)) return
            from = page.minOf { it.id }
        }
    }

    /**
     * TDLib can page straight over a gap in its cached history, so not having seen a message is
     * no proof that it's gone. Each one is asked for by id, and only a clear "no" removes it.
     */
    private suspend fun settleMissing(chatId: Long, seen: Set<Long>) {
        val known = dao.files().map { it.messageId } + dao.folders().map { it.messageId } +
            dao.albums().map { it.messageId } + dao.parts().map { it.messageId }
        val unseen = known.filter { it != 0L && it !in seen }.distinct()
        for (ids in unseen.chunked(100)) {
            val answers = gateway.call(TdApi.GetMessages(chatId, ids.toLongArray())).messages
            index(answers.filterNotNull())
            forget(ids - answers.filterNotNull().map { it.id }.toSet())
        }
    }

    suspend fun onUpdate(chatId: Long, update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateNewMessage -> if (update.message.chatId == chatId) index(listOf(update.message))
            is TdApi.UpdateMessageSendSucceeded -> if (update.message.chatId == chatId) index(listOf(update.message))
            is TdApi.UpdateMessageContent -> if (update.chatId == chatId) {
                gateway.callOrNull(TdApi.GetMessage(chatId, update.messageId))?.let { index(listOf(it)) }
            }
            is TdApi.UpdateDeleteMessages -> if (update.chatId == chatId && update.isPermanent && !update.fromCache) {
                forget(update.messageIds.toList())
            }
        }
    }

    private suspend fun index(messages: List<TdApi.Message>, seen: MutableSet<String> = HashSet()) {
        val records = messages.sortedByDescending { it.id }.mapNotNull(MessageCodec::decode)
        if (records.isEmpty()) return
        db.withTransaction {
            val folders = ArrayList<DriveFolderEntity>()
            val albums = ArrayList<DriveAlbumEntity>()
            val files = ArrayList<DriveFileEntity>()
            val parts = ArrayList<DriveFilePartEntity>()
            for (record in records) when (record) {
                is DriveRecord.Marker -> Unit
                is DriveRecord.Folder -> if (seen.add("d:${record.folder.id}")) {
                    val local = dao.folder(record.folder.id)
                    folders += if (local?.pendingEdit == true) local.copy(messageId = record.folder.messageId) else DriveFolderEntity.fromModel(record.folder)
                }
                is DriveRecord.Album -> if (seen.add("a:${record.album.id}")) albums += DriveAlbumEntity.fromModel(record.album)
                is DriveRecord.File -> if (seen.add("f:${record.file.id}")) {
                    val local = dao.file(record.file.id)
                    // A change waiting to go out is newer than what the channel still says.
                    files += if (local?.pendingEdit == true) local.copy(messageId = record.file.messageId)
                    else DriveFileEntity.fromModel(record.file.withLocalState(local?.toModel()))
                    parts += DriveFilePartEntity.fromModel(record.firstPart)
                }
                is DriveRecord.Part -> if (seen.add("p:${record.part.fileId}/${record.part.partIndex}")) {
                    parts += DriveFilePartEntity.fromModel(record.part)
                }
            }
            dao.saveFolders(folders)
            dao.saveAlbums(albums)
            dao.saveFiles(files)
            dao.saveParts(parts)
        }
    }

    private suspend fun forget(messageIds: List<Long>) = messageIds.inChunks { ids ->
        db.withTransaction {
            val files = dao.fileIdsByMessage(ids)
            val folders = dao.folderIdsByMessage(ids)
            dao.deletePartsByMessage(ids)
            dao.deleteFiles(files)
            dao.deleteFolders(folders)
            dao.deleteAlbums(dao.albumIdsByMessage(ids))
            dao.deletePendingEditsFor(files + folders)
        }
    }

    // A copy of the index in the channel, so a new phone can show the drive before reading it all.

    private suspend fun restoreSnapshot(anchor: DriveAnchor) {
        val message = gateway.callOrNull(TdApi.GetMessage(anchor.chatId, anchor.indexMessageId)) ?: return
        val document = MessageCodec.media(message)?.file ?: return
        val path = gateway.callOrNull(TdApi.DownloadFile(document.id, 32, 0L, 0L, true))?.local?.path ?: return
        val payload = runCatching { IndexSnapshot.decodeGzip(File(path).readBytes()) }.getOrNull() ?: return
        db.withTransaction {
            dao.saveFolders(payload.folders.map { DriveFolderEntity.fromModel(it.toModel()) })
            dao.saveAlbums(payload.albums.map { DriveAlbumEntity.fromModel(DriveAlbum(it.id, it.n, it.msg, it.ct, it.mt)) })
            dao.saveFiles(payload.files.map { DriveFileEntity.fromModel(it.toModel()) })
            dao.saveParts(payload.files.flatMap { f -> f.parts.map { DriveFilePartEntity(f.id, it.i, it.msg, it.s) } })
        }
    }

    /** Writes the copy when the index changed since the last one. Returns whether it is up to date. */
    suspend fun saveSnapshot(anchor: DriveAnchor, minAgeMs: Long = 0L): Boolean {
        val checkpoint = checkpoints.read()
        val now = System.currentTimeMillis()
        if (now - checkpoint.indexUpdatedAt < minAgeMs) return true
        val bytes = IndexSnapshot.encodeGzip(
            dao.folders().filter { it.messageId != 0L }.sortedBy { it.id }.map { it.toModel() },
            dao.albums().filter { it.messageId != 0L }.sortedBy { it.id }.map { it.toModel() },
            dao.files().sortedBy { it.id }.map { it.toModel() },
            dao.parts().map { it.toModel() }.groupBy(DriveFilePart::fileId),
        )
        val fingerprint = IndexSnapshot.fingerprint(bytes)
        if (fingerprint == checkpoint.indexFingerprint && checkpoint.indexMessageId != 0L) return true

        val file = File(context.cacheDir, IndexSnapshot.FILE_NAME).apply { writeBytes(bytes) }
        try {
            val content = TdApi.InputMessageDocument(
                TdApi.InputDocument(TdApi.InputFileLocal(file.path), null, true),
                MessageCodec.format(CaptionProtocol.encodeIndex(anchor.driveId, now, fingerprint)),
            )
            val sent = sender.send(anchor.chatId, content)
            gateway.call(
                TdApi.EditMessageText(anchor.chatId, anchor.markerMessageId, null, MessageCodec.text(CaptionProtocol.encodeDrive(anchor.driveId, sent.id))),
            )
            checkpoints.update { it.copy(indexMessageId = sent.id, indexUpdatedAt = now, indexFingerprint = fingerprint) }
            // The marker points at the new copy now, so the one before it is only clutter.
            if (checkpoint.indexMessageId != 0L) {
                gateway.callOrNull(TdApi.DeleteMessages(anchor.chatId, longArrayOf(checkpoint.indexMessageId), true))
            }
        } finally {
            file.delete()
        }
        return true
    }

    private fun IndexSnapshot.FolderEntry.toModel() = DriveFolder(
        id = id, name = n, parentId = p, messageId = msg, starred = st, noPhotos = np, isPrivate = pr,
        trashedAt = tr, addedAt = ct, changedAt = mt, extra = x.orEmpty(),
    )

    private fun IndexSnapshot.FileEntry.toModel() = DriveFile(
        id = id, name = n, folderId = f, mimeType = m, sizeBytes = s, partCount = pc, messageId = messageId,
        starred = st, noPhotos = np, isPrivate = pr, takenAt = tk, trashedAt = tr, albumIds = al, durationSec = du,
        replacedBy = rb, originalSizeBytes = lt, adopted = ad, addedAt = ct, changedAt = mt, extra = x.orEmpty(),
    )

    companion object {
        /** Raise when messages are read differently, so every phone reads its channel once more. */
        const val INDEXER_VERSION = 3
        /** TDLib numbers message n as n × 2^20. */
        private const val NUMBER_BITS = 20
        const val DAY_MS = 86_400_000L
    }
}
