package io.aravind9643.teledrive.ui

import kotlinx.coroutines.flow.first
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.phone.PhoneShelf
import io.aravind9643.teledrive.data.phone.OfflineKeeper
import android.provider.MediaStore
import android.os.Build
import android.app.PendingIntent
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.delay
import kotlinx.coroutines.CompletableDeferred
import io.aravind9643.teledrive.data.protocol.Formatters
import io.aravind9643.teledrive.data.share.DriveDocumentsProvider
import io.aravind9643.teledrive.data.chat.TelegramChat
import io.aravind9643.teledrive.data.transfer.Asker
import io.aravind9643.teledrive.data.transfer.DataChoice
import io.aravind9643.teledrive.data.transfer.NameChoice
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.aravind9643.teledrive.TeleDriveApp
import io.aravind9643.teledrive.data.drive.DriveSnapshot
import io.aravind9643.teledrive.data.drive.DriveStatus
import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.model.SortDirection
import io.aravind9643.teledrive.data.model.SortField
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.transfer.UploadRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class UiMessage(val text: String, val action: String? = null, val onAction: () -> Unit = {})

/** Something only the person can decide, asked in a dialog. */
sealed interface Question {
    data class SameNames(val names: List<String>, val answer: (NameChoice?) -> Unit) : Question
    data class MobileData(val bytes: Long, val answer: (DataChoice?) -> Unit) : Question
}

/** Opens the message that holds a file. Telegram numbers messages in steps of 2^20 for its apps. */
fun telegramLink(chatId: Long, messageId: Long): String? =
    if (messageId <= 0L) null else "tg://privatepost?channel=${-chatId - 1_000_000_000_000L}&post=${messageId shr 20}"

class DriveViewModel(application: Application) : AndroidViewModel(application), DriveActions {
    private val graph = (application as TeleDriveApp).graph
    private val repository = graph.repository

    val snapshot: StateFlow<DriveSnapshot> = repository.snapshot
    val status: StateFlow<DriveStatus> = graph.session.status
    val connection = graph.telegram.connection
    val progress = graph.transfers.progress
    /** Null until read from disk, so nothing is drawn on a guess about the theme or the lock. */
    val preferences = graph.preferences.preferences.keep(null)
    val auth = graph.telegram.auth
    val transfers = graph.transfers.transfers.keep(emptyList<TransferItem>())
    val pendingEdits = repository.pendingEdits.keep(emptyList())
    val backedUp = combine(graph.backupRecords, snapshot) { records, _ -> records.count { it.verified } }.keep(0)
    val recent = combine(snapshot, repository.recentIds) { drive, opened ->
        val byId = drive.visibleFiles.associateBy { it.id }
        (opened.mapNotNull(byId::get) + drive.visibleFiles.take(12)).distinctBy { it.id }.take(12)
    }.keep(emptyList())

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()
    private val _intents = Channel<Intent>(Channel.BUFFERED)
    /** Screens of other apps to open. */
    val intents: Flow<Intent> = _intents.receiveAsFlow()

    init {
        viewModelScope.launch { graph.outbox.rejections.collect { say(it) } }
    }

    private fun <T> Flow<T>.keep(initial: T) = stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    fun say(text: String, action: String? = null, onAction: () -> Unit = {}) {
        _messages.trySend(UiMessage(text, action, onAction))
    }

    /** Work outlives the screen it was started from, so it runs in the app's own scope. */
    private fun run(failure: String, block: suspend () -> Unit) {
        graph.scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say("$failure: ${e.message ?: "unknown reason"}")
            }
        }
    }

    private fun count(files: Int) = if (files == 1) "1 file" else "$files files"

    override fun refresh(full: Boolean) = run("The drive couldn't refresh") { graph.session.refresh(full) }
    override fun setView(mode: ViewMode) = run("Not saved") { graph.preferences.setViewMode(mode) }
    override fun setSort(field: SortField, direction: SortDirection) = run("Not saved") { graph.preferences.setSort(field, direction) }

    override fun upload(uris: List<Uri>, folderId: String?) = run("Upload didn't start") {
        if (uris.isEmpty()) return@run
        val resolver = getApplication<Application>().contentResolver
        submit(
            uris.map { uri ->
                // Lasting access lets the upload carry on after a restart. Without it, work from a copy.
                val lasting = runCatching { resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }.isSuccess
                UploadRequest(uri, folderId, copyFirst = !lasting)
            },
        )
    }

    private suspend fun submit(requests: List<UploadRequest>) {
        when (val queued = graph.desk.submit(requests, asker)) {
            null -> requests.filter { it.ownsSource }.forEach { it.uri.path?.let { path -> java.io.File(path).delete() } }
            0 -> say("Nothing new to upload")
            else -> say("Uploading ${count(queued)}")
        }
    }

    /** A photo, video or scan made just now for the drive. */
    fun uploadCaptured(file: java.io.File, folderId: String?) = run("Upload didn't start") {
        if (file.length() > 0) submit(listOf(UploadRequest(Uri.fromFile(file), folderId, file.name, ownsSource = true)))
    }

    /** Puts an edited photo beside the one it came from, with the same date, so they stay together in Photos. */
    suspend fun saveEdited(original: DriveFile, edited: android.graphics.Bitmap) {
        val name = "${original.name.substringBeforeLast('.')} edited.jpg"
        val file = java.io.File(java.io.File(getApplication<android.app.Application>().filesDir, "import").apply { mkdirs() }, "${java.util.UUID.randomUUID()}.jpg")
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { file.outputStream().use { check(edited.compress(android.graphics.Bitmap.CompressFormat.JPEG, 94, it)) } }
        run("Copy not saved") { submit(listOf(UploadRequest(Uri.fromFile(file), original.folderId, name, original.effectiveDate, ownsSource = true))) }
    }

    /** A scan arrives as another app's file, which is gone again soon. */
    fun uploadScan(pdf: Uri, folderId: String?) = run("Scan not added") {
        val name = "Scan ${java.text.SimpleDateFormat("yyyy-MM-dd HH.mm", java.util.Locale.US).format(java.util.Date())}.pdf"
        submit(listOf(UploadRequest(pdf, folderId, name, copyFirst = true)))
    }

    override fun uploadFolder(tree: Uri, folderId: String?) = run("Folder not uploaded") {
        say("Reading the folder")
        submit(graph.phone.folder(tree, folderId))
    }

    override fun uploadAlbum(bucketId: String, folderId: String?) = run("Album not uploaded") {
        val album = graph.phone.album(bucketId, folderId)
        if (album.requests.isEmpty()) say("All ${album.alreadyThere} are in your drive already, and now in its album")
        else submit(album.requests)
    }

    // Questions that come up on the way
    private val _question = MutableStateFlow<Question?>(null)
    val question: StateFlow<Question?> = _question
    private val asking = Mutex()

    private suspend fun <T> ask(build: ((T?) -> Unit) -> Question): T? = asking.withLock {
        val answer = CompletableDeferred<T?>()
        _question.value = build { answer.complete(it) }
        try { answer.await() } finally { _question.value = null }
    }

    private val asker = object : Asker {
        override suspend fun sameNames(names: List<String>) = ask<NameChoice> { Question.SameNames(names, it) }
        override suspend fun mobileData(bytes: Long) = ask<DataChoice> { Question.MobileData(bytes, it) }
    }

    override fun renameAlbum(album: DriveAlbum, name: String) = run("Album not renamed") { repository.renameAlbum(chat(), album, name) }

    override fun restorePrevious(file: DriveFile, previous: DriveFile): Unit = run("Not restored") {
        repository.restorePrevious(file, previous)
        say("The earlier version is back", "Undo") { restorePrevious(previous, file) }
    }

    override fun setHeldOffline(folder: DriveFolder, held: Boolean) = run("Not changed") {
        val files = snapshot.value.branch(folder.id).flatMap { snapshot.value.filesIn(it) }
        if (held) {
            if (!graph.desk.keepOffline(files, asker)) return@run
            graph.offline.keep(folder.id)
            say("Keeping ${folder.name} on this phone, ${Formatters.formatBytes(files.sumOf { it.sizeBytes })}")
        } else {
            graph.offline.release(folder.id)
            files.filter { it.isOffline }.forEach { graph.fetcher.removeOffline(it) }
            say("${folder.name} is no longer kept offline")
        }
    }

    override fun playElsewhere(file: DriveFile) = run("Couldn't play") {
        val uri = DriveDocumentsProvider.lend(getApplication(), file)
        _intents.send(Intent.createChooser(Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null))
    }

    override fun send(files: List<DriveFile>, chat: TelegramChat) = run("Not sent") {
        val refused = graph.chats.send(files, chat.id)
        say(if (refused == 0) "Sent ${count(files.size)} to ${chat.title}" else "Telegram didn't take $refused of them. The chat may be in slow mode.")
    }

    override fun setTimelineTile(size: Int) = run("Not saved") { graph.preferences.setTimelineTile(size) }
    override fun setTimelineOrder(newestFirst: Boolean) = run("Not saved") { graph.preferences.setTimelineNewestFirst(newestFirst) }
    override fun pauseAll() = run("Couldn't pause") { graph.transfers.pauseAll() }
    override fun resumeAll() = run("Couldn't resume") { graph.transfers.resumeAll() }
    override fun sendNow(transferId: String) = run("Couldn't send") { graph.transfers.sendNow(transferId) }

    val offlineFolders = repository.offlineFolders.map { it.toSet() }.keep(emptySet())
    val unfinished = combine(snapshot, repository.positions) { drive, positions ->
        val byId = drive.visibleFiles.associateBy { it.id }
        positions.mapNotNull { p -> byId[p.fileId]?.let { it to p.positionMs.toFloat() / p.lengthMs } }
    }.keep(emptyList())

    suspend fun findInside(words: List<String>): Set<String> = graph.contents.find(words)

    override fun createFolder(name: String, parentId: String?) = run("Folder not created") { repository.createFolder(name, parentId) }

    /** For choosing a folder that doesn't exist yet. One with this name in this place is used as it is. */
    fun makeFolder(name: String, parentId: String?, onMade: (String) -> Unit) = run("Folder not created") { onMade(repository.ensureFolder(name.trim(), parentId)) }

    override fun createAlbum(name: String, files: List<DriveFile>) = run("Album not created") {
        val album = repository.createAlbum(name)
        if (files.isNotEmpty()) repository.addToAlbum(files, album.id)
    }

    override fun deleteAlbum(album: DriveAlbum) = run("Album not deleted") {
        repository.deleteAlbum(chat(), album)
        say("Album deleted. Its photos are still in your drive.")
    }

    /** Puts back what each file had before. */
    private fun undo(files: List<DriveFile>, action: EditAction, payload: (DriveFile) -> String) = run("Not undone") { repository.editEach(files, action, payload) }

    override fun rename(file: DriveFile, name: String) {
        edit(listOf(file), EditAction.RENAME, name)
        say("Renamed to $name", "Undo") { undo(listOf(file), EditAction.RENAME) { it.name } }
    }
    override fun rename(folder: DriveFolder, name: String) {
        edit(folder, EditAction.RENAME, name)
        say("Renamed to $name", "Undo") { edit(folder, EditAction.RENAME, folder.name) }
    }
    override fun star(files: List<DriveFile>, starred: Boolean) {
        val changing = files.filter { it.starred != starred }
        edit(changing, if (starred) EditAction.STAR else EditAction.UNSTAR)
        if (changing.size > 1) say(if (starred) "Starred ${count(changing.size)}" else "Star removed from ${count(changing.size)}", "Undo") { edit(changing, if (starred) EditAction.UNSTAR else EditAction.STAR) }
    }
    override fun star(folder: DriveFolder, starred: Boolean) = edit(folder, if (starred) EditAction.STAR else EditAction.UNSTAR)

    override fun move(files: List<DriveFile>, folder: DriveFolder?, targetId: String?) = moveAll(files, listOfNotNull(folder), targetId)
    override fun moveAll(files: List<DriveFile>, folders: List<DriveFolder>, targetId: String?) {
        if (files.isNotEmpty()) edit(files, EditAction.MOVE, targetId.orEmpty())
        folders.forEach { edit(it, EditAction.MOVE, targetId.orEmpty()) }
        say("Moved to ${snapshot.value.folder(targetId)?.name ?: "My drive"}", "Undo") {
            undo(files, EditAction.MOVE) { it.folderId.orEmpty() }
            folders.forEach { edit(it, EditAction.MOVE, it.parentId.orEmpty()) }
        }
    }
    override fun starAll(files: List<DriveFile>, folders: List<DriveFolder>, starred: Boolean) {
        star(files, starred)
        folders.filter { it.starred != starred }.forEach { star(it, starred) }
    }

    override fun setPrivate(files: List<DriveFile>, private: Boolean) {
        edit(files, EditAction.SET_PRIVATE, if (private) "1" else "0")
        if (private) say("Moved to Private space", "Undo") { setPrivate(files, false) }
    }

    override fun setPrivate(folder: DriveFolder, private: Boolean) {
        edit(folder, EditAction.SET_PRIVATE, if (private) "1" else "0")
        if (private) say("Moved to Private space")
    }

    override fun setHiddenFromTimeline(files: List<DriveFile>, hidden: Boolean) = edit(files, EditAction.SET_NO_PHOTOS, if (hidden) "1" else "0")
    override fun setHiddenFromTimeline(folder: DriveFolder, hidden: Boolean) = edit(folder, EditAction.SET_NO_PHOTOS, if (hidden) "1" else "0")

    override fun addToAlbum(files: List<DriveFile>, album: DriveAlbum) = run("Not added") {
        repository.addToAlbum(files, album.id)
        say("Added to ${album.name}", "Undo") { undo(files, EditAction.SET_ALBUMS) { it.albumIds.joinToString(",") } }
    }

    override fun removeFromAlbum(files: List<DriveFile>, album: DriveAlbum) = run("Not removed") {
        repository.removeFromAlbum(files, album.id)
        say("Removed from ${album.name}", "Undo") { undo(files, EditAction.SET_ALBUMS) { it.albumIds.joinToString(",") } }
    }

    override fun trash(files: List<DriveFile>, folder: DriveFolder?) = trashAll(files, listOfNotNull(folder))
    override fun trashAll(files: List<DriveFile>, folders: List<DriveFolder>) {
        if (files.isNotEmpty()) edit(files, EditAction.TRASH)
        folders.forEach { edit(it, EditAction.TRASH) }
        val what = (files.map { it.name } + folders.map { it.name }).singleOrNull() ?: if (folders.isEmpty()) count(files.size) else "${files.size + folders.size} items"
        say("$what moved to trash", "Undo") { restoreAll(files, folders) }
    }

    override fun restore(files: List<DriveFile>, folder: DriveFolder?) = restoreAll(files, listOfNotNull(folder))
    override fun restoreAll(files: List<DriveFile>, folders: List<DriveFolder>) {
        if (files.isNotEmpty()) edit(files, EditAction.RESTORE)
        folders.forEach { edit(it, EditAction.RESTORE) }
    }

    override fun deleteForever(files: List<DriveFile>, folders: List<DriveFolder>) = run("Not deleted") {
        val ids = (files.map { it.id } + folders.map { it.id }).toSet()
        _leaving.update { it + ids }
        try {
            // Nothing leaves Telegram until the chance to undo has passed.
            say("Deleting ${count(files.size + folders.size)} for good", "Undo") { _leaving.update { it - ids } }
            delay(10_000)
            if (_leaving.value.containsAll(ids)) {
                repository.deleteForever(chat(), files, folders)
                say("Deleted from Telegram")
            }
        } finally {
            _leaving.update { it - ids }
        }
    }

    private val _leaving = MutableStateFlow<Set<String>>(emptySet())
    /** About to be deleted for good, and out of the trash's list already. */
    val leaving: StateFlow<Set<String>> = _leaving

    override fun keepOffline(files: List<DriveFile>) = run("Download didn't start") {
        if (graph.desk.keepOffline(files, asker)) say("Saving ${count(files.size)} for offline")
    }

    override fun removeOffline(files: List<DriveFile>) = run("Not removed") { files.forEach { graph.fetcher.removeOffline(it) } }

    override fun share(files: List<DriveFile>) = run("Couldn't share") {
        say("Getting ${count(files.size)} ready to share")
        val app = getApplication<Application>()
        val uris = ArrayList(files.map { FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", graph.fetcher.fetch(it), it.name) })
        val type = files.map { it.mimeType }.distinct().singleOrNull() ?: "*/*"
        val send = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        send.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        _intents.send(Intent.createChooser(send, null))
    }

    override fun openWith(file: DriveFile) = run("Couldn't open") {
        val app = getApplication<Application>()
        val uri = FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", graph.fetcher.fetch(file), file.name)
        val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        _intents.send(Intent.createChooser(view, null))
    }

    fun saveCopy(file: DriveFile, target: Uri) = run("Copy not saved") {
        say("Saving a copy of ${file.name}")
        val source = graph.fetcher.fetch(file)
        withContext(Dispatchers.IO) {
            val out = getApplication<Application>().contentResolver.openOutputStream(target, "wt") ?: throw IllegalStateException("that place can't be written to")
            out.use { source.inputStream().use { input -> input.copyTo(it) } }
        }
        say("Copy saved")
    }

    override fun saveToPhone(files: List<DriveFile>, folder: DriveFolder?) = run("Not saved to the phone") {
        val drive = snapshot.value
        val chosen = if (folder == null) files else drive.branch(folder.id).flatMap { drive.filesIn(it) }.filter { drive.isPrivate(folder.id) || !drive.isPrivate(it) }
        if (chosen.isEmpty()) return@run say("There are no files in here")
        if (Build.VERSION.SDK_INT < 29) return@run say(PhoneShelf.TOO_OLD)
        val size = chosen.sumOf { it.sizeBytes }
        if (size > android.os.Environment.getExternalStorageDirectory().usableSpace) return@run say("This needs ${Formatters.formatBytes(size)}, more than this phone has free")
        fun place(file: DriveFile) = if (folder == null) "" else drive.path(file.folderId).dropWhile { it.id != folder.id }.joinToString("/") { it.name.replace('/', '_') }
        if (graph.desk.saveToPhone(chosen.map { it to place(it) }, asker)) say("Saving ${count(chosen.size)} to this phone, ${Formatters.formatBytes(size)}")
    }

    /** Files in the drive whose originals backup knows of on this phone. A small copy never counts. */
    val onPhone = graph.backupRecords.map { records -> records.filter { it.verified && !it.smallCopy }.mapTo(HashSet<String>()) { it.driveFileId } as Set<String> }.keep(emptySet())

    private val _removals = Channel<PendingIntent>(Channel.BUFFERED)
    /** Android's own question before photos go to the phone's own trash. */
    val removals: Flow<PendingIntent> = _removals.receiveAsFlow()

    override fun trashEverywhere(files: List<DriveFile>) {
        trash(files)
        run("Not removed from the phone") {
            if (Build.VERSION.SDK_INT < 30) return@run
            val resolver = getApplication<Application>().contentResolver
            val ids = files.mapTo(HashSet()) { it.id }
            val there = graph.backupRecords.first().filter { it.verified && !it.smallCopy && it.driveFileId in ids }.map { Uri.parse(it.localUri) }.filter { uri ->
                runCatching { resolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)?.use { it.count > 0 } }.getOrNull() == true
            }
            if (there.isNotEmpty()) _removals.send(MediaStore.createTrashRequest(resolver, there.take(500), true))
        }
    }

    override fun showInTelegram(file: DriveFile) = run("Couldn't open Telegram") {
        val link = telegramLink(chat(), file.messageId) ?: return@run say("It's still on its way to Telegram")
        _intents.send(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    }

    /** Opens the channel at its marker, the one message every drive has. */
    fun openChannel() = run("Couldn't open Telegram") {
        val anchor = status.value.anchor ?: return@run say("Telegram isn't connected yet. Try again in a moment")
        val link = telegramLink(anchor.chatId, anchor.markerMessageId) ?: telegramLink(anchor.chatId, snapshot.value.files.maxOfOrNull { it.messageId } ?: 0L)
        if (link == null) say("Your channel has no messages to open yet") else _intents.send(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
    }

    override fun markFinished(file: DriveFile) = run("Not changed") { graph.finished(file.id) }

    override fun keepEverything(on: Boolean) = run("Not changed") {
        if (!on) return@run graph.offline.release(OfflineKeeper.EVERYTHING)
        val files = snapshot.value.visibleFiles
        if (!graph.desk.keepOffline(files, asker)) return@run
        graph.offline.keep(OfflineKeeper.EVERYTHING)
        say("Keeping your whole drive on this phone")
    }

    override fun removeAllOffline() = run("Not removed") {
        offlineFolders.value.forEach { graph.offline.release(it) }
        graph.transfers.transfers.first().filter { it.type == TransferType.DOWNLOAD && it.options.saveTo == null && it.isActive }.forEach { graph.transfers.cancel(it.id) }
        snapshot.value.files.filter { it.isOffline }.forEach { graph.fetcher.removeOffline(it) }
        say("Offline copies removed. The files stay in your drive.")
    }

    override fun pause(transferId: String) = run("Couldn't pause") { graph.transfers.pause(transferId) }
    override fun resume(transferId: String) = run("Couldn't resume") { graph.transfers.resume(transferId) }
    override fun cancel(transferId: String) = run("Couldn't cancel") { graph.transfers.cancel(transferId) }
    override fun retryFailed() = run("Couldn't retry") { graph.transfers.retryFailed() }
    override fun clearFinished() = run("Couldn't clear") { graph.transfers.clearFinished() }

    /** The order the viewer swipes through. Too long for saved state in a large drive. */
    var viewing: List<String> = emptyList()

    private val _shared = MutableStateFlow<List<Uri>>(emptyList())
    /** Files another app sent over, waiting for a folder to be picked. */
    val shared: StateFlow<List<Uri>> = _shared
    fun receive(uris: List<Uri>, folderId: String? = null) {
        if (folderId != null) upload(uris, folderId) else _shared.value = uris
    }

    // App lock

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked
    private val _privateOpen = MutableStateFlow(false)
    val privateOpen: StateFlow<Boolean> = _privateOpen
    private var leftAt = 0L

    fun unlock() { _unlocked.value = true }
    fun openPrivate() { _privateOpen.value = true }

    fun onLeave() {
        leftAt = SystemClock.elapsedRealtime()
        _privateOpen.value = false
    }

    fun onReturn() {
        val limit = (preferences.value?.autoLockMinutes ?: 0) * 60_000L
        if (leftAt > 0 && SystemClock.elapsedRealtime() - leftAt >= limit) _unlocked.value = false
    }

    fun opened(file: DriveFile) = run("") { repository.markOpened(file) }
    suspend fun thumbnail(file: DriveFile): String? = runCatching { graph.fetcher.thumbnail(file) }.getOrNull()

    private suspend fun chat() = status.value.anchor?.chatId ?: throw IllegalStateException("Telegram isn't connected yet")
    private fun edit(files: List<DriveFile>, action: EditAction, payload: String = "") = run("Not changed") { repository.edit(files, action, payload) }
    private fun edit(folder: DriveFolder, action: EditAction, payload: String = "") = run("Not changed") { repository.edit(folder, action, payload) }
}
