package io.aravind9643.teledrive.data.local.phone

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.OfflineFolderEntity
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.withContext
import org.drinkless.tdlib.TdApi
import java.io.File

data class PhoneUsage(val opened: Long, val offline: Long, val pictures: Long, val index: Long, val telegram: Long) {
    val total get() = opened + offline + pictures + index + telegram
}

/** Knows what TeleDrive keeps on this phone and stops it from piling up. */
class StorageCare(private val context: Context, private val gateway: TelegramGateway, private val dao: DriveDao) {
    private fun size(vararg places: File) = places.sumOf { place -> place.walkBottomUp().filter { it.isFile }.sumOf { it.length() } }

    suspend fun usage(): PhoneUsage = withContext(Dispatchers.IO) {
        val stats = gateway.call(TdApi.GetStorageStatisticsFast())
        val database = context.getDatabasePath(DriveDatabase.NAME)
        PhoneUsage(
            opened = stats.filesSize + size(File(context.cacheDir, "assembled")),
            offline = size(File(context.filesDir, "offline")),
            pictures = size(File(context.cacheDir, "image_cache")),
            index = listOf("", "-wal", "-shm").sumOf { File(database.path + it).length() },
            telegram = stats.databaseSize + stats.logSize,
        )
    }

    /** Removes files that were only opened. Offline copies stay. */
    suspend fun clear() = withContext(Dispatchers.IO) {
        gateway.call(TdApi.OptimizeStorage(0, 0, 0, 0, emptyArray(), LongArray(0), LongArray(0), false, 0))
        File(context.cacheDir, "assembled").deleteRecursively()
    }

    /** Previews come back by themselves as they are scrolled to. */
    suspend fun clearPreviews() = withContext(Dispatchers.IO) {
        gateway.call(TdApi.OptimizeStorage(0, 0, 0, 0, arrayOf(TdApi.FileTypeThumbnail()), LongArray(0), LongArray(0), false, 0))
        coil3.SingletonImageLoader.get(context).run {
            diskCache?.clear()
            memoryCache?.clear()
        }
        Unit
    }

    suspend fun tidy() = withContext(Dispatchers.IO) {
        val limit = limit(context.filesDir.totalSpace, context.filesDir.usableSpace)
        gateway.call(TdApi.OptimizeStorage(limit, -1, -1, 3600, emptyArray(), LongArray(0), LongArray(0), false, 0))
        val old = System.currentTimeMillis() - 3 * 86_400_000L
        File(context.cacheDir, "assembled").listFiles().orEmpty().filter { it.lastModified() < old }.forEach { it.delete() }
        releaseAccess()
    }

    /** Android lets an app hold a limited number of lasting grants, so finished ones are given back. */
    private suspend fun releaseAccess() {
        val busy = dao.transfers(TransferStatus.entries.map { it.name } - TransferStatus.COMPLETED.name - TransferStatus.CANCELLED.name).map { it.sourceUri }
        val kept = dao.watched().map { it.treeUri } + dao.importParts().map { it.uri }
        for (grant in context.contentResolver.persistedUriPermissions) {
            val uri = grant.uri.toString()
            if (uri in kept || busy.any { it.startsWith(uri) }) continue
            runCatching { context.contentResolver.releasePersistableUriPermission(grant.uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        }
    }

    companion object {
        private const val MB = 1024L * 1024

        /** A tenth of the phone or a third of what's free, whichever is less, from 100 MB to 1 GB. */
        fun limit(total: Long, free: Long): Long = minOf(total / 10, free / 3).coerceIn(100 * MB, 1024 * MB)
    }
}

/** Keeps whole folders on the phone, including files that turn up in them later. */
class OfflineKeeper(private val repository: DriveRepository, private val dao: DriveDao, private val transfers: TransferQueue) {
    suspend fun run() = combine(repository.snapshot, repository.offlineFolders) { drive, folders -> drive to folders }.debounce(2_000).collect { (drive, folders) ->
        if (folders.isEmpty() || !drive.loaded) return@collect
        val everything = if (EVERYTHING in folders) drive.visibleFiles.mapTo(HashSet()) { it.id } else emptySet()
        val branch = folders.flatMap { drive.branch(it) }.toSet()
        // One that failed or was called off waits for the person, not for the next change.
        val tried = dao.transfers(TransferStatus.entries.map { it.name } - TransferStatus.COMPLETED.name).map { it.toModel() }.filter { it.options.saveTo == null }.map { it.fileId }.toSet()
        val missing = drive.files.filter { (it.folderId in branch || it.id in everything) && it.trashedAt == null && !it.isOffline && it.messageId != 0L && it.id !in tried }
        if (missing.isNotEmpty()) transfers.keepOffline(missing)
    }

    suspend fun keep(folderId: String) = dao.addOfflineFolder(OfflineFolderEntity(folderId))
    suspend fun release(folderId: String) = dao.removeOfflineFolder(folderId)

    companion object {
        /** Stands for the whole drive among the folders kept. Private space stays out of it. */
        const val EVERYTHING = ""
    }
}
