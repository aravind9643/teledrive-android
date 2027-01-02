package io.aravind9643.teledrive.data.repository.transfer

import io.aravind9643.teledrive.data.local.BackupRecordEntity
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.DriveFileEntity
import io.aravind9643.teledrive.data.local.DriveFilePartEntity
import io.aravind9643.teledrive.data.local.ImportItemEntity
import io.aravind9643.teledrive.data.local.TransferEntity
import io.aravind9643.teledrive.data.local.WatchedFileEntity
import io.aravind9643.teledrive.data.local.phone.PhoneShelf
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.local.phone.Shelf
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.ConnectionStatus
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.repository.network.DataRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.combine
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap

data class LiveProgress(val bytes: Long, val bytesPerSecond: Long)

data class UploadRequest(
    val uri: Uri,
    val folderId: String? = null,
    val name: String? = null,
    val takenAt: Long? = null,
    val isPrivate: Boolean = false,
    val ownsSource: Boolean = false,
    val isBackup: Boolean = false,
    val bucketId: String = "",
    /** The right to read [uri] ends with the screen that received it, so take a copy first. */
    val copyFirst: Boolean = false,
    val options: TransferOptions = TransferOptions(),
    /** Set when this finishes a file that is already in the drive. */
    val fileId: String? = null,
    /** Known already when a whole folder was listed at once. */
    val info: SourceInfo? = null,
) {
    val finalName: String get() = name ?: info?.name.orEmpty()
}

/**
 * Uploads and downloads that outlive the app. The database holds what is to be done, and a job
 * exists only for what is being done right now, so a restart carries on from the same place.
 */
class TransferQueue(
    private val context: Context,
    private val gateway: TelegramGateway,
    private val sender: MessageSender,
    private val db: DriveDatabase,
    private val fetcher: FileFetcher,
    private val source: UploadSource,
    private val chatId: suspend () -> Long,
    private val scope: CoroutineScope,
    private val partSize: Long = CaptionProtocol.SPLIT_PART_SIZE_BYTES,
    /** Called when there is work, to keep the app alive while it runs. */
    private val onWork: () -> Unit = {},
    private val metered: StateFlow<Boolean> = MutableStateFlow(false),
    private val rules: Flow<DataRules> = flowOf(DataRules()),
    /** Called with each finished upload before it counts as done, so it runs again after a crash. */
    private val onUploaded: suspend (TransferItem, Long) -> Unit = { _, _ -> },
    private val shelf: Shelf = Shelf { _, _, _ -> throw TransferException(PhoneShelf.TOO_OLD) },
    /** How many may run at once each way. */
    private val slots: () -> Int = { 2 },
) {
    private val dao = db.driveDao()
    private val jobs: MutableMap<String, Job> = ConcurrentHashMap()
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private val started = MutableStateFlow(false)
    private val backupAllowed = MutableStateFlow(false)

    private val _progress = MutableStateFlow<Map<String, LiveProgress>>(emptyMap())
    /** Bytes and speed of what is running. Kept out of the database, which it would flood. */
    val progress: StateFlow<Map<String, LiveProgress>> = _progress.asStateFlow()

    val transfers: Flow<List<TransferItem>> = dao.observeTransfers().map { rows -> rows.map { it.toModel() } }

    init {
        scope.launch {
            started.first { it }
            for (signal in wake) schedule()
        }
        scope.launch { combine(metered, rules) { _, _ -> }.collect { holdBack() } }
    }

    /** Whether the network and backup's own rules let this one go now. */
    private suspend fun mayRun(item: TransferItem) =
        (!item.isBackup || backupAllowed.value) && rules.first().allows(item, metered.value)

    /** Puts back in the queue what may not go on over the network the phone has moved to. */
    private suspend fun holdBack() {
        dao.transfers(listOf(TransferStatus.RUNNING.name)).filter { it.id in jobs && !mayRun(it.toModel()) }.forEach {
            dao.setTransferStatus(it.id, TransferStatus.QUEUED.name, null)
            jobs[it.id]?.cancelAndJoin()
        }
        wake.trySend(Unit)
    }

    /** Something is left that only Wi-Fi will move. */
    suspend fun waitsForWifi(): Boolean {
        val now = rules.first()
        return dao.transfers(listOf(TransferStatus.QUEUED.name)).map { it.toModel() }
            .any { !it.isBackup && !now.allows(it, metered = true) }
    }

    /** Call once the drive is open and up to date. What the last run left behind starts again. */
    suspend fun start() {
        if (started.value) return
        val interrupted = dao.transfers(listOf(TransferStatus.RUNNING.name)).map { it.copy(status = TransferStatus.QUEUED.name) }
        dao.saveTransfers(interrupted)
        withContext(Dispatchers.IO) { spoolRoot.deleteRecursively() }
        started.value = true
        poke()
    }

    suspend fun upload(requests: List<UploadRequest>) {
        val rows = withContext(Dispatchers.IO) {
            requests.map { asked ->
                val info = asked.info ?: source.info(asked.uri)
                val request = if (asked.copyFirst) copied(asked, info) else asked
                TransferItem(
                    id = DriveIds.newId(),
                    type = TransferType.UPLOAD,
                    fileName = request.name ?: info.name,
                    fileId = request.fileId ?: DriveIds.newId(),
                    folderId = request.folderId,
                    sourceUri = request.uri.toString(),
                    mimeType = info.mimeType,
                    totalBytes = info.sizeBytes.coerceAtLeast(0L),
                    takenAt = request.takenAt,
                    isPrivate = request.isPrivate,
                    ownsSource = request.ownsSource,
                    isBackup = request.isBackup,
                    bucketId = request.bucketId,
                    options = request.options,
                )
            }
        }
        dao.saveTransfers(rows.map(TransferEntity::fromModel))
        poke()
    }

    private fun copied(request: UploadRequest, info: SourceInfo): UploadRequest {
        val holding = File(context.filesDir, "import").apply { mkdirs() }
        if (!holding.hasRoomFor(info.sizeBytes + 200L * 1024 * 1024)) throw TransferException("The phone is too full to take in ${info.name}.")
        val copy = File(holding, "${DriveIds.newId()}.${info.name.substringAfterLast('.', "bin")}")
        try {
            source.open(request.uri).use { input -> copy.outputStream().use { input.copyTo(it, FileFetcher.BUFFER) } }
        } catch (e: Exception) {
            copy.delete()
            throw e
        }
        return request.copy(uri = copy.toUri(), name = request.name ?: info.name, ownsSource = true)
    }

    suspend fun keepOffline(files: Collection<DriveFile>, options: TransferOptions = TransferOptions()) {
        val busy = dao.transfers(UNFINISHED).map { it.toModel() }.filter { it.type == TransferType.DOWNLOAD && it.options.saveTo == null }.map { it.fileId }.toSet()
        val rows = files.filter { it.id !in busy && !it.isOffline }.map {
            TransferItem(
                id = DriveIds.newId(), type = TransferType.DOWNLOAD, fileName = it.name, fileId = it.id,
                mimeType = it.mimeType, totalBytes = it.sizeBytes, totalParts = it.partCount, options = options,
            )
        }
        dao.saveTransfers(rows.map(TransferEntity::fromModel))
        poke()
    }

    /** Saves files where other apps find them, each in the folders it is paired with. */
    suspend fun saveToPhone(files: List<Pair<DriveFile, String>>, options: TransferOptions = TransferOptions()) {
        dao.saveTransfers(
            files.map { (file, path) ->
                TransferEntity.fromModel(
                    TransferItem(
                        id = DriveIds.newId(), type = TransferType.DOWNLOAD, fileName = file.name, fileId = file.id,
                        mimeType = file.mimeType, totalBytes = file.sizeBytes, totalParts = file.partCount, options = options.copy(saveTo = path),
                    ),
                )
            },
        )
        poke()
    }

    /** Finished parts stay in Telegram, so carrying on later doesn't send them again. */
    suspend fun pause(id: String) {
        dao.setTransferStatus(id, TransferStatus.PAUSED.name, null)
        jobs[id]?.cancelAndJoin()
    }

    suspend fun resume(id: String) {
        dao.setTransferStatus(id, TransferStatus.QUEUED.name, null)
        poke()
    }

    suspend fun pauseAll() = dao.transfers(listOf(TransferStatus.QUEUED.name, TransferStatus.RUNNING.name)).forEach { pause(it.id) }

    suspend fun resumeAll() {
        dao.saveTransfers(dao.transfers(listOf(TransferStatus.PAUSED.name)).map { it.copy(status = TransferStatus.QUEUED.name) })
        poke()
    }

    /** Sends one over whatever network there is, ahead of the rest of its kind. */
    suspend fun sendNow(id: String) {
        val item = dao.transfer(id)?.toModel() ?: return
        dao.saveTransfers(listOf(TransferEntity.fromModel(item.copy(status = TransferStatus.QUEUED, isBackup = false, errorMessage = null, createdAt = 0L, options = item.options.copy(anyNetwork = true, wifiOnly = false)))))
        poke()
    }

    /** Adds an album to backups of these photos that haven't left yet. Returns the ones it covered. */
    suspend fun joinAlbum(uris: Set<String>, albumId: String): Set<String> {
        val rows = dao.transfers(listOf(TransferStatus.QUEUED.name)).filter { it.isBackup && it.sourceUri in uris }.map { it.toModel() }
        dao.saveTransfers(rows.map { TransferEntity.fromModel(it.copy(options = it.options.copy(albumIds = (it.options.albumIds + albumId).distinct()))) })
        return rows.map { it.sourceUri }.toSet()
    }

    /** Gives backups that failed another go, until they have had three. */
    suspend fun retryBackup() {
        dao.saveTransfers(
            dao.transfers(listOf(TransferStatus.FAILED.name)).map { it.toModel() }.filter { it.isBackup && it.options.attempts < 3 }
                .map { TransferEntity.fromModel(it.copy(status = TransferStatus.QUEUED, errorMessage = null)) },
        )
        poke()
    }

    suspend fun retryWatched() {
        dao.saveTransfers(
            dao.transfers(listOf(TransferStatus.FAILED.name)).map { it.toModel() }.filter { it.options.watched != null }
                .map { TransferEntity.fromModel(it.copy(status = TransferStatus.QUEUED, errorMessage = null)) },
        )
        poke()
    }

    suspend fun retryFailed() {
        dao.saveTransfers(
            dao.transfers(listOf(TransferStatus.FAILED.name)).map { it.copy(status = TransferStatus.QUEUED.name, errorMessage = null) },
        )
        poke()
    }

    suspend fun cancel(id: String) {
        dao.setTransferStatus(id, TransferStatus.CANCELLED.name, null)
        jobs[id]?.cancelAndJoin()
        val item = dao.transfer(id)?.toModel() ?: return
        if (item.type == TransferType.UPLOAD) {
            // Parts already sent are no use without the rest.
            val sent = if (item.options.original) emptyList() else dao.parts(item.fileId).map { it.messageId }
            if (sent.isNotEmpty()) runCatching { gateway.call(TdApi.DeleteMessages(chatId(), sent.toLongArray(), true)) }
            if (!item.options.original) {
                dao.deleteParts(listOf(item.fileId))
                dao.deleteFiles(listOf(item.fileId))
            }
            dropOwnedSource(item)
        }
    }

    suspend fun cancelAll() = dao.transfers(UNFINISHED).forEach { row ->
        dao.setTransferStatus(row.id, TransferStatus.CANCELLED.name, null)
        jobs[row.id]?.cancelAndJoin()
    }

    suspend fun clearFinished() = dao.clearFinishedTransfers()

    /** Photo backup runs only while its Wi-Fi and charging rules hold. */
    suspend fun setBackupAllowed(allowed: Boolean) {
        backupAllowed.value = allowed
        if (!allowed) {
            dao.transfers(listOf(TransferStatus.RUNNING.name)).filter { it.isBackup }.forEach {
                dao.setTransferStatus(it.id, TransferStatus.QUEUED.name, null)
                jobs[it.id]?.cancelAndJoin()
            }
        }
        poke()
    }

    /** Suspends until nothing that may run is left. */
    suspend fun awaitIdle() {
        combine(dao.observeTransfers(), metered, rules, backupAllowed) { rows, _, _, _ ->
            rows.map { it.toModel() }.none { it.isActive && mayRun(it) }
        }.first { it }
    }

    suspend fun awaitRoomForImport(limit: Int) {
        dao.observeTransfers().first { rows -> rows.count { it.ownsSource && it.toModel().isActive } < limit }
    }

    private fun poke() {
        wake.trySend(Unit)
        onWork()
    }

    private suspend fun schedule() {
        val queued = dao.transfers(listOf(TransferStatus.QUEUED.name)).map { it.toModel() }
            .filter { it.id !in jobs && mayRun(it) }
            .sortedBy { it.isBackup } // What the person asked for goes before backup.
        for (type in TransferType.entries) {
            val running = dao.transfers(listOf(TransferStatus.RUNNING.name)).count { it.type == type.name && it.id in jobs }
            queued.filter { it.type == type }.take((slots() - running).coerceAtLeast(0)).forEach { launchTransfer(it) }
        }
    }

    private suspend fun launchTransfer(item: TransferItem) {
        if (dao.claimTransfer(item.id) == 0) return
        val job = scope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
            try {
                if (item.type == TransferType.UPLOAD) runUpload(item) else runDownload(item)
            } catch (e: CancellationException) {
                throw e // Whoever cancelled has already written why.
            } catch (e: Exception) {
                val lost = gateway.connection.value != ConnectionStatus.READY || e is TelegramException && "timeout" in e.message.lowercase()
                val tries = item.options.attempts + 1
                dao.saveTransfers(
                    listOf(
                        TransferEntity.fromModel(
                            item.copy(
                                status = if (lost && tries < 4) TransferStatus.QUEUED else TransferStatus.FAILED,
                                errorMessage = if (lost && tries < 4) null else e.message ?: "That didn't work.",
                                options = item.options.copy(attempts = tries),
                            ),
                        ),
                    ),
                )
                if (lost && tries < 4) {
                    // The connection went, not the file. Carry on once it's back.
                    gateway.connection.first { it == ConnectionStatus.READY }
                    delay(2_000)
                }
            }
        }
        jobs[item.id] = job
        job.invokeOnCompletion {
            jobs.remove(item.id, job)
            _progress.update { it - item.id }
            wake.trySend(Unit)
        }
        job.start()
    }

    private suspend fun runDownload(item: TransferItem) {
        val file = dao.file(item.fileId)?.toModel() ?: throw TransferException("This file was removed from your drive.")
        val meter = Meter(item.id)
        val path = item.options.saveTo
        if (path == null) fetcher.keepOffline(file, meter::report) else {
            shelf.save(file, fetcher.fetch(file, meter::report), path)
            fetcher.release(file)
        }
        finish(item, file.sizeBytes, file.partCount)
    }

    private suspend fun runUpload(item: TransferItem) {
        if (item.options.original) return runOriginal(item)
        val picked = item.sourceUri.toUri()
        val dir = File(spoolRoot, item.id).apply { mkdirs() }
        val small = if (item.options.smallCopyOf != null) source.smallCopy(picked, File(dir, "small.jpg")) else null
        if (item.options.smallCopyOf != null && small == null) throw TransferException("A small copy of this photo couldn't be made.")
        val uri = small?.toUri() ?: picked
        val total = source.measure(uri)
        if (total == 0L) throw TransferException("This file is empty, and Telegram doesn't take empty files.")
        val partCount = ((total + partSize - 1) / partSize).toInt()
        dao.setTransferSize(item.id, total, partCount)

        val chat = chatId()
        val kind = FileKind.from(item.fileName, item.mimeType)
        val now = System.currentTimeMillis()
        val file = DriveFile(
            id = item.fileId, name = item.fileName, folderId = item.folderId, mimeType = if (small != null) "image/jpeg" else item.mimeType,
            sizeBytes = total, partCount = partCount, isPrivate = item.isPrivate, takenAt = item.takenAt ?: source.takenAt(picked, kind),
            durationSec = if (kind == FileKind.VIDEO || kind == FileKind.AUDIO) source.durationSeconds(uri) else null,
            starred = item.options.starred, noPhotos = item.options.noPhotos, albumIds = item.options.albumIds,
            originalSizeBytes = item.options.smallCopyOf,
            addedAt = now, changedAt = now,
        )
        val sent = dao.parts(item.fileId).map { it.partIndex }.toSet()
        val meter = Meter(item.id)
        try {
            source.open(uri).use { input ->
                for (index in 0 until partCount) {
                    val start = index * partSize
                    val length = minOf(partSize, total - start)
                    if (index in sent) {
                        source.skip(input, length)
                        meter.report(start + length)
                        continue
                    }
                    val name = if (partCount > 1) CaptionProtocol.partFileName(item.fileName, index + 1) else item.fileName
                    val part = File(dir, name.replace('/', '_').takeLast(200))
                    if (source.spool(input, part, length) != length) {
                        throw TransferException("This file changed on the phone while it was uploading.")
                    }
                    val caption = if (index == 0) CaptionProtocol.encodeFile(file, item.folderId?.let { dao.folder(it)?.name })
                    else CaptionProtocol.encodePart(file.id, file.name, index + 1, partCount, total)
                    val preview = if (index == 0) source.preview(uri, kind, File(dir, "preview.jpg")) else null
                    val content = TdApi.InputMessageDocument(
                        TdApi.InputDocument(
                            TdApi.InputFileLocal(part.path),
                            preview?.let { TdApi.InputThumbnail(TdApi.InputFileLocal(it.file.path), it.width, it.height) },
                            true,
                        ),
                        MessageCodec.format(caption),
                    )
                    val message = sendWatched(chat, content, MessageSender.partKey(file.id, index)) { meter.report(start + it) }
                    db.withTransaction {
                        if (index == 0) dao.saveFiles(listOf(DriveFileEntity.fromModel(file.copy(messageId = message.id))))
                        dao.saveParts(listOf(DriveFilePartEntity(file.id, index, message.id, length)))
                        dao.setTransferProgress(item.id, start + length)
                    }
                    part.delete()
                }
            }
        } finally {
            dir.deleteRecursively()
        }
        item.options.importKey?.let { dao.saveImportItem(ImportItemEntity(it, file.id)) }
        item.options.watched?.let { dao.saveWatchedFiles(listOf(WatchedFileEntity(item.sourceUri, it))) }
        onUploaded(item, total)
        if (item.isBackup || item.bucketId.isNotEmpty()) {
            dao.saveBackupRecords(
                listOf(
                    BackupRecordEntity(
                        localUri = item.sourceUri, mediaStoreId = picked.lastPathSegment?.toLongOrNull() ?: 0L,
                        displayName = item.fileName, sizeBytes = item.options.smallCopyOf ?: total, dateTaken = item.takenAt ?: 0L,
                        bucketId = item.bucketId, driveFileId = file.id, verified = true, smallCopy = small != null,
                    ),
                ),
            )
        }
        finish(item, total, partCount)
        dropOwnedSource(item)
    }

    /** The message keeps its place, name and albums, and only its contents change. */
    private suspend fun runOriginal(item: TransferItem) {
        val file = dao.file(item.fileId)?.toModel() ?: throw TransferException("The small copy is no longer in your drive.")
        val uri = item.sourceUri.toUri()
        val total = source.measure(uri)
        if (total > partSize) throw TransferException("This original is too large to take the place of its small copy.")
        val whole = file.copy(sizeBytes = total, originalSizeBytes = null, mimeType = item.mimeType)
        val dir = File(spoolRoot, item.id).apply { mkdirs() }
        try {
            val part = File(dir, file.name.replace('/', '_').takeLast(200))
            if (source.open(uri).use { source.spool(it, part, total) } != total) throw TransferException("This file changed on the phone while it was uploading.")
            replaceContents(whole, part, source.preview(uri, file.kind, File(dir, "preview.jpg")))
        } finally {
            dir.deleteRecursively()
        }
        dao.originalSent(file.id)
        onUploaded(item, total)
        finish(item, total, 1)
    }

    /** Sends [body] into the message [file] already has, and records what came of it. */
    suspend fun replaceContents(file: DriveFile, body: File, preview: UploadSource.Preview?) {
        val content = TdApi.InputMessageDocument(
            TdApi.InputDocument(
                TdApi.InputFileLocal(body.path),
                preview?.let { TdApi.InputThumbnail(TdApi.InputFileLocal(it.file.path), it.width, it.height) },
                true,
            ),
            MessageCodec.format(CaptionProtocol.encodeFile(file, file.folderId?.let { dao.folder(it)?.name })),
        )
        gateway.call(TdApi.EditMessageMedia(chatId(), file.messageId, null, content))
        db.withTransaction {
            dao.saveFiles(listOf(DriveFileEntity.fromModel(file.copy(thumbnailPath = null))))
            dao.saveParts(listOf(DriveFilePartEntity(file.id, 0, file.messageId, file.sizeBytes)))
        }
    }

    private suspend fun sendWatched(chat: Long, content: TdApi.InputMessageContent, key: String, onBytes: (Long) -> Unit): TdApi.Message {
        val uploading = MutableStateFlow(0)
        val watcher = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            gateway.updates.collect {
                if (it is TdApi.UpdateFile && it.file.id == uploading.value) onBytes(it.file.remote.uploadedSize)
            }
        }
        try {
            return sender.send(chat, content, key) { draft -> uploading.value = MessageCodec.media(draft)?.file?.id ?: 0 }
        } finally {
            watcher.cancel()
        }
    }

    private suspend fun finish(item: TransferItem, bytes: Long, parts: Int) = dao.saveTransfers(
        listOf(
            TransferEntity.fromModel(
                item.copy(status = TransferStatus.COMPLETED, totalBytes = bytes, transferredBytes = bytes, totalParts = parts, errorMessage = null),
            ),
        ),
    )

    private fun dropOwnedSource(item: TransferItem) {
        if (item.ownsSource) item.sourceUri.toUri().path?.let { File(it).delete() }
    }

    private val spoolRoot get() = File(context.cacheDir, "uploads")

    /** Turns byte counts into a steady speed, updating the screen a few times a second at most. */
    private inner class Meter(private val id: String) {
        private var lastAt = 0L
        private var lastBytes = -1L
        private var speed = 0.0

        @Synchronized
        fun report(bytes: Long) {
            val now = System.nanoTime() / 1_000_000
            if (lastBytes >= 0 && now - lastAt < 400) return
            if (lastBytes >= 0) {
                val current = (bytes - lastBytes).coerceAtLeast(0) * 1000.0 / (now - lastAt)
                speed = if (speed == 0.0) current else speed * 0.7 + current * 0.3
            }
            lastAt = now
            lastBytes = bytes
            _progress.update { it + (id to LiveProgress(bytes, speed.toLong())) }
        }
    }

    private companion object {
        val UNFINISHED = listOf(TransferStatus.QUEUED, TransferStatus.RUNNING, TransferStatus.PAUSED).map { it.name }
    }
}
