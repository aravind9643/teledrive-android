package io.aravind9643.teledrive.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface DriveDao {
    // Folders
    @Query("SELECT * FROM folders ORDER BY name COLLATE NOCASE")
    fun observeFolders(): Flow<List<DriveFolderEntity>>

    @Query("SELECT * FROM folders")
    suspend fun folders(): List<DriveFolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun folder(id: String): DriveFolderEntity?

    @Upsert
    suspend fun saveFolders(folders: List<DriveFolderEntity>)

    @Query("DELETE FROM folders WHERE id IN (:ids)")
    suspend fun deleteFolders(ids: List<String>)

    // Albums
    @Query("SELECT * FROM albums ORDER BY name COLLATE NOCASE")
    fun observeAlbums(): Flow<List<DriveAlbumEntity>>

    @Query("SELECT * FROM albums")
    suspend fun albums(): List<DriveAlbumEntity>

    @Query("SELECT * FROM albums WHERE id = :id")
    suspend fun album(id: String): DriveAlbumEntity?

    @Upsert
    suspend fun saveAlbums(albums: List<DriveAlbumEntity>)

    @Query("DELETE FROM albums WHERE id IN (:ids)")
    suspend fun deleteAlbums(ids: List<String>)

    // Files
    @Query("SELECT * FROM files ORDER BY addedAt DESC")
    fun observeFiles(): Flow<List<DriveFileEntity>>

    @Query("SELECT * FROM files")
    suspend fun files(): List<DriveFileEntity>

    @Query("SELECT * FROM files WHERE id = :id")
    suspend fun file(id: String): DriveFileEntity?

    @Query("SELECT * FROM files WHERE id IN (:ids)")
    suspend fun files(ids: List<String>): List<DriveFileEntity>

    @Upsert
    suspend fun saveFiles(files: List<DriveFileEntity>)

    @Query("DELETE FROM files WHERE id IN (:ids)")
    suspend fun deleteFiles(ids: List<String>)

    @Query("UPDATE files SET thumbnailPath = :path WHERE id = :id")
    suspend fun setThumbnail(id: String, path: String)

    @Query("UPDATE files SET localPath = :path, isOffline = :offline WHERE id = :id")
    suspend fun setOffline(id: String, path: String?, offline: Boolean)

    // Parts
    @Query("SELECT * FROM file_parts WHERE fileId = :fileId ORDER BY partIndex")
    suspend fun parts(fileId: String): List<DriveFilePartEntity>

    @Query("SELECT * FROM file_parts")
    suspend fun parts(): List<DriveFilePartEntity>

    @Upsert
    suspend fun saveParts(parts: List<DriveFilePartEntity>)

    @Query("DELETE FROM file_parts WHERE fileId IN (:fileIds)")
    suspend fun deleteParts(fileIds: List<String>)

    @Query("DELETE FROM file_parts WHERE messageId IN (:messageIds)")
    suspend fun deletePartsByMessage(messageIds: List<Long>)

    @Query("SELECT COUNT(*) FROM file_parts")
    suspend fun countMessagesOfFiles(): Int

    @Query("SELECT id FROM files WHERE messageId IN (:messageIds)")
    suspend fun fileIdsByMessage(messageIds: List<Long>): List<String>

    @Query("SELECT id FROM folders WHERE messageId IN (:messageIds)")
    suspend fun folderIdsByMessage(messageIds: List<Long>): List<String>

    @Query("SELECT id FROM albums WHERE messageId IN (:messageIds)")
    suspend fun albumIdsByMessage(messageIds: List<Long>): List<String>

    // Changes waiting to reach Telegram
    @Query("SELECT * FROM pending_edits ORDER BY id")
    fun observePendingEdits(): Flow<List<PendingEditEntity>>

    @Query("SELECT * FROM pending_edits ORDER BY id")
    suspend fun pendingEdits(): List<PendingEditEntity>

    @Insert
    suspend fun addPendingEdits(edits: List<PendingEditEntity>)

    @Query("DELETE FROM pending_edits WHERE id IN (:ids)")
    suspend fun deletePendingEdits(ids: List<Long>)

    @Query("DELETE FROM pending_edits WHERE targetId IN (:targetIds)")
    suspend fun deletePendingEditsFor(targetIds: List<String>)

    // Transfers
    @Query("SELECT * FROM transfers ORDER BY createdAt DESC")
    fun observeTransfers(): Flow<List<TransferEntity>>

    @Query("SELECT * FROM transfers WHERE status IN (:statuses) ORDER BY createdAt")
    suspend fun transfers(statuses: List<String>): List<TransferEntity>

    @Query("SELECT * FROM transfers WHERE id = :id")
    suspend fun transfer(id: String): TransferEntity?

    @Upsert
    suspend fun saveTransfers(transfers: List<TransferEntity>)

    @Query("UPDATE transfers SET status = :status, errorMessage = :error WHERE id = :id")
    suspend fun setTransferStatus(id: String, status: String, error: String?)

    /** Returns 0 when it was paused or cancelled in the meantime. */
    @Query("UPDATE transfers SET status = 'RUNNING', errorMessage = NULL WHERE id = :id AND status = 'QUEUED'")
    suspend fun claimTransfer(id: String): Int

    @Query("UPDATE transfers SET totalBytes = :bytes, totalParts = :parts WHERE id = :id")
    suspend fun setTransferSize(id: String, bytes: Long, parts: Int)

    @Query("UPDATE transfers SET transferredBytes = :bytes WHERE id = :id AND status = 'RUNNING'")
    suspend fun setTransferProgress(id: String, bytes: Long)

    @Query("DELETE FROM transfers WHERE status = 'COMPLETED' OR (status = 'CANCELLED' AND isBackup = 0)")
    suspend fun clearFinishedTransfers()

    // Photo backup
    @Query("SELECT * FROM backup_records")
    fun observeBackupRecords(): Flow<List<BackupRecordEntity>>

    @Query("SELECT * FROM backup_records")
    suspend fun backupRecords(): List<BackupRecordEntity>

    @Upsert
    suspend fun saveBackupRecords(records: List<BackupRecordEntity>)

    @Query("DELETE FROM backup_records WHERE localUri IN (:uris)")
    suspend fun deleteBackupRecords(uris: List<String>)

    // Recently opened
    @Upsert
    suspend fun markOpened(entry: RecentOpenEntity)

    @Query("SELECT fileId FROM recent_opens ORDER BY openedAt DESC LIMIT 30")
    fun observeRecentIds(): Flow<List<String>>

    // Watched folders
    @Query("SELECT * FROM watched_folders ORDER BY name")
    fun observeWatched(): Flow<List<WatchedFolderEntity>>

    @Query("SELECT * FROM watched_folders")
    suspend fun watched(): List<WatchedFolderEntity>

    @Upsert
    suspend fun saveWatched(folder: WatchedFolderEntity)

    @Query("DELETE FROM watched_folders WHERE treeUri = :tree")
    suspend fun deleteWatched(tree: String)

    @Query("DELETE FROM watched_files WHERE treeUri = :tree")
    suspend fun deleteWatchedFiles(tree: String)

    @Query("SELECT uri FROM watched_files WHERE treeUri = :tree")
    suspend fun watchedFiles(tree: String): List<String>

    @Upsert
    suspend fun saveWatchedFiles(files: List<WatchedFileEntity>)

    // Folders kept offline
    @Query("SELECT folderId FROM offline_folders")
    fun observeOfflineFolders(): Flow<List<String>>

    @Upsert
    suspend fun addOfflineFolder(folder: OfflineFolderEntity)

    @Query("DELETE FROM offline_folders WHERE folderId = :id")
    suspend fun removeOfflineFolder(id: String)

    // Words inside documents
    @Query("SELECT fileId FROM contents")
    suspend fun readDocuments(): List<String>

    @Upsert
    suspend fun saveContent(content: ContentEntity)

    @Query("SELECT fileId FROM contents WHERE instr(text, :word) > 0")
    suspend fun containing(word: String): List<String>

    // Where playback stopped
    @Upsert
    suspend fun savePosition(position: PlayPositionEntity)

    @Query("SELECT * FROM play_positions WHERE fileId = :id")
    suspend fun position(id: String): PlayPositionEntity?

    @Query("SELECT * FROM play_positions ORDER BY playedAt DESC LIMIT 20")
    fun observePositions(): Flow<List<PlayPositionEntity>>

    @Query("DELETE FROM play_positions WHERE fileId = :id")
    suspend fun deletePosition(id: String)

    // Google Photos import
    @Query("SELECT * FROM import_parts ORDER BY addedAt, name")
    fun observeImportParts(): Flow<List<ImportPartEntity>>

    @Query("SELECT * FROM import_parts ORDER BY addedAt, name")
    suspend fun importParts(): List<ImportPartEntity>

    @Upsert
    suspend fun saveImportPart(part: ImportPartEntity)

    @Query("DELETE FROM import_parts WHERE uri = :uri")
    suspend fun deleteImportPart(uri: String)

    @Query("SELECT fileId FROM import_items WHERE `key` = :key")
    suspend fun imported(key: String): String?

    @Upsert
    suspend fun saveImportItem(item: ImportItemEntity)

    @Query("UPDATE backup_records SET smallCopy = 0 WHERE driveFileId = :fileId")
    suspend fun originalSent(fileId: String)

    @Query("DELETE FROM backup_records WHERE verified = 1 AND driveFileId NOT IN (SELECT id FROM files)")
    suspend fun forgetLostBackups()

    @Query("SELECT COUNT(*) FROM backup_records WHERE verified = 1 AND driveFileId NOT IN (SELECT id FROM files)")
    suspend fun countLostBackups(): Int
}

/** SQLite binds a limited number of variables per statement, so long id lists go in slices. */
suspend fun <T> List<T>.inChunks(block: suspend (List<T>) -> Unit) = chunked(500).forEach { block(it) }
