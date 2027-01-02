package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.local.DriveAlbumEntity
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.DriveFileEntity
import io.aravind9643.teledrive.data.local.DriveFilePartEntity
import io.aravind9643.teledrive.data.local.DriveFolderEntity
import io.aravind9643.teledrive.data.local.PendingEditEntity
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.DriveRecord
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import androidx.room.withTransaction
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.drinkless.tdlib.TdApi

/**
 * Every change shows on the phone first and waits here until Telegram has it, so working offline
 * is the same as working online. A change goes out as "set this field", laid over the message as
 * Telegram has it by then, so it never undoes what another device did to the other fields.
 */
class Outbox(
    private val gateway: TelegramGateway,
    private val sender: MessageSender,
    private val db: DriveDatabase,
) {
    private val dao = db.driveDao()
    private val flushing = Mutex()

    private val _rejections = MutableSharedFlow<String>(extraBufferCapacity = 16)
    /** Changes Telegram turned down for good, in words for the person who made them. */
    val rejections: SharedFlow<String> = _rejections.asSharedFlow()

    suspend fun editFiles(ids: Collection<String>, action: EditAction, payload: (DriveFile) -> String = { "" }) = db.withTransaction {
        val now = System.currentTimeMillis()
        val files = ids.toList().chunked(500).flatMap { dao.files(it) }.map { it.toModel() }
        val edits = files.map { PendingEditEntity(targetType = FILE, targetId = it.id, targetName = it.name, action = action.name, payload = payload(it), createdAt = now) }
        dao.saveFiles(files.zip(edits) { file, edit -> DriveFileEntity.fromModel(file.applying(action, edit.payload, now).copy(pendingEdit = true)) })
        dao.addPendingEdits(edits)
    }

    suspend fun editFolder(id: String, action: EditAction, payload: String = "") = db.withTransaction {
        val now = System.currentTimeMillis()
        val folder = dao.folder(id)?.toModel() ?: return@withTransaction
        dao.saveFolders(listOf(DriveFolderEntity.fromModel(folder.applying(action, payload, now).copy(pendingEdit = true))))
        dao.addPendingEdits(listOf(PendingEditEntity(targetType = FOLDER, targetId = id, targetName = folder.name, action = action.name, payload = payload, createdAt = now)))
    }

    suspend fun createFolder(folder: DriveFolder) = db.withTransaction {
        dao.saveFolders(listOf(DriveFolderEntity.fromModel(folder.copy(pendingEdit = true))))
        dao.addPendingEdits(listOf(PendingEditEntity(targetType = FOLDER, targetId = folder.id, targetName = folder.name, action = EditAction.CREATE.name)))
    }

    suspend fun createAlbum(album: DriveAlbum) = db.withTransaction {
        dao.saveAlbums(listOf(DriveAlbumEntity.fromModel(album)))
        dao.addPendingEdits(listOf(PendingEditEntity(targetType = ALBUM, targetId = album.id, targetName = album.name, action = EditAction.CREATE.name)))
    }

    /** Sends what is waiting, oldest first. Stops at the first sign of trouble with the connection. */
    suspend fun flush(chatId: Long) = flushing.withLock {
        while (true) {
            val waiting = dao.pendingEdits()
            val first = waiting.firstOrNull() ?: return@withLock
            val batch = waiting.filter { it.targetType == first.targetType && it.targetId == first.targetId }
            try {
                when (first.targetType) {
                    FOLDER -> pushFolder(chatId, batch)
                    ALBUM -> pushAlbum(chatId, batch)
                    else -> pushFile(chatId, batch)
                }
            } catch (e: TelegramException) {
                if (!e.isPermanent) throw e
                abandon(batch)
                _rejections.emit("Telegram didn't accept the change to ${first.targetName}: ${e.message}")
            }
        }
    }

    private suspend fun pushFile(chatId: Long, batch: List<PendingEditEntity>) {
        val local = dao.file(batch.first().targetId)?.toModel() ?: return settle(batch)
        if (local.adopted) return adopt(chatId, local, batch)

        val remote = gateway.callOrNull(TdApi.GetMessage(chatId, local.messageId))?.let(MessageCodec::decode) as? DriveRecord.File
            ?: return abandon(batch)
        val merged = batch.fold(remote.file) { file, edit -> file.applying(edit.kind ?: return@fold file, edit.payload, edit.createdAt) }
        edit { gateway.call(TdApi.EditMessageCaption(chatId, local.messageId, null, MessageCodec.format(caption(merged)), false)) }
        db.withTransaction {
            settle(batch)
            // Something else may have been changed while Telegram was answering.
            if (dao.pendingEdits().none { it.targetId == local.id }) {
                dao.saveFiles(listOf(DriveFileEntity.fromModel(merged.withLocalState(local))))
            }
        }
    }

    /**
     * Telegram doesn't let anyone edit a forwarded message, so changing one replaces it with the
     * drive's own copy. The copy is made inside Telegram and nothing is uploaded again.
     */
    private suspend fun adopt(chatId: Long, local: DriveFile, batch: List<PendingEditEntity>) {
        val owned = local.copy(id = DriveIds.newId(), adopted = false, pendingEdit = false)
        val copy = TdApi.InputMessageForwarded(
            chatId, local.messageId, false, false, 0,
            TdApi.MessageCopyOptions(true, true, MessageCodec.format(caption(owned)), false),
        )
        val sent = sender.send(chatId, copy)
        db.withTransaction {
            val filed = owned.copy(messageId = sent.id)
            dao.deleteFiles(listOf(local.id))
            dao.deleteParts(listOf(local.id))
            dao.saveFiles(listOf(DriveFileEntity.fromModel(filed)))
            dao.saveParts(listOf(DriveFilePartEntity(filed.id, 0, sent.id, filed.sizeBytes)))
            // Everything waiting for the old id is already in the row that was copied.
            val late = dao.pendingEdits().filter { it.targetId == local.id && batch.none { b -> b.id == it.id } }
            dao.deletePendingEditsFor(listOf(local.id))
            dao.addPendingEdits(late.map { it.copy(id = 0, targetId = filed.id) })
        }
        gateway.callOrNull(TdApi.DeleteMessages(chatId, longArrayOf(local.messageId), true))
    }

    private suspend fun pushFolder(chatId: Long, batch: List<PendingEditEntity>) {
        val local = dao.folder(batch.first().targetId)?.toModel() ?: return settle(batch)
        val merged: DriveFolder
        if (local.messageId == 0L) {
            val sent = sender.send(chatId, MessageCodec.text(caption(local)))
            merged = local.copy(messageId = sent.id)
        } else {
            val remote = gateway.callOrNull(TdApi.GetMessage(chatId, local.messageId))?.let(MessageCodec::decode) as? DriveRecord.Folder
                ?: return abandon(batch)
            merged = batch.fold(remote.folder) { folder, edit -> folder.applying(edit.kind ?: return@fold folder, edit.payload, edit.createdAt) }
            edit { gateway.call(TdApi.EditMessageText(chatId, local.messageId, null, MessageCodec.text(caption(merged)))) }
        }
        db.withTransaction {
            settle(batch)
            val late = dao.pendingEdits().any { it.targetId == local.id }
            val current = dao.folder(local.id)?.toModel()
            dao.saveFolders(
                listOf(
                    DriveFolderEntity.fromModel(
                        if (late && current != null) current.copy(messageId = merged.messageId) else merged.copy(pendingEdit = false),
                    ),
                ),
            )
        }
    }

    private suspend fun pushAlbum(chatId: Long, batch: List<PendingEditEntity>) {
        val album = dao.album(batch.first().targetId)?.toModel()
        if (album != null && album.messageId == 0L) {
            val sent = sender.send(chatId, MessageCodec.text(CaptionProtocol.encodeAlbum(album)))
            dao.saveAlbums(listOf(DriveAlbumEntity.fromModel(album.copy(messageId = sent.id))))
        }
        settle(batch)
    }

    private suspend fun settle(batch: List<PendingEditEntity>) = dao.deletePendingEdits(batch.map { it.id })

    /** Drops changes that can't be made and shows the record without the "waiting" mark. */
    private suspend fun abandon(batch: List<PendingEditEntity>) = db.withTransaction<Unit> {
        settle(batch)
        val id = batch.first().targetId
        dao.file(id)?.let { dao.saveFiles(listOf(it.copy(pendingEdit = false))) }
        dao.folder(id)?.let { dao.saveFolders(listOf(it.copy(pendingEdit = false))) }
    }

    private suspend fun edit(request: suspend () -> Unit) = try {
        request()
    } catch (e: TelegramException) {
        if ("MESSAGE_NOT_MODIFIED" !in e.message) throw e else Unit
    }

    private suspend fun caption(file: DriveFile) = CaptionProtocol.encodeFile(file, file.folderId?.let { dao.folder(it)?.name })
    private suspend fun caption(folder: DriveFolder) = CaptionProtocol.encodeFolder(folder, folder.parentId?.let { dao.folder(it)?.name })

    private val PendingEditEntity.kind: EditAction? get() = EditAction.entries.firstOrNull { it.name == action }

    companion object {
        const val FILE = "file"
        const val FOLDER = "folder"
        const val ALBUM = "album"
    }
}

/** Adds back what only this phone knows about a file. */
fun DriveFile.withLocalState(local: DriveFile?): DriveFile =
    if (local == null) this else copy(thumbnailPath = local.thumbnailPath, localPath = local.localPath, isOffline = local.isOffline)
