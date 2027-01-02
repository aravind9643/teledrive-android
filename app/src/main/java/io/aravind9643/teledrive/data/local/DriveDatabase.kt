package io.aravind9643.teledrive.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DriveFolderEntity::class,
        DriveAlbumEntity::class,
        DriveFileEntity::class,
        DriveFilePartEntity::class,
        PendingEditEntity::class,
        TransferEntity::class,
        BackupRecordEntity::class,
        RecentOpenEntity::class,
        WatchedFolderEntity::class,
        WatchedFileEntity::class,
        OfflineFolderEntity::class,
        ContentEntity::class,
        PlayPositionEntity::class,
        ImportPartEntity::class,
        ImportItemEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class DriveDatabase : RoomDatabase() {
    abstract fun driveDao(): DriveDao

    companion object {
        const val NAME = "teledrive_index.db"

        fun create(context: Context): DriveDatabase =
            Room.databaseBuilder(context, DriveDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .build()

        /** Keeps the index and waiting edits. The old transfer list was only a log, so it starts over. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE backup_records ADD COLUMN verified INTEGER NOT NULL DEFAULT 0")
                db.execSQL("DROP TABLE transfers")
                db.execSQL(
                    """CREATE TABLE IF NOT EXISTS `transfers` (
                    `id` TEXT NOT NULL, `type` TEXT NOT NULL, `fileName` TEXT NOT NULL, `fileId` TEXT NOT NULL,
                    `folderId` TEXT, `sourceUri` TEXT NOT NULL, `mimeType` TEXT NOT NULL,
                    `totalBytes` INTEGER NOT NULL, `transferredBytes` INTEGER NOT NULL, `totalParts` INTEGER NOT NULL,
                    `status` TEXT NOT NULL, `errorMessage` TEXT, `takenAt` INTEGER, `isPrivate` INTEGER NOT NULL,
                    `ownsSource` INTEGER NOT NULL, `isBackup` INTEGER NOT NULL, `bucketId` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))""",
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = db.execSQL("ALTER TABLE watched_folders ADD COLUMN subfolders INTEGER NOT NULL DEFAULT 1")
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                listOf(
                    "ALTER TABLE transfers ADD COLUMN options TEXT NOT NULL DEFAULT '{}'",
                    "ALTER TABLE backup_records ADD COLUMN smallCopy INTEGER NOT NULL DEFAULT 0",
                    "CREATE TABLE IF NOT EXISTS `watched_folders` (`treeUri` TEXT NOT NULL, `name` TEXT NOT NULL, `folderId` TEXT, `filter` TEXT NOT NULL, `checkedAt` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`treeUri`))",
                    "CREATE TABLE IF NOT EXISTS `watched_files` (`uri` TEXT NOT NULL, `treeUri` TEXT NOT NULL, PRIMARY KEY(`uri`))",
                    "CREATE TABLE IF NOT EXISTS `offline_folders` (`folderId` TEXT NOT NULL, PRIMARY KEY(`folderId`))",
                    "CREATE TABLE IF NOT EXISTS `contents` (`fileId` TEXT NOT NULL, `text` TEXT NOT NULL, PRIMARY KEY(`fileId`))",
                    "CREATE TABLE IF NOT EXISTS `play_positions` (`fileId` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `lengthMs` INTEGER NOT NULL, `playedAt` INTEGER NOT NULL, PRIMARY KEY(`fileId`))",
                    "CREATE TABLE IF NOT EXISTS `import_parts` (`uri` TEXT NOT NULL, `name` TEXT NOT NULL, `sizeBytes` INTEGER NOT NULL, `state` TEXT NOT NULL, `message` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`uri`))",
                    "CREATE TABLE IF NOT EXISTS `import_items` (`key` TEXT NOT NULL, `fileId` TEXT NOT NULL, PRIMARY KEY(`key`))",
                ).forEach(db::execSQL)
            }
        }
    }
}
