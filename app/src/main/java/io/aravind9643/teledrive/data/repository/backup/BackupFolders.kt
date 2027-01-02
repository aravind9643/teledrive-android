package io.aravind9643.teledrive.data.repository.backup

import io.aravind9643.teledrive.data.local.phone.isSideFolder
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
/** The folders inside the backup home, one for each type of file. */
enum class BackupShelf(val label: String, val role: String, val holds: String) {
    PHOTOS("Photos", "backup/photos", "Photos"),
    VIDEOS("Videos", "backup/videos", "Videos"),
    AUDIO("Audio", "backup/audio", "Music and recordings"),
    DOCUMENTS("Documents", "backup/documents", "Documents"),
    OTHER("Other files", "backup/other", "Archives, apps and everything else");

    companion object {
        fun of(kind: FileKind): BackupShelf = when (kind) {
            FileKind.IMAGE -> PHOTOS
            FileKind.VIDEO -> VIDEOS
            FileKind.AUDIO -> AUDIO
            FileKind.DOCUMENT -> DOCUMENTS
            FileKind.ARCHIVE, FileKind.APP, FileKind.OTHER -> OTHER
        }
    }
}

/**
 * Where everything that uploads by itself goes: one home, a folder for each type of file, and inside
 * those the phone's own folder names. Each folder carries its role, so it may be renamed or moved
 * and is still found.
 */
class BackupFolders(private val repository: DriveRepository) {
    /** The folder someone chose, as long as it's there and not in the trash. Otherwise the usual place. */
    suspend fun place(source: String, shelf: BackupShelf, chosen: String?): String =
        chosen?.takeIf { repository.isUsable(it) } ?: place(source, shelf)

    /** The folder for what comes from [source] on the phone, made if it isn't there. */
    suspend fun place(source: String, shelf: BackupShelf): String {
        val home = repository.ensureRole(HOME, NAME, null, formerly = OLD_NAME)
        val kind = repository.ensureRole(shelf.role, shelf.label, home)
        val pictures = shelf == BackupShelf.PHOTOS || shelf == BackupShelf.VIDEOS
        return repository.ensureRole(role(source, shelf), source, kind, noPhotos = pictures && isSideFolder(source))
    }

    companion object {
        const val HOME = "backup"
        const val NAME = "Backup"
        private const val OLD_NAME = "Phone backup"

        fun role(source: String, shelf: BackupShelf) = "${shelf.role}/$source"

        /** What a backup folder is for, in words for the person looking at it. */
        fun about(folder: DriveFolder): String? {
            if (folder.role == HOME) return "Copies from your phone, sorted by type. You can rename or move this folder."
            val shelf = BackupShelf.entries.firstOrNull { it.role == folder.role } ?: return null
            return "${shelf.holds} from your phone, in folders named as they are there."
        }
    }
}
