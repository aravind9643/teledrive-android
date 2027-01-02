package io.aravind9643.teledrive.data.local

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFilePart
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.json.Json

internal val roomJson = Json { ignoreUnknownKeys = true }

private fun decodeExtra(raw: String): Map<String, String> =
    if (raw == "{}") emptyMap()
    else runCatching { roomJson.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())

@Entity(
    tableName = "folders",
    indices = [Index("parentId"), Index("messageId"), Index("trashedAt"), Index("isPrivate")],
)
data class DriveFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val messageId: Long = 0L,
    val starred: Boolean = false,
    val noPhotos: Boolean = false,
    val isPrivate: Boolean = false,
    val trashedAt: Long? = null,
    val addedAt: Long = 0L,
    val changedAt: Long = 0L,
    val pendingEdit: Boolean = false,
    val extraJson: String = "{}",
) {
    fun toModel(): DriveFolder = DriveFolder(
        id = id,
        name = name,
        parentId = parentId,
        messageId = messageId,
        starred = starred,
        noPhotos = noPhotos,
        isPrivate = isPrivate,
        trashedAt = trashedAt,
        addedAt = addedAt,
        changedAt = changedAt,
        pendingEdit = pendingEdit,
        extra = decodeExtra(extraJson),
    )

    companion object {
        fun fromModel(m: DriveFolder): DriveFolderEntity = DriveFolderEntity(
            id = m.id,
            name = m.name,
            parentId = m.parentId,
            messageId = m.messageId,
            starred = m.starred,
            noPhotos = m.noPhotos,
            isPrivate = m.isPrivate,
            trashedAt = m.trashedAt,
            addedAt = m.addedAt,
            changedAt = m.changedAt,
            pendingEdit = m.pendingEdit,
            extraJson = roomJson.encodeToString(m.extra),
        )
    }
}

@Entity(tableName = "albums", indices = [Index("messageId")])
data class DriveAlbumEntity(
    @PrimaryKey val id: String,
    val name: String,
    val messageId: Long = 0L,
    val addedAt: Long = 0L,
    val changedAt: Long = 0L,
    val extraJson: String = "{}",
) {
    fun toModel(): DriveAlbum = DriveAlbum(
        id = id,
        name = name,
        messageId = messageId,
        addedAt = addedAt,
        changedAt = changedAt,
        extra = decodeExtra(extraJson),
    )

    companion object {
        fun fromModel(m: DriveAlbum): DriveAlbumEntity = DriveAlbumEntity(
            id = m.id,
            name = m.name,
            messageId = m.messageId,
            addedAt = m.addedAt,
            changedAt = m.changedAt,
            extraJson = roomJson.encodeToString(m.extra),
        )
    }
}

@Entity(
    tableName = "files",
    indices = [
        Index("folderId"),
        Index("messageId"),
        Index("trashedAt"),
        Index("starred"),
        Index("isPrivate"),
        Index("addedAt"),
        Index("takenAt"),
    ],
)
data class DriveFileEntity(
    @PrimaryKey val id: String,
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
    val albumIdsJson: String = "[]",
    val durationSec: Int? = null,
    val replacedBy: String? = null,
    val originalSizeBytes: Long? = null,
    val adopted: Boolean = false,
    val addedAt: Long = 0L,
    val changedAt: Long = 0L,
    val pendingEdit: Boolean = false,
    val isOffline: Boolean = false,
    val extraJson: String = "{}",
) {
    fun toModel(): DriveFile = DriveFile(
        id = id,
        name = name,
        folderId = folderId,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        partCount = partCount,
        messageId = messageId,
        telegramFileId = telegramFileId,
        thumbnailFileId = thumbnailFileId,
        thumbnailPath = thumbnailPath,
        localPath = localPath,
        starred = starred,
        noPhotos = noPhotos,
        isPrivate = isPrivate,
        takenAt = takenAt,
        trashedAt = trashedAt,
        albumIds = if (albumIdsJson == "[]") emptyList() else runCatching { roomJson.decodeFromString<List<String>>(albumIdsJson) }.getOrDefault(emptyList()),
        durationSec = durationSec,
        replacedBy = replacedBy,
        originalSizeBytes = originalSizeBytes,
        adopted = adopted,
        addedAt = addedAt,
        changedAt = changedAt,
        pendingEdit = pendingEdit,
        isOffline = isOffline,
        extra = decodeExtra(extraJson),
    )

    companion object {
        fun fromModel(m: DriveFile): DriveFileEntity = DriveFileEntity(
            id = m.id,
            name = m.name,
            folderId = m.folderId,
            mimeType = m.mimeType,
            sizeBytes = m.sizeBytes,
            partCount = m.partCount,
            messageId = m.messageId,
            telegramFileId = m.telegramFileId,
            thumbnailFileId = m.thumbnailFileId,
            thumbnailPath = m.thumbnailPath,
            localPath = m.localPath,
            starred = m.starred,
            noPhotos = m.noPhotos,
            isPrivate = m.isPrivate,
            takenAt = m.takenAt,
            trashedAt = m.trashedAt,
            albumIdsJson = roomJson.encodeToString(m.albumIds),
            durationSec = m.durationSec,
            replacedBy = m.replacedBy,
            originalSizeBytes = m.originalSizeBytes,
            adopted = m.adopted,
            addedAt = m.addedAt,
            changedAt = m.changedAt,
            pendingEdit = m.pendingEdit,
            isOffline = m.isOffline,
            extraJson = roomJson.encodeToString(m.extra),
        )
    }
}

@Entity(tableName = "file_parts", primaryKeys = ["fileId", "partIndex"])
data class DriveFilePartEntity(
    val fileId: String,
    val partIndex: Int,
    val messageId: Long,
    val sizeBytes: Long,
    val telegramFileId: Int = 0,
    val localPath: String? = null,
) {
    fun toModel(): DriveFilePart = DriveFilePart(
        fileId = fileId,
        partIndex = partIndex,
        messageId = messageId,
        sizeBytes = sizeBytes,
        telegramFileId = telegramFileId,
        localPath = localPath,
    )

    companion object {
        fun fromModel(m: DriveFilePart): DriveFilePartEntity = DriveFilePartEntity(
            fileId = m.fileId,
            partIndex = m.partIndex,
            messageId = m.messageId,
            sizeBytes = m.sizeBytes,
            telegramFileId = m.telegramFileId,
            localPath = m.localPath,
        )
    }
}

@Entity(tableName = "pending_edits")
data class PendingEditEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val targetType: String, // "file" or "folder"
    val targetId: String,
    val targetName: String,
    val action: String, // EditAction name
    val payload: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "transfers")
data class TransferEntity(
    @PrimaryKey val id: String,
    val type: String,
    val fileName: String,
    val fileId: String,
    val folderId: String?,
    val sourceUri: String,
    val mimeType: String,
    val totalBytes: Long,
    val transferredBytes: Long,
    val totalParts: Int,
    val status: String,
    val errorMessage: String?,
    val takenAt: Long?,
    val isPrivate: Boolean,
    val ownsSource: Boolean,
    val isBackup: Boolean,
    val bucketId: String,
    val createdAt: Long,
    /** [TransferOptions] as JSON, so a new option needs no new column. */
    @ColumnInfo(defaultValue = "{}") val options: String = "{}",
) {
    fun toModel() = TransferItem(
        id = id,
        type = runCatching { TransferType.valueOf(type) }.getOrDefault(TransferType.UPLOAD),
        fileName = fileName,
        fileId = fileId,
        folderId = folderId,
        sourceUri = sourceUri,
        mimeType = mimeType,
        totalBytes = totalBytes,
        transferredBytes = transferredBytes,
        totalParts = totalParts,
        status = runCatching { TransferStatus.valueOf(status) }.getOrDefault(TransferStatus.FAILED),
        errorMessage = errorMessage,
        takenAt = takenAt,
        isPrivate = isPrivate,
        ownsSource = ownsSource,
        isBackup = isBackup,
        bucketId = bucketId,
        options = runCatching { OPTIONS.decodeFromString<TransferOptions>(options) }.getOrDefault(TransferOptions()),
        createdAt = createdAt,
    )

    companion object {
        fun fromModel(m: TransferItem) = TransferEntity(
            id = m.id,
            type = m.type.name,
            fileName = m.fileName,
            fileId = m.fileId,
            folderId = m.folderId,
            sourceUri = m.sourceUri,
            mimeType = m.mimeType,
            totalBytes = m.totalBytes,
            transferredBytes = m.transferredBytes,
            totalParts = m.totalParts,
            status = m.status.name,
            errorMessage = m.errorMessage,
            takenAt = m.takenAt,
            isPrivate = m.isPrivate,
            ownsSource = m.ownsSource,
            isBackup = m.isBackup,
            bucketId = m.bucketId,
            createdAt = m.createdAt,
            options = OPTIONS.encodeToString(m.options),
        )
    }
}

private val OPTIONS = Json { ignoreUnknownKeys = true }

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val localUri: String,
    val mediaStoreId: Long,
    val displayName: String,
    val sizeBytes: Long,
    val dateTaken: Long,
    val bucketId: String,
    val driveFileId: String,
    val backedUpAt: Long = System.currentTimeMillis(),
    /**
     * True only once Telegram confirmed the upload. Early versions wrote a record as soon as
     * a photo was queued, so migrated rows start out false and are checked against the drive.
     */
    @ColumnInfo(defaultValue = "0") val verified: Boolean = false,
    /** Only a small copy is in the drive so far. The original still has to follow. */
    @ColumnInfo(defaultValue = "0") val smallCopy: Boolean = false,
)

@Entity(tableName = "recent_opens")
data class RecentOpenEntity(
    @PrimaryKey val fileId: String,
    val openedAt: Long = System.currentTimeMillis(),
)

/** A folder on the phone whose new files go up by themselves. */
@Entity(tableName = "watched_folders")
data class WatchedFolderEntity(
    @PrimaryKey val treeUri: String,
    val name: String,
    /** Where its files go. Null means Backup, sorted by type. */
    val folderId: String?,
    /** A [io.aravind9643.teledrive.data.local.phone.WatchFilter] name. */
    val filter: String,
    val checkedAt: Long = 0L,
    /** What the last check left behind, in words. */
    val note: String = "",
    /** Takes in the folders inside it too. */
    @ColumnInfo(defaultValue = "1") val subfolders: Boolean = true,
)

@Entity(tableName = "watched_files")
data class WatchedFileEntity(@PrimaryKey val uri: String, val treeUri: String)

/** Folders kept on the phone, new files included. */
@Entity(tableName = "offline_folders")
data class OfflineFolderEntity(@PrimaryKey val folderId: String)

/** The words inside a document, for search. Empty when it holds none. */
@Entity(tableName = "contents")
data class ContentEntity(@PrimaryKey val fileId: String, val text: String)

@Entity(tableName = "play_positions")
data class PlayPositionEntity(
    @PrimaryKey val fileId: String,
    val positionMs: Long,
    val lengthMs: Long,
    val playedAt: Long = System.currentTimeMillis(),
)

/** One zip of a Google Photos export. */
@Entity(tableName = "import_parts")
data class ImportPartEntity(
    @PrimaryKey val uri: String,
    val name: String,
    val sizeBytes: Long,
    /** WAITING, DONE or FAILED. */
    val state: String = "WAITING",
    val message: String? = null,
    val addedAt: Long = System.currentTimeMillis(),
)

/** A photo the import has dealt with, known by its size and checksum. */
@Entity(tableName = "import_items")
data class ImportItemEntity(@PrimaryKey val key: String, val fileId: String)
