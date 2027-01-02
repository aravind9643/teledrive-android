package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.local.DriveAlbumEntity
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.PendingEditEntity
import io.aravind9643.teledrive.data.local.PlayPositionEntity
import io.aravind9643.teledrive.data.local.RecentOpenEntity
import io.aravind9643.teledrive.data.local.inChunks
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.DriveRecord
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.remote.telegram.callOrNull
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import org.drinkless.tdlib.TdApi
import java.io.File

/** Everything the app can do to files, folders and albums. */
class DriveRepository(
    private val gateway: TelegramGateway,
    private val db: DriveDatabase,
    private val outbox: Outbox,
    private val checkpoints: CheckpointStore,
    scope: CoroutineScope,
    /** Called after a change is saved on the phone, to send it on. */
    private val onChanged: () -> Unit,
) {
    private val dao = db.driveDao()
    private val making = Mutex()

    val snapshot: StateFlow<DriveSnapshot> = combine(dao.observeFolders(), dao.observeFiles(), dao.observeAlbums()) { folders, files, albums ->
        DriveSnapshot(folders.map { it.toModel() }, files.map { it.toModel() }, albums.map { it.toModel() }, loaded = true)
    }.conflate().flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Eagerly, DriveSnapshot())

    val pendingEdits: Flow<List<PendingEditEntity>> = dao.observePendingEdits()
    val recentIds: Flow<List<String>> = dao.observeRecentIds()

    suspend fun createFolder(name: String, parentId: String?, isPrivate: Boolean = false, noPhotos: Boolean = false): DriveFolder {
        val folder = DriveFolder(id = DriveIds.newId(), name = name.trim(), parentId = parentId, isPrivate = isPrivate, noPhotos = noPhotos)
        outbox.createFolder(folder)
        onChanged()
        return folder
    }

    /** The folder with this name in [parentId], made if it isn't there. */
    suspend fun ensureFolder(name: String, parentId: String?, noPhotos: Boolean = false): String = making.withLock {
        dao.folders().firstOrNull { it.name == name && it.parentId == parentId && it.trashedAt == null }?.id
            ?: createFolder(name, parentId, noPhotos = noPhotos).id
    }

    /**
     * The folder the app uses for [role], whatever it is called and wherever it was moved. One in the
     * trash doesn't count. A folder with the usual name in the usual place takes the role on.
     *
     * When the usual name has changed, [formerly] is the one before. Only a folder with that name is taken for ours
     * then, and it gets the new name unless another folder already has it.
     */
    suspend fun ensureRole(role: String, name: String, parentId: String?, noPhotos: Boolean = false, formerly: String? = null): String = making.withLock {
        val drive = DriveSnapshot(dao.folders().map { it.toModel() }, loaded = true)
        val usable = drive.folders.filter { folder -> drive.path(folder.id).none { it.trashedAt != null } }
        val free = formerly == null || usable.none { it.name == name && it.parentId == parentId }
        suspend fun renew(folder: DriveFolder) {
            if (folder.name != formerly || !free) return
            outbox.editFolder(folder.id, EditAction.RENAME, name)
            onChanged()
        }
        // Two phones may each have made one before they heard of the other. Both settle on the older.
        usable.filter { it.role == role }.minWithOrNull(compareBy({ it.addedAt }, { it.id }))?.let { renew(it); return it.id }
        usable.firstOrNull { it.role == null && it.name == (formerly ?: name) && it.parentId == parentId }?.let {
            outbox.editFolder(it.id, EditAction.SET_ROLE, role)
            renew(it)
            onChanged()
            return it.id
        }
        val folder = DriveFolder(DriveIds.newId(), if (free) name else formerly ?: name, parentId, noPhotos = noPhotos, extra = mapOf(DriveFolder.ROLE to CaptionProtocol.escapeValue(role)))
        outbox.createFolder(folder)
        onChanged()
        folder.id
    }

    /** Whether a folder exists and neither it nor one around it is in the trash. */
    suspend fun isUsable(folderId: String): Boolean =
        DriveSnapshot(dao.folders().map { it.toModel() }, loaded = true).path(folderId).let { path -> path.isNotEmpty() && path.none { it.trashedAt != null } }

    /** Shows or hides a folder's photos and videos in Timeline. */
    suspend fun setInTimeline(folderId: String, shown: Boolean) {
        val folder = dao.folder(folderId) ?: return
        if (folder.noPhotos != shown) return
        outbox.editFolder(folderId, EditAction.SET_NO_PHOTOS, if (shown) "0" else "1")
        onChanged()
    }

    suspend fun ensurePath(names: List<String>, parentId: String?): String? = names.fold(parentId) { parent, name -> ensureFolder(name, parent) }

    suspend fun ensureAlbum(name: String): DriveAlbum = making.withLock {
        dao.albums().firstOrNull { it.name == name }?.toModel() ?: createAlbum(name)
    }

    /** An album isn't in the outbox, so renaming one needs the connection. */
    suspend fun renameAlbum(chatId: Long, album: DriveAlbum, name: String) {
        val renamed = album.copy(name = name.trim(), changedAt = System.currentTimeMillis())
        if (album.messageId == 0L) throw IllegalStateException("it's still on its way to Telegram")
        gateway.call(TdApi.EditMessageText(chatId, album.messageId, null, MessageCodec.text(CaptionProtocol.encodeAlbum(renamed))))
        dao.saveAlbums(listOf(DriveAlbumEntity.fromModel(renamed)))
    }

    suspend fun createAlbum(name: String): DriveAlbum {
        val album = DriveAlbum(id = DriveIds.newId(), name = name.trim())
        outbox.createAlbum(album)
        onChanged()
        return album
    }

    suspend fun edit(files: Collection<DriveFile>, action: EditAction, payload: String = "") {
        outbox.editFiles(files.map { it.id }, action) { payload }
        onChanged()
    }

    /** Like [edit], with a payload of each file's own. Undo puts everything back this way. */
    suspend fun editEach(files: Collection<DriveFile>, action: EditAction, payload: (DriveFile) -> String) {
        val before = files.associateBy { it.id }
        outbox.editFiles(before.keys, action) { payload(before.getValue(it.id)) }
        onChanged()
    }

    /** Brings back the version [file] took the place of, and trashes [file] in turn. */
    suspend fun restorePrevious(file: DriveFile, previous: DriveFile) {
        outbox.editFiles(listOf(previous.id), EditAction.RESTORE)
        outbox.editFiles(listOf(file.id), EditAction.REPLACE) { previous.id }
        onChanged()
    }

    val offlineFolders: Flow<List<String>> = dao.observeOfflineFolders()
    val positions: Flow<List<PlayPositionEntity>> = dao.observePositions()

    suspend fun addToAlbum(files: Collection<DriveFile>, albumId: String) {
        outbox.editFiles(files.map { it.id }, EditAction.SET_ALBUMS) { (it.albumIds + albumId).distinct().joinToString(",") }
        onChanged()
    }

    suspend fun removeFromAlbum(files: Collection<DriveFile>, albumId: String) {
        outbox.editFiles(files.map { it.id }, EditAction.SET_ALBUMS) { (it.albumIds - albumId).joinToString(",") }
        onChanged()
    }

    suspend fun edit(folder: DriveFolder, action: EditAction, payload: String = "") {
        if (action == EditAction.MOVE && payload in snapshot.value.branch(folder.id)) return
        outbox.editFolder(folder.id, action, payload)
        onChanged()
    }

    /** Deletes the messages from Telegram first. The phone forgets them only once that worked. */
    suspend fun deleteForever(chatId: Long, files: Collection<DriveFile>, folders: Collection<DriveFolder> = emptyList()) {
        val state = readNow()
        val folderIds = folders.flatMap { state.branch(it.id) }.toSet()
        val doomed = (files + state.files.filter { it.folderId in folderIds }).distinctBy { it.id }
        val fileIds = doomed.map { it.id }
        val parts = dao.parts().filter { it.fileId in fileIds.toHashSet() }
        val messages = doomed.map { it.messageId } + parts.map { it.messageId } +
            state.folders.filter { it.id in folderIds }.map { it.messageId }

        messages.filter { it != 0L }.distinct().chunked(100).forEach {
            gateway.call(TdApi.DeleteMessages(chatId, it.toLongArray(), true))
        }
        doomed.mapNotNull { it.localPath }.forEach { File(it).delete() }
        fileIds.inChunks {
            dao.deleteFiles(it)
            dao.deleteParts(it)
            dao.deletePendingEditsFor(it)
        }
        folderIds.forEach { dao.removeOfflineFolder(it) }
        folderIds.toList().inChunks {
            dao.deleteFolders(it)
            dao.deletePendingEditsFor(it)
        }
    }

    suspend fun deleteAlbum(chatId: Long, album: DriveAlbum) {
        val members = snapshot.value.files.filter { album.id in it.albumIds }
        if (members.isNotEmpty()) removeFromAlbum(members, album.id)
        if (album.messageId != 0L) gateway.call(TdApi.DeleteMessages(chatId, longArrayOf(album.messageId), true))
        dao.deleteAlbums(listOf(album.id))
        dao.deletePendingEditsFor(listOf(album.id))
    }

    suspend fun emptyExpiredTrash(chatId: Long, now: Long = System.currentTimeMillis()) {
        val cutoff = now - TRASH_DAYS * SyncEngine.DAY_MS
        val state = readNow()
        val files = state.trashedFiles.filter { (it.trashedAt ?: now) < cutoff }
        val folders = state.trashedFolders.filter { (it.trashedAt ?: now) < cutoff }
        if (files.isNotEmpty() || folders.isNotEmpty()) deleteForever(chatId, files, folders)
    }

    /** Deleting can't be undone, so it goes by the index itself and not by what a screen last showed. */
    private suspend fun readNow() =
        DriveSnapshot(dao.folders().map { it.toModel() }, dao.files().map { it.toModel() }, loaded = true)

    suspend fun markOpened(file: DriveFile) = dao.markOpened(RecentOpenEntity(file.id))

    /** Files with a preview keep it in their message, so the messages are what has to be asked. */
    private suspend fun withoutPreview(chatId: Long, files: List<DriveFile>): List<DriveFile> = files.chunked(100).flatMap { chunk ->
        val bare = gateway.call(TdApi.GetMessages(chatId, chunk.map { it.messageId }.toLongArray())).messages.filterNotNull()
            .filter { MessageCodec.media(it)?.thumbnail == null }.map { it.id }.toSet()
        chunk.filter { it.messageId in bare }
    }

    /** Split files that lost a part. One still on its way up, paused or failed is only unfinished. */
    suspend fun broken(): List<DriveFile> {
        val counts = dao.parts().groupingBy { it.fileId }.eachCount()
        val unfinished = dao.transfers((TransferStatus.entries - TransferStatus.COMPLETED - TransferStatus.CANCELLED).map { it.name })
            .filter { it.type == TransferType.UPLOAD.name }.mapTo(HashSet()) { it.fileId }
        return dao.files().map { it.toModel() }.filter { it.partCount > 1 && (counts[it.id] ?: 0) < it.partCount && it.id !in unfinished }
    }

    suspend fun health(anchor: DriveAnchor): DriveHealth {
        val drive = readNow()
        val media = drive.files.filter { it.isMedia && it.trashedAt == null && it.messageId != 0L }
        val soon = System.currentTimeMillis() - (TRASH_DAYS - 7) * SyncEngine.DAY_MS
        val chat = gateway.call(TdApi.GetChat(anchor.chatId))
        val pinned = gateway.callOrNull(TdApi.GetChatPinnedMessage(anchor.chatId))
        val checkpoint = checkpoints.read()
        return DriveHealth(
            channelTitle = chat.title,
            markerPinned = pinned?.let(MessageCodec::decode) is DriveRecord.Marker,
            autoDeleteSeconds = chat.messageAutoDeleteTime,
            twoStepEnabled = gateway.callOrNull(TdApi.GetPasswordState())?.hasPassword,
            snapshotUpdatedAt = checkpoint.indexUpdatedAt.takeIf { it > 0 },
            lastFullSyncAt = checkpoint.lastFullSyncAt.takeIf { it > 0 },
            channelIsPrivate = (chat.type as? TdApi.ChatTypeSupergroup)
                ?.let { gateway.callOrNull(TdApi.GetSupergroup(it.supergroupId)) }?.usernames?.activeUsernames.isNullOrEmpty(),
            missingParts = broken().map { if (drive.isPrivate(it)) it.copy(name = "Something in Private space") else it },
            withoutPreview = withoutPreview(anchor.chatId, media),
            lostBackups = dao.countLostBackups(),
            leavingTrashSoon = drive.trashedFiles.count { (it.trashedAt ?: Long.MAX_VALUE) < soon },
            accountTtlDays = gateway.callOrNull(TdApi.GetAccountTtl())?.days,
        )
    }

    suspend fun turnOffAutoDelete(anchor: DriveAnchor) {
        gateway.call(TdApi.SetChatMessageAutoDeleteTime(anchor.chatId, 0))
    }

    /** Takes away the public link, so the channel can't be found any more. */
    suspend fun makePrivate(anchor: DriveAnchor) {
        val type = gateway.call(TdApi.GetChat(anchor.chatId)).type as? TdApi.ChatTypeSupergroup ?: return
        gateway.callOrNull(TdApi.DisableAllSupergroupUsernames(type.supergroupId))
        gateway.call(TdApi.SetSupergroupUsername(type.supergroupId, ""))
    }

    suspend fun setAccountLife(days: Int) {
        gateway.call(TdApi.SetAccountTtl(TdApi.AccountTtl(days)))
    }

    suspend fun pinMarker(anchor: DriveAnchor) {
        gateway.call(TdApi.PinChatMessage(anchor.chatId, anchor.markerMessageId, true, false))
    }

    companion object {
        const val TRASH_DAYS = 30
    }
}
