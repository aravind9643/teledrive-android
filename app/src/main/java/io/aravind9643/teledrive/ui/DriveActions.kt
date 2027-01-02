package io.aravind9643.teledrive.ui

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.SortDirection
import io.aravind9643.teledrive.data.model.SortField
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.repository.TelegramChat
import android.net.Uri

/** What screens can ask for. Screens draw state and call this, and never touch the data layer. */
interface DriveActions {
    fun refresh(full: Boolean = false) = Unit
    fun setView(mode: ViewMode) = Unit
    fun setSort(field: SortField, direction: SortDirection) = Unit

    fun upload(uris: List<Uri>, folderId: String? = null) = Unit
    fun createFolder(name: String, parentId: String?) = Unit
    fun createAlbum(name: String, files: List<DriveFile> = emptyList()) = Unit
    fun deleteAlbum(album: DriveAlbum) = Unit

    fun rename(file: DriveFile, name: String) = Unit
    fun rename(folder: DriveFolder, name: String) = Unit
    fun star(files: List<DriveFile>, starred: Boolean) = Unit
    fun star(folder: DriveFolder, starred: Boolean) = Unit
    fun move(files: List<DriveFile>, folder: DriveFolder?, targetId: String?) = Unit
    /** The same for files and folders picked together. */
    fun moveAll(files: List<DriveFile>, folders: List<DriveFolder>, targetId: String?) = Unit
    fun trashAll(files: List<DriveFile>, folders: List<DriveFolder>) = Unit
    fun restoreAll(files: List<DriveFile>, folders: List<DriveFolder>) = Unit
    fun starAll(files: List<DriveFile>, folders: List<DriveFolder>, starred: Boolean) = Unit
    fun setPrivate(files: List<DriveFile>, private: Boolean) = Unit
    fun setPrivate(folder: DriveFolder, private: Boolean) = Unit
    fun setHiddenFromTimeline(files: List<DriveFile>, hidden: Boolean) = Unit
    fun setHiddenFromTimeline(folder: DriveFolder, hidden: Boolean) = Unit
    fun addToAlbum(files: List<DriveFile>, album: DriveAlbum) = Unit
    fun removeFromAlbum(files: List<DriveFile>, album: DriveAlbum) = Unit

    fun trash(files: List<DriveFile>, folder: DriveFolder? = null) = Unit
    fun restore(files: List<DriveFile>, folder: DriveFolder? = null) = Unit
    fun deleteForever(files: List<DriveFile>, folders: List<DriveFolder> = emptyList()) = Unit

    fun keepOffline(files: List<DriveFile>) = Unit
    fun removeOffline(files: List<DriveFile>) = Unit
    fun share(files: List<DriveFile>) = Unit
    fun openWith(file: DriveFile) = Unit

    /** Saves files, or a folder as it is, where other apps on the phone find them. */
    fun saveToPhone(files: List<DriveFile>, folder: DriveFolder? = null) = Unit
    /** Trash in the drive, and off the phone as well once Android has asked. */
    fun trashEverywhere(files: List<DriveFile>) = Unit
    fun showInTelegram(file: DriveFile) = Unit
    fun markFinished(file: DriveFile) = Unit
    fun keepEverything(on: Boolean) = Unit
    fun removeAllOffline() = Unit

    fun pause(transferId: String) = Unit
    fun resume(transferId: String) = Unit
    fun cancel(transferId: String) = Unit
    fun retryFailed() = Unit
    fun clearFinished() = Unit

    fun uploadFolder(tree: Uri, folderId: String?) = Unit
    fun uploadAlbum(bucketId: String, folderId: String?) = Unit
    fun setHeldOffline(folder: DriveFolder, held: Boolean) = Unit
    fun renameAlbum(album: DriveAlbum, name: String) = Unit
    fun restorePrevious(file: DriveFile, previous: DriveFile) = Unit
    fun playElsewhere(file: DriveFile) = Unit
    fun send(files: List<DriveFile>, chat: TelegramChat) = Unit
    fun setTimelineTile(size: Int) = Unit
    fun setTimelineOrder(newestFirst: Boolean) = Unit
    fun pauseAll() = Unit
    fun resumeAll() = Unit
    fun sendNow(transferId: String) = Unit

    object None : DriveActions
}
