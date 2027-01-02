package io.aravind9643.teledrive.data.model

import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import java.util.UUID

enum class FileKind {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    ARCHIVE,
    APP,
    OTHER;

    companion object {
        /** What cameras write when asked for the unprocessed picture. */
        val RAW = setOf("raw", "dng", "cr2", "cr3", "nef", "nrw", "arw", "orf", "rw2", "raf", "srw", "pef")

        fun from(name: String, mimeType: String): FileKind {
            val mime = mimeType.lowercase()
            val ext = name.substringAfterLast('.', "").lowercase()
            return when {
                mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "svg", "avif") || ext in RAW -> IMAGE
                mime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "m4v", "3gp", "wmv", "flv") -> VIDEO
                mime.startsWith("audio/") || ext in setOf("mp3", "m4a", "flac", "wav", "ogg", "opus", "aac", "wma") -> AUDIO
                mime == "application/pdf" ||
                    mime.startsWith("text/") ||
                    mime.contains("document") ||
                    mime.contains("spreadsheet") ||
                    mime.contains("presentation") ||
                    mime.contains("json") ||
                    mime.contains("xml") ||
                    ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "json", "xml", "rtf", "epub", "odt", "ods", "kt", "java", "py", "js", "ts", "html", "css", "yaml", "yml", "log") -> DOCUMENT
                mime.contains("zip") ||
                    mime.contains("tar") ||
                    mime.contains("gzip") ||
                    mime.contains("rar") ||
                    mime.contains("7z") ||
                    ext in setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz", "zst") -> ARCHIVE
                mime == "application/vnd.android.package-archive" || ext in setOf("apk", "apks", "xapk", "aab", "exe", "dmg", "deb", "rpm", "appimage") -> APP
                else -> OTHER
            }
        }
    }
}

enum class SortField {
    NAME,
    DATE,
    SIZE,
    TYPE
}

enum class SortDirection {
    ASC,
    DESC
}

enum class ViewMode {
    LIST,
    GRID
}

enum class TransferType {
    UPLOAD,
    DOWNLOAD
}

enum class TransferStatus {
    QUEUED,
    RUNNING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELLED
}

enum class EditAction {
    RENAME,
    MOVE,
    STAR,
    UNSTAR,
    TRASH,
    RESTORE,
    SET_ALBUMS,
    SET_PRIVATE,
    SET_NO_PHOTOS,
    SET_ROLE,
    /** Trash it because the file in the payload took its place. */
    REPLACE,

    /** The record exists only on this phone and still has to be posted to the channel. */
    CREATE,
}

object DriveIds {
    fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(16)
}

data class DriveFolder(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val messageId: Long = 0L,
    val starred: Boolean = false,
    val noPhotos: Boolean = false,
    val isPrivate: Boolean = false,
    val trashedAt: Long? = null,
    val addedAt: Long = System.currentTimeMillis(),
    val changedAt: Long = System.currentTimeMillis(),
    val pendingEdit: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
) {
    /** What the app itself uses this folder for. It travels with the folder, so every device knows. */
    val role: String? get() = extra[ROLE]?.let(CaptionProtocol::unescapeValue)

    companion object {
        const val ROLE = "role"
    }
}

data class DriveAlbum(
    val id: String,
    val name: String,
    val messageId: Long = 0L,
    val addedAt: Long = System.currentTimeMillis(),
    val changedAt: Long = System.currentTimeMillis(),
    val extra: Map<String, String> = emptyMap(),
)

data class DriveFilePart(
    val fileId: String,
    val partIndex: Int, // 0-based
    val messageId: Long,
    val sizeBytes: Long,
    val telegramFileId: Int = 0,
    val localPath: String? = null,
)

data class DriveFile(
    val id: String,
    val name: String,
    val folderId: String? = null,
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val partCount: Int = 1,
    val messageId: Long = 0L,
    val telegramFileId: Int = 0,
    val thumbnailFileId: Int = 0,
    val thumbnailPath: String? = null,
    val localPath: String? = null,
    val starred: Boolean = false,
    val noPhotos: Boolean = false,
    val isPrivate: Boolean = false,
    val takenAt: Long? = null,
    val trashedAt: Long? = null,
    val albumIds: List<String> = emptyList(),
    val durationSec: Int? = null,
    val replacedBy: String? = null,
    val originalSizeBytes: Long? = null,
    val adopted: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
    val changedAt: Long = System.currentTimeMillis(),
    val pendingEdit: Boolean = false,
    val isOffline: Boolean = false,
    val extra: Map<String, String> = emptyMap(),
) {
    val kind: FileKind get() = FileKind.from(name, mimeType)
    val effectiveDate: Long get() = takenAt ?: addedAt
    val isTrashed: Boolean get() = trashedAt != null
    val isMedia: Boolean get() = kind == FileKind.IMAGE || kind == FileKind.VIDEO
}

data class TransferItem(
    val id: String,
    val type: TransferType,
    val fileName: String,
    val fileId: String,
    val folderId: String? = null,
    val sourceUri: String = "",
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = 0L,
    val transferredBytes: Long = 0L,
    val totalParts: Int = 1,
    val status: TransferStatus = TransferStatus.QUEUED,
    val errorMessage: String? = null,
    val takenAt: Long? = null,
    val isPrivate: Boolean = false,
    /** The source is a copy this app made, to delete once it has been sent or called off. */
    val ownsSource: Boolean = false,
    val isBackup: Boolean = false,
    val bucketId: String = "",
    val options: TransferOptions = TransferOptions(),
    val createdAt: Long = System.currentTimeMillis(),
) {
    val progress: Float
        get() = if (totalBytes > 0L) (transferredBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    val isActive: Boolean get() = status == TransferStatus.QUEUED || status == TransferStatus.RUNNING
}

data class LocalMediaFolder(
    val bucketId: String,
    val name: String,
    val itemCount: Int,
    val coverUri: String,
)

data class DriveHealth(
    val channelTitle: String,
    val markerPinned: Boolean,
    val autoDeleteSeconds: Int,
    val twoStepEnabled: Boolean?,
    val snapshotUpdatedAt: Long?,
    val lastFullSyncAt: Long?,
    /** Only this account can see the channel. */
    val channelIsPrivate: Boolean = true,
    val missingParts: List<DriveFile> = emptyList(),
    val withoutPreview: List<DriveFile> = emptyList(),
    /** Photos this phone backed up whose file is no longer in the drive. */
    val lostBackups: Int = 0,
    val leavingTrashSoon: Int = 0,
    val accountTtlDays: Int? = null,
)
