package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
/**
 * The whole index at one moment, with what a folder's state means for the things inside it
 * worked out once: a private or trashed folder hides everything beneath it.
 */
class DriveSnapshot(
    val folders: List<DriveFolder> = emptyList(),
    val files: List<DriveFile> = emptyList(),
    val albums: List<DriveAlbum> = emptyList(),
    val loaded: Boolean = false,
) {
    private val folderById = folders.associateBy { it.id }
    private val scopeById = HashMap<String, Scope>()

    private class Scope(val private: Boolean, val trashed: Boolean, val noPhotos: Boolean)

    private fun scope(folderId: String?): Scope {
        if (folderId == null) return ROOT
        scopeById[folderId]?.let { return it }
        // Two devices moving folders at once can make a loop, so remember where we've been.
        var private = false
        var trashed = false
        var noPhotos = false
        val seen = HashSet<String>()
        var folder = folderById[folderId]
        while (folder != null && seen.add(folder.id)) {
            private = private || folder.isPrivate
            trashed = trashed || folder.trashedAt != null
            noPhotos = noPhotos || folder.noPhotos
            folder = folder.parentId?.let(folderById::get)
        }
        return Scope(private, trashed, noPhotos).also { scopeById[folderId] = it }
    }

    val visibleFiles = files.filter { it.trashedAt == null && !it.isPrivate && scope(it.folderId).let { s -> !s.trashed && !s.private } }
    val visibleFolders = folders.filter { it.trashedAt == null && !it.isPrivate && scope(it.parentId).let { s -> !s.trashed && !s.private } }

    /** Photos and videos for the timeline, newest first. */
    val timeline = visibleFiles
        .filter { it.isMedia && !it.noPhotos && it.replacedBy == null && !scope(it.folderId).noPhotos }
        .sortedByDescending { it.effectiveDate }

    /** Photos and videos kept out of the timeline by their own setting or their folder's. */
    val hiddenMedia = visibleFiles.filter { it.isMedia && (it.noPhotos || scope(it.folderId).noPhotos) }.sortedByDescending { it.effectiveDate }

    val starredFiles = visibleFiles.filter { it.starred }
    val offlineFiles = visibleFiles.filter { it.isOffline }

    /** What the person put in the trash themselves. A trashed folder's contents go along with it. */
    val trashedFiles = files.filter { it.trashedAt != null && !scope(it.folderId).trashed }.sortedByDescending { it.trashedAt }
    val trashedFolders = folders.filter { it.trashedAt != null && !scope(it.parentId).trashed }.sortedByDescending { it.trashedAt }

    val privateFiles = files.filter { it.trashedAt == null && it.isPrivate && scope(it.folderId).let { s -> !s.trashed && !s.private } }
    val privateFolders = folders.filter { it.trashedAt == null && it.isPrivate && scope(it.parentId).let { s -> !s.trashed && !s.private } }

    fun folder(id: String?): DriveFolder? = id?.let(folderById::get)
    /** The file that [file] took the place of, while the trash still has it. */
    fun previousVersion(file: DriveFile): DriveFile? = files.filter { it.replacedBy == file.id && it.trashedAt != null }.maxByOrNull { it.trashedAt ?: 0L }

    /** Files that came into the channel from other chats and haven't been given a place yet. */
    val forwarded = visibleFiles.filter { it.adopted && it.folderId == null }

    fun file(id: String): DriveFile? = files.firstOrNull { it.id == id }
    fun isPrivate(folderId: String?): Boolean = scope(folderId).private
    fun isPrivate(file: DriveFile): Boolean = file.isPrivate || isPrivate(file.folderId)

    /** A file whose folder no longer exists shows at the top rather than nowhere. */
    fun filesIn(folderId: String?): List<DriveFile> = files.filter {
        it.trashedAt == null && if (folderId == null) !it.isPrivate && folderById[it.folderId] == null else it.folderId == folderId
    }

    fun foldersIn(folderId: String?): List<DriveFolder> = folders.filter {
        it.trashedAt == null && if (folderId == null) !it.isPrivate && folderById[it.parentId] == null else it.parentId == folderId
    }

    fun path(folderId: String?): List<DriveFolder> {
        val seen = HashSet<String>()
        return generateSequence(folder(folderId)) { folder(it.parentId) }.takeWhile { seen.add(it.id) }.toList().asReversed()
    }

    /** The folder itself and every folder below it. */
    fun branch(folderId: String): Set<String> {
        val children = folders.groupBy { it.parentId }
        val found = LinkedHashSet<String>()
        val queue = ArrayDeque(listOf(folderId))
        while (queue.isNotEmpty()) {
            val id = queue.removeFirst()
            if (found.add(id)) children[id]?.forEach { queue.add(it.id) }
        }
        return found
    }

    private companion object {
        val ROOT = Scope(private = false, trashed = false, noPhotos = false)
    }
}
