package io.aravind9643.teledrive.data.repository.backup

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.local.inChunks
import io.aravind9643.teledrive.data.local.phone.LocalMedia
import io.aravind9643.teledrive.data.local.phone.MediaScanner
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import io.aravind9643.teledrive.data.repository.transfer.SourceInfo
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadRequest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi

private val LocalMedia.shelf get() = if (isVideo) BackupShelf.VIDEOS else BackupShelf.PHOTOS

class BackupManager(
    private val scanner: MediaScanner,
    private val gateway: TelegramGateway,
    private val dao: DriveDao,
    private val preferences: PreferencesManager,
    private val repository: DriveRepository,
    private val transfers: TransferQueue,
    private val chatId: suspend () -> Long,
    private val metered: () -> Boolean,
) {
    /** Queues every photo that isn't in the drive yet and returns how many there were. */
    suspend fun queueNew(): Int = withContext(Dispatchers.IO) {
        if (!scanner.canRead) return@withContext 0
        val prefs = preferences.current()
        val media = scanner.scan(prefs.backupBuckets).filter { prefs.backupVideos || !it.isVideo }
        transfers.retryBackup()
        val plan = BackupPlanner.plan(
            media = media,
            records = dao.backupRecords(),
            driveFiles = dao.files().map { it.toModel() },
            inQueue = dao.transfers(TransferStatus.entries.map { it.name } - TransferStatus.COMPLETED.name)
                .filter { it.isBackup }.map { it.sourceUri }.toSet(),
        )
        plan.stale.map { it.localUri }.inChunks { dao.deleteBackupRecords(it) }
        dao.saveBackupRecords(plan.recognised)
        val rules = preferences.dataRules.first()
        if (plan.upload.isNotEmpty()) {
            val home = BackupFolders(repository)
            val folders = plan.upload.distinctBy { it.bucketId to it.shelf }.associate { (it.bucketId to it.shelf) to home.place(it.bucketName, it.shelf, prefs.backupPlaces[it.bucketId]) }
            transfers.upload(
                plan.upload.map {
                    // On mobile data a small copy can go ahead of an original that has to wait for Wi-Fi.
                    val small = prefs.smallCopiesFirst && !it.isVideo && it.sizeBytes > 500_000 && metered() && !rules.allowsBackup(false, it.sizeBytes, metered = true)
                    UploadRequest(
                        it.uri, folders[it.bucketId to it.shelf], it.name, it.takenAt, isBackup = true, bucketId = it.bucketId,
                        options = if (small) TransferOptions(smallCopyOf = it.sizeBytes, anyNetwork = true) else TransferOptions(),
                        info = SourceInfo(it.name, it.sizeBytes, it.mimeType),
                    )
                },
            )
        }
        sendOriginals(media)
        preferences.setLastBackupAt(System.currentTimeMillis())
        plan.upload.size
    }

    /** Photos that went up as small copies get their originals now that the network allows it. */
    private suspend fun sendOriginals(media: List<LocalMedia>) {
        if (metered() && preferences.current().backupMobile == MobileBackup.NEVER) return
        val busy = dao.transfers(TransferStatus.entries.map { it.name } - TransferStatus.COMPLETED.name).filter { it.toModel().options.original }.map { it.fileId }.toSet()
        val small = dao.backupRecords().filter { it.verified && it.smallCopy && it.driveFileId !in busy }.associateBy { it.localUri }
        transfers.upload(
            media.mapNotNull { item ->
                val record = small[item.uri.toString()] ?: return@mapNotNull null
                if (dao.file(record.driveFileId) == null) return@mapNotNull null
                UploadRequest(
                    item.uri, null, item.name, item.takenAt, isBackup = true, bucketId = item.bucketId, fileId = record.driveFileId,
                    options = TransferOptions(original = true), info = SourceInfo(item.name, item.sizeBytes, item.mimeType),
                )
            },
        )
    }

    /** Asks Telegram about every file again right before anything is offered for deletion. */
    suspend fun findRemovable(): List<LocalMedia> = withContext(Dispatchers.IO) {
        if (!scanner.canRead) return@withContext emptyList()
        val candidates = BackupPlanner.removable(scanner.scan(), dao.backupRecords(), dao.files().map { it.toModel() })
        candidates.chunked(100).flatMap { chunk ->
            val wanted = chunk.associateWith { c -> (listOf(c.file.messageId) + dao.parts(c.file.id).map { it.messageId }).distinct() }
            val present = wanted.values.flatten().distinct().chunked(100).flatMap { ids ->
                gateway.call(TdApi.GetMessages(chatId(), ids.toLongArray())).messages.filterNotNull().map { it.id }
            }.toSet()
            chunk.filter { c -> dao.parts(c.file.id).size >= c.file.partCount && present.containsAll(wanted.getValue(c)) }
        }.map { it.media }
    }
}
