package io.aravind9643.teledrive.data.repository.backup

import io.aravind9643.teledrive.data.local.BackupRecordEntity
import io.aravind9643.teledrive.data.local.phone.LocalMedia
import io.aravind9643.teledrive.data.model.DriveFile
/** Decides what backup may do. Kept free of Android so every rule can be tested. */
object BackupPlanner {
    class Plan(
        val upload: List<LocalMedia>,
        /** Already in the drive, from an earlier install or another phone. */
        val recognised: List<BackupRecordEntity>,
        /** Records that claim a backup the drive doesn't have. */
        val stale: List<BackupRecordEntity>,
    )

    fun plan(
        media: List<LocalMedia>,
        records: List<BackupRecordEntity>,
        driveFiles: List<DriveFile>,
        /** Source uris that already have a transfer, whatever became of it. */
        inQueue: Set<String>,
    ): Plan {
        val byId = driveFiles.associateBy { it.id }
        val byContent = driveFiles.filter { it.trashedAt == null && it.messageId != 0L }.associateBy { it.name to (it.originalSizeBytes ?: it.sizeBytes) }
        val (verified, claimed) = records.partition { it.verified }
        // A verified photo later deleted from the drive was deleted on purpose, so it stays that way.
        val done = verified.mapTo(HashSet()) { it.localUri }
        val stale = claimed.filter { byId[it.driveFileId] == null }

        val recognised = ArrayList<BackupRecordEntity>()
        val upload = ArrayList<LocalMedia>()
        for (item in media) {
            val uri = item.uri.toString()
            if (uri in done || uri in inQueue) continue
            val match = byContent[item.name to item.sizeBytes]
            if (match != null) {
                recognised += BackupRecordEntity(uri, item.id, item.name, item.sizeBytes, item.takenAt, item.bucketId, match.id, verified = true, smallCopy = match.originalSizeBytes != null)
            } else {
                upload += item
            }
        }
        val settled = recognised.mapTo(HashSet()) { it.localUri }
        return Plan(upload, recognised, stale.filter { it.localUri !in settled })
    }

    /**
     * Photos that are safe to remove from the phone: confirmed by Telegram, still in the drive and
     * out of the trash, and unchanged on the phone since they went up.
     */
    fun removable(media: List<LocalMedia>, records: List<BackupRecordEntity>, driveFiles: List<DriveFile>): List<Removable> {
        val safe = driveFiles.filter { it.trashedAt == null && it.messageId != 0L }.associateBy { it.id }
        val byUri = records.filter { it.verified }.associateBy { it.localUri }
        return media.mapNotNull { item ->
            val record = byUri[item.uri.toString()] ?: return@mapNotNull null
            val file = safe[record.driveFileId] ?: return@mapNotNull null
            if (record.sizeBytes == item.sizeBytes && file.sizeBytes == item.sizeBytes) Removable(item, file) else null
        }
    }

    class Removable(val media: LocalMedia, val file: DriveFile)
}
