package io.aravind9643.teledrive.service

import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.TeleDriveApplication
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.util.Formatters.fold
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Point
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap

/**
 * The drive in Android's own file picker, to read from. It stays shut while app lock is on, and
 * Private space and the trash are never in it.
 */
class DriveDocumentsProvider : DocumentsProvider() {
    private val graph get() = (context!!.applicationContext as TeleDriveApplication).graph

    override fun onCreate() = true

    private fun drive(): DriveSnapshot = runBlocking {
        withTimeoutOrNull(10_000) { graph.repository.snapshot.first { it.loaded } } ?: throw FileNotFoundException("The drive isn't open yet.")
    }

    private fun isLocked() = runBlocking { graph.lock.enabled.value || !graph.preferences.current().showInPicker }

    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(projection ?: ROOT_COLUMNS).apply {
        if (isLocked()) return@apply
        newRow().add(Root.COLUMN_ROOT_ID, ROOT).add(Root.COLUMN_DOCUMENT_ID, ROOT).add(Root.COLUMN_TITLE, context!!.getString(R.string.app_name))
            .add(Root.COLUMN_ICON, R.mipmap.ic_launcher).add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_SEARCH or Root.FLAG_SUPPORTS_RECENTS).add(Root.COLUMN_MIME_TYPES, "*/*")
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val cursor = MatrixCursor(projection ?: COLUMNS)
        if (documentId == ROOT) {
            cursor.newRow().add(Document.COLUMN_DOCUMENT_ID, ROOT).add(Document.COLUMN_DISPLAY_NAME, "TeleDrive").add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR).add(Document.COLUMN_FLAGS, 0)
            return cursor
        }
        val drive = drive()
        if (documentId.startsWith(FOLDER)) cursor.add(drive.visibleFolders.firstOrNull { it.id == documentId.removePrefix(FOLDER) } ?: throw FileNotFoundException())
        else cursor.add(file(drive, documentId))
        return cursor
    }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor {
        val cursor = MatrixCursor(projection ?: COLUMNS)
        if (isLocked()) return cursor
        val drive = drive()
        val id = if (parentDocumentId == ROOT) null else parentDocumentId.removePrefix(FOLDER)
        if (id != null && drive.visibleFolders.none { it.id == id }) return cursor
        val shown = drive.visibleFiles.mapTo(HashSet()) { it.id }
        drive.foldersIn(id).filter { !it.isPrivate }.forEach { cursor.add(it) }
        drive.filesIn(id).filter { it.id in shown }.forEach { cursor.add(it) }
        return cursor
    }

    override fun queryRecentDocuments(rootId: String, projection: Array<out String>?): Cursor = MatrixCursor(projection ?: COLUMNS).also { cursor ->
        if (!isLocked()) drive().visibleFiles.sortedByDescending { it.addedAt }.take(60).forEach { cursor.add(it) }
    }

    override fun querySearchDocuments(rootId: String, query: String, projection: Array<out String>?): Cursor = MatrixCursor(projection ?: COLUMNS).also { cursor ->
        if (!isLocked()) drive().visibleFiles.filter { query.fold() in it.name.fold() }.take(200).forEach { cursor.add(it) }
    }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        if (mode != "r") throw UnsupportedOperationException("This drive is read-only here.")
        val file = file(drive(), documentId)
        graph.telegram.start()
        return try {
            runBlocking { withTimeoutOrNull(30_000) { graph.fetcher.descriptor(file) } } ?: throw FileNotFoundException("Telegram can't be reached.")
        } catch (e: FileNotFoundException) {
            throw e
        } catch (e: Exception) {
            throw FileNotFoundException(e.message)
        }
    }

    override fun openDocumentThumbnail(documentId: String, sizeHint: Point?, signal: CancellationSignal?): AssetFileDescriptor {
        val file = file(drive(), documentId)
        graph.telegram.start()
        val path = runBlocking { withTimeoutOrNull(10_000) { runCatching { graph.fetcher.thumbnail(file) }.getOrNull() } } ?: throw FileNotFoundException()
        return AssetFileDescriptor(ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    private fun file(drive: DriveSnapshot, documentId: String): DriveFile {
        val id = documentId.removePrefix(FILE)
        // A file the person just handed to another app opens whatever the lock says.
        if (id in lent) drive.file(id)?.let { return it }
        if (isLocked()) throw FileNotFoundException("TeleDrive is locked.")
        return drive.visibleFiles.firstOrNull { it.id == id } ?: throw FileNotFoundException()
    }

    private fun MatrixCursor.add(folder: DriveFolder) {
        newRow().add(Document.COLUMN_DOCUMENT_ID, FOLDER + folder.id).add(Document.COLUMN_DISPLAY_NAME, folder.name)
            .add(Document.COLUMN_MIME_TYPE, Document.MIME_TYPE_DIR).add(Document.COLUMN_LAST_MODIFIED, folder.changedAt).add(Document.COLUMN_FLAGS, 0)
    }

    private fun MatrixCursor.add(file: DriveFile) {
        newRow().add(Document.COLUMN_DOCUMENT_ID, FILE + file.id).add(Document.COLUMN_DISPLAY_NAME, file.name).add(Document.COLUMN_MIME_TYPE, file.mimeType)
            .add(Document.COLUMN_SIZE, file.sizeBytes).add(Document.COLUMN_LAST_MODIFIED, file.effectiveDate)
            .add(Document.COLUMN_FLAGS, if (file.isMedia) Document.FLAG_SUPPORTS_THUMBNAIL else 0)
    }

    companion object {
        private const val ROOT = "root"
        private const val FOLDER = "d:"
        private const val FILE = "f:"
        private val lent: MutableSet<String> = ConcurrentHashMap.newKeySet()
        private val COLUMNS = arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS)
        private val ROOT_COLUMNS = arrayOf(Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE, Root.COLUMN_ICON, Root.COLUMN_FLAGS, Root.COLUMN_MIME_TYPES)

        private fun authority(context: Context) = "${context.packageName}.documents"

        /** An address another app can stream [file] from, once it's given leave to read it. */
        fun lend(context: Context, file: DriveFile): Uri {
            lent += file.id
            return DocumentsContract.buildDocumentUri(authority(context), FILE + file.id)
        }

        fun rootsChanged(context: Context) = context.contentResolver.notifyChange(DocumentsContract.buildRootsUri(authority(context)), null)
    }
}
