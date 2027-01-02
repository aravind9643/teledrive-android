package io.aravind9643.teledrive.data.phone

import io.aravind9643.teledrive.data.backup.BackupShelf
import io.aravind9643.teledrive.data.backup.BackupFolders
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import io.aravind9643.teledrive.data.backup.LocalMedia
import io.aravind9643.teledrive.data.backup.MediaScanner
import io.aravind9643.teledrive.data.drive.DriveRepository
import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.local.WatchedFileEntity
import io.aravind9643.teledrive.data.local.WatchedFolderEntity
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.transfer.SourceInfo
import io.aravind9643.teledrive.data.transfer.TransferException
import io.aravind9643.teledrive.data.transfer.TransferQueue
import io.aravind9643.teledrive.data.transfer.UploadRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TreeFile(val uri: Uri, val path: List<String>, val info: SourceInfo, val modifiedAt: Long)

/** Reads a folder the person picked in Android's folder picker, with the folders inside it. */
open class TreeReader(private val context: Context) {
    private val resolver get() = context.contentResolver

    /** Lasting access, so uploads carry on after a restart. */
    open fun keepAccess(tree: Uri) = runCatching { resolver.takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION) }

    open fun name(tree: Uri): String {
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        return resolver.query(root, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "Folder"
    }

    /** Hidden and empty files stay behind. */
    open fun files(tree: Uri, subfolders: Boolean = true): List<TreeFile> {
        val found = ArrayList<TreeFile>()
        fun walk(documentId: String, path: List<String>) {
            if (path.size > MAX_DEPTH) return
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, documentId)
            val columns = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED)
            val folders = ArrayList<Pair<String, String>>()
            resolver.query(children, columns, null, null, null)?.use { row ->
                while (row.moveToNext()) {
                    val id = row.getString(0)
                    val name = row.getString(1) ?: continue
                    if (name.startsWith('.')) continue
                    val type = row.getString(2).orEmpty()
                    if (type == Document.MIME_TYPE_DIR) folders += id to name
                    else if (row.getLong(3) > 0) {
                        if (found.size >= MAX_FILES) throw TransferException("This folder has more than ${"%,d".format(MAX_FILES)} files. Pick the folders inside it one at a time.")
                        found += TreeFile(DocumentsContract.buildDocumentUriUsingTree(tree, id), path, SourceInfo(name, row.getLong(3), type.ifBlank { "application/octet-stream" }), row.getLong(4))
                    }
                }
            } ?: throw TransferException("TeleDrive can no longer read this folder. Add it again.")
            if (subfolders) folders.forEach { (id, name) -> walk(id, path + name) }
        }
        walk(DocumentsContract.getTreeDocumentId(tree), emptyList())
        return found
    }

    private companion object {
        const val MAX_DEPTH = 10
        const val MAX_FILES = 20_000
    }
}

/** Turns a folder or a gallery album on the phone into uploads. */
class PhoneUploads(
    private val trees: TreeReader,
    private val scanner: MediaScanner,
    private val repository: DriveRepository,
    private val transfers: TransferQueue,
    private val dao: DriveDao,
) {
    suspend fun folder(tree: Uri, parentId: String?): List<UploadRequest> = withContext(Dispatchers.IO) {
        trees.keepAccess(tree)
        val files = trees.files(tree)
        if (files.isEmpty()) return@withContext emptyList()
        val root = repository.ensureFolder(trees.name(tree), parentId)
        val folders = files.map { it.path }.distinct().associateWith { repository.ensurePath(it, root) }
        files.map { UploadRequest(it.uri, folders[it.path], it.info.name, info = it.info) }
    }

    class AlbumUpload(val requests: List<UploadRequest>, val alreadyThere: Int)

    /** Photos the drive already holds join the album where they are and aren't sent again. */
    suspend fun album(bucketId: String, parentId: String?): AlbumUpload = withContext(Dispatchers.IO) {
        val media = scanner.scan(setOf(bucketId))
        val name = media.firstOrNull()?.bucketName ?: return@withContext AlbumUpload(emptyList(), 0)
        val album = repository.ensureAlbum(name)
        val drive = dao.files().filter { it.trashedAt == null }.map { it.toModel() }
        val byId = drive.associateBy { it.id }
        val byContent = drive.associateBy { it.name to (it.originalSizeBytes ?: it.sizeBytes) }
        val records = dao.backupRecords().filter { it.verified }.associateBy { it.localUri }
        fun held(item: LocalMedia) = records[item.uri.toString()]?.let { byId[it.driveFileId] } ?: byContent[item.name to item.sizeBytes]
        val there = media.mapNotNull(::held)
        if (there.isNotEmpty()) repository.addToAlbum(there, album.id)
        val waiting = transfers.joinAlbum(media.map { it.uri.toString() }.toSet(), album.id)
        val missing = media.filter { held(it) == null && it.uri.toString() !in waiting }
        val folder = if (missing.isEmpty()) null else repository.ensureFolder(name, parentId)
        AlbumUpload(
            missing.map { UploadRequest(it.uri, folder, it.name, it.takenAt, bucketId = it.bucketId, options = TransferOptions(albumIds = listOf(album.id)), info = SourceInfo(it.name, it.sizeBytes, it.mimeType)) },
            there.size + waiting.size,
        )
    }
}

enum class WatchFilter(val label: String) {
    ALL("Every file"), MEDIA("Photos and videos"), DOCUMENTS("Documents");

    fun takes(info: SourceInfo): Boolean = when (this) {
        ALL -> true
        MEDIA -> FileKind.from(info.name, info.mimeType).let { it == FileKind.IMAGE || it == FileKind.VIDEO }
        DOCUMENTS -> FileKind.from(info.name, info.mimeType) == FileKind.DOCUMENT
    }
}

class WatchOptions(
    val filter: WatchFilter = WatchFilter.ALL,
    /** Where files go. Null means Backup, sorted by type. */
    val folderId: String? = null,
    val subfolders: Boolean = true,
    /** Sends what is in the folder already, not only what comes later. */
    val existing: Boolean = true,
    val inTimeline: Boolean = true,
)

/** Folders whose new files go up by themselves, each file once. */
class WatchedFolders(
    private val trees: TreeReader,
    private val dao: DriveDao,
    private val repository: () -> DriveRepository,
    private val transfers: () -> TransferQueue,
) {
    val folders = dao.observeWatched()

    suspend fun add(tree: Uri, options: WatchOptions) = withContext(Dispatchers.IO) {
        trees.keepAccess(tree)
        val name = trees.name(tree)
        if (!options.existing) dao.saveWatchedFiles(trees.files(tree, options.subfolders).map { WatchedFileEntity(it.uri.toString(), tree.toString()) })
        val target = place(name, options)
        dao.saveWatched(WatchedFolderEntity(tree.toString(), name, target, options.filter.name, subfolders = options.subfolders))
        check()
    }

    /** What was sent already stays where it went. */
    suspend fun change(folder: WatchedFolderEntity, options: WatchOptions) = withContext(Dispatchers.IO) {
        val target = place(folder.name, options)
        dao.saveWatched(folder.copy(folderId = target, filter = options.filter.name, subfolders = options.subfolders))
        check()
    }

    /** The drive folder carries whether photos show in Timeline, so the choice holds on every device. */
    private suspend fun place(name: String, options: WatchOptions): String? {
        val drive = repository()
        if (options.folderId != null) drive.setInTimeline(options.folderId, options.inTimeline)
        else for (shelf in listOf(BackupShelf.PHOTOS, BackupShelf.VIDEOS)) {
            // Shown is what new folders are anyway, so none is made just to say so.
            val there = dao.folders().any { it.trashedAt == null && it.toModel().role == BackupFolders.role(name, shelf) }
            if (there || !options.inTimeline) drive.setInTimeline(BackupFolders(drive).place(name, shelf), options.inTimeline)
        }
        return options.folderId
    }

    /** A check someone asked for also gives files that failed another go. */
    suspend fun checkNow() {
        transfers().retryWatched()
        check()
    }

    suspend fun remove(tree: String) {
        dao.deleteWatched(tree)
        dao.deleteWatchedFiles(tree)
    }

    suspend fun check() = withContext(Dispatchers.IO) { dao.watched().forEach { checkOne(it) } }

    private suspend fun checkOne(folder: WatchedFolderEntity) {
        val now = System.currentTimeMillis()
        val note = try {
            val files = trees.files(folder.treeUri.toUri(), folder.subfolders)
            val filter = WatchFilter.entries.first { it.name == folder.filter }
            val done = dao.watchedFiles(folder.treeUri).toSet()
            val transferring = dao.transfers(TransferStatus.entries.map { it.name } - TransferStatus.COMPLETED.name).associateBy { it.sourceUri }
            val fresh = files.filter { it.uri.toString() !in done && filter.takes(it.info) }
            // A file still being written would go up half finished.
            val (settled, moving) = fresh.partition { now - it.modifiedAt > 60_000 }
            val ready = settled.filter { it.uri.toString() !in transferring }
            if (ready.isNotEmpty()) {
                val home = BackupFolders(repository())
                // A folder someone chose is kept together. Otherwise each type goes to its own.
                fun shelf(file: TreeFile) = if (folder.folderId != null) null else BackupShelf.of(FileKind.from(file.info.name, file.info.mimeType))
                val roots = ready.map(::shelf).distinct().associateWith { shelf -> if (shelf == null) folder.folderId else home.place(folder.name, shelf) }
                val paths = ready.map { shelf(it) to it.path }.distinct().associateWith { (shelf, path) -> repository().ensurePath(path, roots[shelf]) }
                val targets = ready.associate { it.uri to paths[shelf(it) to it.path] }
                val held = dao.files().filter { it.trashedAt == null }.mapTo(HashSet()) { Triple(it.folderId, it.name, it.sizeBytes) }
                val (there, missing) = ready.partition { Triple(targets[it.uri], it.info.name, it.info.sizeBytes) in held }
                dao.saveWatchedFiles(there.map { WatchedFileEntity(it.uri.toString(), folder.treeUri) })
                transfers().upload(missing.map { UploadRequest(it.uri, targets[it.uri], it.info.name, info = it.info, options = TransferOptions(watched = folder.treeUri)) })
            }
            val failed = settled.count { transferring[it.uri.toString()]?.status == TransferStatus.FAILED.name }
            val skipped = files.count { !filter.takes(it.info) }
            listOfNotNull(
                "$failed couldn't upload".takeIf { failed > 0 },
                "${moving.size} changed just now".takeIf { moving.isNotEmpty() },
                "$skipped of another kind".takeIf { skipped > 0 },
            ).joinToString(", ").let { if (it.isEmpty()) "Everything is in your drive or on its way" else "Still on the phone: $it" }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: "This folder couldn't be read"
        }
        dao.saveWatched(folder.copy(checkedAt = now, note = note))
    }
}

/** What a gallery folder holds that rarely belongs among someone's own photos. */
fun isSideFolder(name: String): Boolean = SIDE.containsMatchIn(name)
private val SIDE = Regex("screenshot|screen record|whatsapp|telegram|messenger|signal|viber|instagram|snapchat|download", RegexOption.IGNORE_CASE)
