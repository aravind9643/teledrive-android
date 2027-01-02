package io.aravind9643.teledrive.ui

import io.aravind9643.teledrive.data.local.WatchedFolderEntity
import io.aravind9643.teledrive.data.phone.WatchOptions
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.SharingStarted
import io.aravind9643.teledrive.data.chat.ChatMediaKind
import io.aravind9643.teledrive.data.chat.ChatMedia
import io.aravind9643.teledrive.data.network.ProxySpec
import io.aravind9643.teledrive.data.network.SavedProxy
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.phone.PhoneUsage
import io.aravind9643.teledrive.data.phone.WatchFilter
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.transfer.ImportWorker
import io.aravind9643.teledrive.data.network.MobileBackup
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.aravind9643.teledrive.TeleDriveApp
import io.aravind9643.teledrive.data.backup.LocalMedia
import io.aravind9643.teledrive.data.local.UserPreferences
import io.aravind9643.teledrive.data.model.DriveHealth
import io.aravind9643.teledrive.data.model.LocalMediaFolder
import io.aravind9643.teledrive.data.transfer.BackupWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Something that has to be looked up before it can be shown. */
sealed interface Load<out T> {
    data object Busy : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data class Failed(val reason: String) : Load<Nothing>
}

/** Settings, backup and upkeep: everything around the drive rather than in it. */
class MoreViewModel(application: Application) : AndroidViewModel(application) {
    private val graph = (application as TeleDriveApp).graph

    val importStatus = graph.importer.status
    val permissions = graph.scanner.permissions
    val canReadPhotos get() = graph.scanner.canRead

    private val _folders = MutableStateFlow<Load<List<LocalMediaFolder>>>(Load.Busy)
    val folders: StateFlow<Load<List<LocalMediaFolder>>> = _folders
    private val _removable = MutableStateFlow<Load<List<LocalMedia>>>(Load.Busy)
    val removable: StateFlow<Load<List<LocalMedia>>> = _removable
    private val _health = MutableStateFlow<Load<DriveHealth>>(Load.Busy)
    val health: StateFlow<Load<DriveHealth>> = _health

    private fun <T> load(into: MutableStateFlow<Load<T>>, block: suspend () -> T) {
        into.value = Load.Busy
        viewModelScope.launch {
            into.value = try {
                Load.Ready(withContext(Dispatchers.IO) { block() })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Load.Failed(e.message ?: "That didn't work.")
            }
        }
    }

    fun setAppLock(on: Boolean) = launch { graph.preferences.setAppLock(on) }
    fun setAutoLock(minutes: Int) = launch { graph.preferences.setAutoLockMinutes(minutes) }

    fun setBackup(change: BackupChange) = launch {
        with(graph.preferences) {
            when (change) {
                is BackupChange.Enabled -> setBackupEnabled(change.on)
                is BackupChange.Mobile -> setBackupMobile(change.choice)
                is BackupChange.Videos -> setBackupVideos(change.on)
                is BackupChange.SmallCopies -> setSmallCopies(change.on)
                is BackupChange.Limit -> setDataLimit(change.bytes)
                is BackupChange.RenewalDay -> setDataRenewalDay(change.day)
                is BackupChange.ChargingOnly -> setBackupChargingOnly(change.on)
                is BackupChange.Place -> setBackupPlace(change.bucketId, change.folderId)
                is BackupChange.Folders -> setBackupBuckets(change.ids)
            }
        }
        val prefs = graph.preferences.current()
        BackupWorker.apply(getApplication(), prefs)
        if (change == BackupChange.Enabled(true)) BackupWorker.runNow(getApplication(), prefs)
    }

    fun backUpNow() = launch { BackupWorker.runNow(getApplication(), graph.preferences.current()) }
    fun loadFolders() = load(_folders) { graph.scanner.folders() }
    fun findRemovable() = load(_removable) { graph.backup.findRemovable() }
    fun checkHealth() = load(_health) { graph.repository.health(graph.session.awaitAnchor()) }
    fun turnOffAutoDelete() = load(_health) { graph.session.awaitAnchor().let { graph.repository.turnOffAutoDelete(it); graph.repository.health(it) } }
    fun pinMarker() = load(_health) { graph.session.awaitAnchor().let { graph.repository.pinMarker(it); graph.repository.health(it) } }

    fun makeChannelPrivate() = load(_health) { graph.session.awaitAnchor().let { graph.repository.makePrivate(it); graph.repository.health(it) } }
    fun setAccountLife(days: Int) = load(_health) { graph.repository.setAccountLife(days); graph.repository.health(graph.session.awaitAnchor()) }

    // New versions
    val updater = graph.updater
    val themes = graph.themes
    fun setAutoUpdateCheck(on: Boolean) = launch { graph.preferences.setAutoUpdateCheck(on) }

    // Google Photos
    val importParts = graph.importer.parts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun addZips(zips: List<Uri>) = launch { graph.importer.add(zips); if (zips.isNotEmpty()) startImport() }
    fun startImport() = launch { graph.preferences.setImportRunning(true); ImportWorker.start(getApplication()) }
    fun pauseImport() = launch { graph.preferences.setImportRunning(false); ImportWorker.stop(getApplication()) }
    fun removeZip(part: ImportPartEntity) = launch { graph.importer.remove(part) }
    fun deleteZip(part: ImportPartEntity, onFailure: (String) -> Unit) = launch {
        runCatching { graph.importer.deleteZip(part) }.onFailure { onFailure("Not deleted: ${it.message}. Remove it in your files app.") }
    }

    // Photo backup
    fun pauseBackup(until: Long) = launch {
        graph.preferences.setBackupPausedUntil(until)
        val prefs = graph.preferences.current()
        if (until == 0L) BackupWorker.runNow(getApplication(), prefs)
        else {
            graph.transfers.setBackupAllowed(false)
            if (until != Long.MAX_VALUE) BackupWorker.runSoon(getApplication(), prefs, (until - System.currentTimeMillis()).coerceAtLeast(1_000))
        }
    }

    fun sendLostAgain() = launch { graph.forgetLostBackups(); BackupWorker.runNow(getApplication(), graph.preferences.current()); checkHealth() }

    // Watched folders
    val watched = graph.watched.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun watch(tree: Uri, options: WatchOptions, onFailure: (String) -> Unit) = launch {
        runCatching { graph.watched.add(tree, options) }.onFailure { if (it is CancellationException) throw it else onFailure("Not watching it: ${it.message}") }
    }
    fun unwatch(tree: String) = launch { graph.watched.remove(tree) }
    fun checkWatched() = launch { graph.watched.checkNow() }
    fun changeWatched(folder: WatchedFolderEntity, options: WatchOptions) = launch { graph.watched.change(folder, options) }

    // Space
    private val _usage = MutableStateFlow<Load<PhoneUsage>>(Load.Busy)
    val usage: StateFlow<Load<PhoneUsage>> = _usage
    fun measureUsage() = load(_usage) { graph.storage.usage() }
    fun clearOpened() = load(_usage) { graph.storage.clear(); graph.storage.usage() }

    fun clearPreviews() = load(_usage) { graph.storage.clearPreviews(); graph.storage.usage() }
    fun setSaveMemory(on: Boolean) = launch { graph.preferences.setSaveMemory(on) }
    fun setShowInPicker(on: Boolean) = launch { graph.preferences.setShowInPicker(on) }
    fun setOfflineOnWifi(on: Boolean) = launch { graph.preferences.setOfflineOnWifi(on) }

    // Previews
    val previewProgress = graph.previews.progress
    fun makePreviews(files: List<DriveFile>, onDone: (String) -> Unit) = launch {
        val failed = graph.previews.make(files)
        onDone(if (failed == 0) "Every photo and video has a preview now" else "$failed files couldn't get a preview")
        checkHealth()
    }

    // Proxies
    private val _proxies = MutableStateFlow<Load<List<SavedProxy>>>(Load.Busy)
    val proxies: StateFlow<Load<List<SavedProxy>>> = _proxies
    fun loadProxies() = load(_proxies) { graph.proxies.list() }
    fun addProxy(spec: ProxySpec) = load(_proxies) { graph.proxies.add(spec); graph.proxies.list() }
    fun useProxy(proxy: SavedProxy?) = load(_proxies) { graph.proxies.use(proxy); graph.proxies.list() }
    fun removeProxy(proxy: SavedProxy) = load(_proxies) { graph.proxies.remove(proxy); graph.proxies.list() }
    suspend fun pingProxy(proxy: SavedProxy): Int? = runCatching { graph.proxies.ping(proxy) }.getOrNull()

    // Chats
    suspend fun findChats(query: String) = graph.chats.search(query)
    suspend fun chatMedia(chat: Long, kind: ChatMediaKind, query: String, from: Long) = graph.chats.media(chat, kind, query, from)
    fun saveFromChat(chat: Long, items: List<ChatMedia>, folderId: String?, onDone: (String) -> Unit) = graph.scope.launch {
        var saved = 0
        try {
            graph.chats.save(chat, items, folderId) { saved = it }
            onDone(if (saved == 1) "Saved 1 file to your drive" else "Saved $saved files to your drive")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onDone("Saved $saved of ${items.size}. Then Telegram said: ${e.message}")
        }
    }

    fun setHoldLarge(on: Boolean) = launch { graph.preferences.setHoldLarge(on) }
    fun setShowRecent(on: Boolean) = launch { graph.preferences.setShowRecent(on) }
    val dataUsed = graph.preferences.dataRules.map { it.used }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun signOut(onFailure: (String) -> Unit) {
        graph.scope.launch {
            try {
                graph.session.signOut()
                val prefs = graph.preferences
                prefs.setBackupEnabled(false)
                prefs.setAppLock(false)
                BackupWorker.apply(getApplication(), prefs.current())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onFailure("Couldn't sign out: ${e.message}")
            }
        }
    }

    private fun launch(block: suspend () -> Unit) {
        graph.scope.launch { block() }
    }
}

sealed interface BackupChange {
    data class Enabled(val on: Boolean) : BackupChange
    data class Mobile(val choice: MobileBackup) : BackupChange
    data class Videos(val on: Boolean) : BackupChange
    data class SmallCopies(val on: Boolean) : BackupChange
    data class Limit(val bytes: Long) : BackupChange
    data class RenewalDay(val day: Int) : BackupChange
    data class ChargingOnly(val on: Boolean) : BackupChange
    data class Folders(val ids: Set<String>) : BackupChange
    /** Where a folder on the phone goes. Null for Backup. */
    data class Place(val bucketId: String, val folderId: String?) : BackupChange
}

/** Which folders to back up after one is ticked or unticked. An empty set stands for all of them. */
fun toggleBucket(chosen: Set<String>, all: Set<String>, id: String): Set<String> {
    val now = chosen.ifEmpty { all }
    val next = if (id in now) now - id else now + id
    return when {
        next.isEmpty() -> chosen // One folder has to stay, or "none" would read as "all".
        next.containsAll(all) -> emptySet()
        else -> next
    }
}
