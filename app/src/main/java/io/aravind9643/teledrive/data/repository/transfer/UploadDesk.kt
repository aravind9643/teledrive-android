package io.aravind9643.teledrive.data.repository.transfer

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.network.DataRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

enum class NameChoice { REPLACE, KEEP_BOTH, SKIP }
enum class DataChoice { NOW, WAIT_FOR_WIFI, CANCEL }

/** Asks the person what only they can decide. Null means they closed the question. */
interface Asker {
    suspend fun sameNames(names: List<String>): NameChoice?
    suspend fun mobileData(bytes: Long): DataChoice?
}

/** Takes in uploads the person started: settles names that are taken and what may use mobile data. */
class UploadDesk(
    private val repository: DriveRepository,
    private val transfers: TransferQueue,
    private val source: UploadSource,
    private val preferences: PreferencesManager,
    private val metered: StateFlow<Boolean>,
) {
    /** Returns how many were queued, or null when it was called off. */
    suspend fun submit(asked: List<UploadRequest>, asker: Asker): Int? {
        val named = withContext(Dispatchers.IO) { asked.map { if (it.info == null) it.copy(info = source.info(it.uri)) else it } }
        val files = repository.snapshot.value.files
        val taken = NameClash.find(named, files)
        val settled = if (taken.isEmpty()) named else {
            val choice = asker.sameNames(taken.map { it.finalName }.distinct()) ?: return null
            NameClash.settle(named, files, choice)
        }
        val bytes = settled.sumOf { it.info!!.sizeBytes.coerceAtLeast(0) }
        if (settled.isEmpty()) return 0
        val rule = dataRule(bytes, asker) ?: return null
        val ruled = settled.map { it.copy(options = rule(it.options)) }
        transfers.upload(ruled)
        ruled.first().folderId?.let { preferences.rememberFolder(it) }
        return ruled.size
    }

    suspend fun keepOffline(files: List<DriveFile>, asker: Asker): Boolean {
        val rule = dataRule(files.filter { !it.isOffline }.sumOf { it.sizeBytes }, asker) ?: return false
        transfers.keepOffline(files, rule(TransferOptions()))
        return true
    }

    suspend fun saveToPhone(files: List<Pair<DriveFile, String>>, asker: Asker): Boolean {
        val rule = dataRule(files.filter { !it.first.isOffline }.sumOf { it.first.sizeBytes }, asker) ?: return false
        transfers.saveToPhone(files, rule(TransferOptions()))
        return true
    }

    /** Asked once for everything in one go, and again the next time. Null when it was called off. */
    private suspend fun dataRule(bytes: Long, asker: Asker): ((TransferOptions) -> TransferOptions)? {
        if (!metered.value || bytes < DataRules.ASK) return { it }
        return when (asker.mobileData(bytes)) {
            DataChoice.NOW -> { options -> options.copy(anyNetwork = true) }
            DataChoice.WAIT_FOR_WIFI -> { options -> options.copy(wifiOnly = true) }
            else -> null
        }
    }

    /** What an upload does to the rest of the drive once Telegram has it. */
    suspend fun uploaded(item: TransferItem, bytes: Long) {
        item.options.replaces?.let { old -> repository.snapshot.value.file(old)?.let { repository.edit(listOf(it), EditAction.REPLACE, item.fileId) } }
        if (item.isBackup && metered.value) preferences.countMobileData(bytes)
    }
}

object NameClash {
    fun find(requests: List<UploadRequest>, files: List<DriveFile>): List<UploadRequest> {
        val taken = files.filter { it.trashedAt == null }.mapTo(HashSet()) { it.folderId to it.name }
        return requests.filter { (it.folderId to it.finalName) in taken }
    }

    fun settle(requests: List<UploadRequest>, files: List<DriveFile>, choice: NameChoice): List<UploadRequest> {
        val present = files.filter { it.trashedAt == null }.associateBy { it.folderId to it.name }
        val used = present.keys.toHashSet()
        return requests.mapNotNull { request ->
            val old = present[request.folderId to request.finalName]
            when {
                old == null -> request.also { used += it.folderId to it.finalName }
                choice == NameChoice.SKIP -> null
                choice == NameChoice.REPLACE -> request.copy(options = request.options.copy(replaces = old.id))
                else -> request.copy(name = freeName(request.finalName) { (request.folderId to it) in used }).also { used += it.folderId to it.finalName }
            }
        }
    }

    /** `photo.jpg` becomes `photo (2).jpg`, or the next number that's free. */
    fun freeName(name: String, taken: (String) -> Boolean): String {
        val dot = name.lastIndexOf('.').takeIf { it > 0 } ?: name.length
        return generateSequence(2) { it + 1 }.map { "${name.substring(0, dot)} ($it)${name.substring(dot)}" }.first { !taken(it) }
    }
}
