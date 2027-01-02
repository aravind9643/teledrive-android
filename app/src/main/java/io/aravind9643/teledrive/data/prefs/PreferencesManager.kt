package io.aravind9643.teledrive.data.prefs

import io.aravind9643.teledrive.data.model.SortDirection
import io.aravind9643.teledrive.data.model.SortField
import io.aravind9643.teledrive.data.model.ViewMode
import io.aravind9643.teledrive.data.repository.network.DataRules
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import java.time.LocalDate
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "teledrive_prefs")

data class UserPreferences(
    val viewMode: ViewMode = ViewMode.LIST,
    val sortField: SortField = SortField.DATE,
    val sortDirection: SortDirection = SortDirection.DESC,
    val backupEnabled: Boolean = false,
    val backupMobile: MobileBackup = MobileBackup.NEVER,
    val backupVideos: Boolean = true,
    val smallCopiesFirst: Boolean = false,
    /** Bytes of mobile data backup may use each period. Zero means no limit. */
    val dataLimit: Long = 0L,
    val dataRenewalDay: Int = 1,
    /** When backup carries on. Zero means it isn't paused, [Long.MAX_VALUE] until someone resumes it. */
    val backupPausedUntil: Long = 0L,
    val holdLargeOnMobile: Boolean = true,
    val showRecent: Boolean = true,
    val autoUpdateCheck: Boolean = true,
    /** One transfer at a time and a small picture cache, for phones short of memory. */
    val saveMemory: Boolean = false,
    /** The drive shows in Android's file picker. */
    val showInPicker: Boolean = true,
    val offlineOnWifi: Boolean = false,
    val timelineNewestFirst: Boolean = true,
    val timelineTile: Int = 104,
    /** Folders lately uploaded to, latest first. */
    val recentFolders: List<String> = emptyList(),
    val backupChargingOnly: Boolean = false,
    /** Empty means every folder on the phone, including ones that appear later. */
    val backupBuckets: Set<String> = emptySet(),
    /** The drive folder someone chose for a folder on this phone, by its bucket. The rest go to Backup. */
    val backupPlaces: Map<String, String> = emptyMap(),
    val lastBackupAt: Long = 0L,
) {
    val isBackupPaused: Boolean get() = backupPausedUntil > System.currentTimeMillis()
}

/** When the app last asked for a new version, and which one was turned down. */
data class UpdateMemory(val automatic: Boolean, val checkedAt: Long, val skipped: String)

/** What this phone remembers about where the drive is and how far it has read. */
data class DriveCheckpoint(
    val userId: Long = 0L,
    val chatId: Long = 0L,
    val driveMessageId: Long = 0L,
    val driveId: String = "",
    val indexMessageId: Long = 0L,
    val indexUpdatedAt: Long = 0L,
    val indexFingerprint: String = "",
    val lastFullSyncAt: Long = 0L,
    val newestMessageId: Long = 0L,
    val indexerVersion: Int = 0,
    /** The channel that has had its photo set. */
    val photoChatId: Long = 0L,
)

interface CheckpointStore {
    suspend fun read(): DriveCheckpoint
    suspend fun update(change: (DriveCheckpoint) -> DriveCheckpoint)
}

class PreferencesManager(private val context: Context) : CheckpointStore {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val VIEW = stringPreferencesKey("view_mode")
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val AUTO_LOCK = intPreferencesKey("auto_lock_minutes")
        val BACKUP = booleanPreferencesKey("backup_enabled")
        val BACKUP_WIFI = booleanPreferencesKey("backup_wifi_only")
        val BACKUP_MOBILE = stringPreferencesKey("backup_mobile")
        val BACKUP_VIDEOS = booleanPreferencesKey("backup_videos")
        val SMALL_COPIES = booleanPreferencesKey("small_copies_first")
        val DATA_LIMIT = longPreferencesKey("data_limit")
        val DATA_DAY = intPreferencesKey("data_renewal_day")
        val DATA_PERIOD = longPreferencesKey("data_period")
        val DATA_USED = longPreferencesKey("data_used")
        val BACKUP_PAUSED = longPreferencesKey("backup_paused_until")
        val HOLD_LARGE = booleanPreferencesKey("hold_large_on_mobile")
        val UPDATE_AUTO = booleanPreferencesKey("update_auto")
        val UPDATE_CHECKED = longPreferencesKey("update_checked")
        val UPDATE_SKIPPED = stringPreferencesKey("update_skipped")
        val SAVE_MEMORY = booleanPreferencesKey("save_memory")
        val IN_PICKER = booleanPreferencesKey("show_in_picker")
        val OFFLINE_WIFI = booleanPreferencesKey("offline_on_wifi")
        val SHOW_RECENT = booleanPreferencesKey("show_recent")
        val TIMELINE_NEWEST = booleanPreferencesKey("timeline_newest_first")
        val TIMELINE_TILE = intPreferencesKey("timeline_tile")
        val RECENT_FOLDERS = stringPreferencesKey("recent_folders")
        val FORWARDS_SINCE = longPreferencesKey("forwards_since")
        val IN_TOUCH = longPreferencesKey("last_in_touch")
        val IMPORT_RUNNING = booleanPreferencesKey("import_running")
        val BACKUP_CHARGING = booleanPreferencesKey("backup_charging_only")
        val BACKUP_PLACES = stringSetPreferencesKey("backup_places")
        val BACKUP_BUCKETS = stringSetPreferencesKey("backup_selected_buckets")
        val LAST_BACKUP = longPreferencesKey("last_backup_run_at")

        val USER_ID = longPreferencesKey("cached_user_id")
        val CHAT_ID = longPreferencesKey("last_drive_chat_id")
        val DRIVE_MESSAGE = longPreferencesKey("last_drive_msg_id")
        val DRIVE_ID = stringPreferencesKey("last_drive_id")
        val INDEX_MESSAGE = longPreferencesKey("last_index_msg_id")
        val INDEX_UPDATED = longPreferencesKey("last_index_updated")
        val INDEX_FINGERPRINT = stringPreferencesKey("last_index_fp")
        val PHOTO_CHAT = longPreferencesKey("photo_chat_id")
        val FULL_SYNC = longPreferencesKey("last_full_sync_at")
        val NEWEST_MESSAGE = longPreferencesKey("newest_message_id")
        val INDEXER_VERSION = intPreferencesKey("indexer_version")
    }

    private val lowMemory = context.getSystemService(android.app.ActivityManager::class.java)?.isLowRamDevice == true

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            viewMode = p[Keys.VIEW].toEnum(ViewMode.LIST),
            sortField = p[Keys.SORT_FIELD].toEnum(SortField.DATE),
            sortDirection = p[Keys.SORT_DIRECTION].toEnum(SortDirection.DESC),
            backupEnabled = p[Keys.BACKUP] ?: false,
            backupMobile = p.mobileBackup(),
            backupVideos = p[Keys.BACKUP_VIDEOS] ?: true,
            smallCopiesFirst = p[Keys.SMALL_COPIES] ?: false,
            dataLimit = p[Keys.DATA_LIMIT] ?: 0L,
            dataRenewalDay = p[Keys.DATA_DAY] ?: 1,
            backupPausedUntil = p[Keys.BACKUP_PAUSED] ?: 0L,
            holdLargeOnMobile = p[Keys.HOLD_LARGE] ?: true,
            showRecent = p[Keys.SHOW_RECENT] ?: true,
            autoUpdateCheck = p[Keys.UPDATE_AUTO] ?: true,
            saveMemory = p[Keys.SAVE_MEMORY] ?: lowMemory,
            showInPicker = p[Keys.IN_PICKER] ?: true,
            offlineOnWifi = p[Keys.OFFLINE_WIFI] ?: false,
            timelineNewestFirst = p[Keys.TIMELINE_NEWEST] ?: true,
            timelineTile = p[Keys.TIMELINE_TILE] ?: 104,
            recentFolders = p[Keys.RECENT_FOLDERS].orEmpty().split(',').filter { it.isNotEmpty() },
            backupChargingOnly = p[Keys.BACKUP_CHARGING] ?: false,
            backupPlaces = p[Keys.BACKUP_PLACES].orEmpty().associate { it.substringAfter('|') to it.substringBefore('|') },
            backupBuckets = p[Keys.BACKUP_BUCKETS] ?: emptySet(),
            lastBackupAt = p[Keys.LAST_BACKUP] ?: 0L,
        )
    }.distinctUntilChanged()

    suspend fun current(): UserPreferences = preferences.first()

    /**
     * The theme and wallpaper colours chosen before the look moved to the shared ThemeStore, once: they are
     * forgotten here as they are handed over. Null when there is nothing left to hand over.
     */
    suspend fun takeOldTheme(): Pair<String?, Boolean?>? {
        var old: Pair<String?, Boolean?>? = null
        context.dataStore.edit { p ->
            if (Keys.THEME in p || Keys.DYNAMIC in p) old = p[Keys.THEME] to p[Keys.DYNAMIC]
            p.remove(Keys.THEME)
            p.remove(Keys.DYNAMIC)
        }
        return old
    }
    suspend fun setViewMode(value: ViewMode) = set(Keys.VIEW, value.name)
    /**
     * The app lock as 1.0.0 kept it: on or off, and minutes away before it asks again. Handed to the shared AppLock
     * once and forgotten here. Null when there is nothing left to hand over.
     */
    suspend fun takeOldLock(): Pair<Boolean, Int>? {
        var old: Pair<Boolean, Int>? = null
        context.dataStore.edit { p ->
            if (Keys.APP_LOCK in p) old = (p[Keys.APP_LOCK] ?: false) to (p[Keys.AUTO_LOCK] ?: 5)
            p.remove(Keys.APP_LOCK)
            p.remove(Keys.AUTO_LOCK)
        }
        return old
    }
    suspend fun setBackupEnabled(value: Boolean) = set(Keys.BACKUP, value)
    suspend fun setBackupMobile(value: MobileBackup) = set(Keys.BACKUP_MOBILE, value.name)
    suspend fun setBackupVideos(value: Boolean) = set(Keys.BACKUP_VIDEOS, value)
    suspend fun setSmallCopies(value: Boolean) = set(Keys.SMALL_COPIES, value)
    suspend fun setDataLimit(value: Long) = set(Keys.DATA_LIMIT, value)
    suspend fun setDataRenewalDay(value: Int) = set(Keys.DATA_DAY, value)
    suspend fun setBackupPausedUntil(value: Long) = set(Keys.BACKUP_PAUSED, value)
    suspend fun setHoldLarge(value: Boolean) = set(Keys.HOLD_LARGE, value)
    suspend fun setShowRecent(value: Boolean) = set(Keys.SHOW_RECENT, value)
    suspend fun setSaveMemory(value: Boolean) = set(Keys.SAVE_MEMORY, value)
    suspend fun setShowInPicker(value: Boolean) = set(Keys.IN_PICKER, value)
    suspend fun setOfflineOnWifi(value: Boolean) = set(Keys.OFFLINE_WIFI, value)
    suspend fun setTimelineNewestFirst(value: Boolean) = set(Keys.TIMELINE_NEWEST, value)
    suspend fun setTimelineTile(value: Int) = set(Keys.TIMELINE_TILE, value)
    suspend fun setForwardsSince(value: Long) = set(Keys.FORWARDS_SINCE, value)
    suspend fun forwardsSince(): Long = context.dataStore.data.first()[Keys.FORWARDS_SINCE] ?: 0L
    suspend fun setLastInTouch(value: Long) = set(Keys.IN_TOUCH, value)
    suspend fun lastInTouch(): Long = context.dataStore.data.first()[Keys.IN_TOUCH] ?: 0L
    suspend fun setAutoUpdateCheck(value: Boolean) = set(Keys.UPDATE_AUTO, value)
    suspend fun setUpdateChecked(value: Long) = set(Keys.UPDATE_CHECKED, value)
    suspend fun setUpdateSkipped(version: String) = set(Keys.UPDATE_SKIPPED, version)
    suspend fun updateMemory(): UpdateMemory = context.dataStore.data.first().let {
        UpdateMemory(it[Keys.UPDATE_AUTO] ?: true, it[Keys.UPDATE_CHECKED] ?: 0L, it[Keys.UPDATE_SKIPPED].orEmpty())
    }
    suspend fun setImportRunning(value: Boolean) = set(Keys.IMPORT_RUNNING, value)
    suspend fun importRunning(): Boolean = context.dataStore.data.first()[Keys.IMPORT_RUNNING] ?: false

    suspend fun rememberFolder(id: String) {
        context.dataStore.edit { p ->
            val now = p[Keys.RECENT_FOLDERS].orEmpty().split(',').filter { it.isNotEmpty() }
            p[Keys.RECENT_FOLDERS] = (listOf(id) + (now - id)).take(5).joinToString(",")
        }
    }

    /** Adds to what backup has used on mobile data since the plan last renewed. */
    suspend fun countMobileData(bytes: Long) {
        context.dataStore.edit { p ->
            val period = period(p)
            val used = if (p[Keys.DATA_PERIOD] == period) p[Keys.DATA_USED] ?: 0L else 0L
            p[Keys.DATA_PERIOD] = period
            p[Keys.DATA_USED] = used + bytes
        }
    }

    private fun period(p: Preferences) = DataRules.periodStart(LocalDate.now(), p[Keys.DATA_DAY] ?: 1).toEpochDay()

    val dataRules: Flow<DataRules> = context.dataStore.data.map { p ->
        DataRules(
            holdLarge = p[Keys.HOLD_LARGE] ?: true,
            backup = p.mobileBackup(),
            monthlyLimit = p[Keys.DATA_LIMIT] ?: 0L,
            used = if (p[Keys.DATA_PERIOD] == period(p)) p[Keys.DATA_USED] ?: 0L else 0L,
            offlineOnWifi = p[Keys.OFFLINE_WIFI] ?: false,
        )
    }.distinctUntilChanged()

    /** Early versions only knew "Wi-Fi only", on or off. */
    private fun Preferences.mobileBackup() =
        this[Keys.BACKUP_MOBILE].toEnum(if (this[Keys.BACKUP_WIFI] == false) MobileBackup.ALL else MobileBackup.NEVER)

    suspend fun setBackupChargingOnly(value: Boolean) = set(Keys.BACKUP_CHARGING, value)
    /** Null sends it to Backup again. */
    suspend fun setBackupPlace(bucketId: String, folderId: String?) {
        context.dataStore.edit { p ->
            val others = p[Keys.BACKUP_PLACES].orEmpty().filter { it.substringAfter('|') != bucketId }.toSet()
            p[Keys.BACKUP_PLACES] = if (folderId == null) others else others + "$folderId|$bucketId"
        }
    }

    suspend fun setBackupBuckets(value: Set<String>) = set(Keys.BACKUP_BUCKETS, value)
    suspend fun setLastBackupAt(value: Long) = set(Keys.LAST_BACKUP, value)

    suspend fun setSort(field: SortField, direction: SortDirection) {
        context.dataStore.edit {
            it[Keys.SORT_FIELD] = field.name
            it[Keys.SORT_DIRECTION] = direction.name
        }
    }

    override suspend fun read(): DriveCheckpoint = context.dataStore.data.first().toCheckpoint()

    override suspend fun update(change: (DriveCheckpoint) -> DriveCheckpoint) {
        context.dataStore.edit { p ->
            val next = change(p.toCheckpoint())
            p[Keys.USER_ID] = next.userId
            p[Keys.CHAT_ID] = next.chatId
            p[Keys.DRIVE_MESSAGE] = next.driveMessageId
            p[Keys.DRIVE_ID] = next.driveId
            p[Keys.INDEX_MESSAGE] = next.indexMessageId
            p[Keys.INDEX_UPDATED] = next.indexUpdatedAt
            p[Keys.INDEX_FINGERPRINT] = next.indexFingerprint
            p[Keys.PHOTO_CHAT] = next.photoChatId
            p[Keys.FULL_SYNC] = next.lastFullSyncAt
            p[Keys.NEWEST_MESSAGE] = next.newestMessageId
            p[Keys.INDEXER_VERSION] = next.indexerVersion
        }
    }

    private fun Preferences.toCheckpoint() = DriveCheckpoint(
        userId = this[Keys.USER_ID] ?: 0L,
        chatId = this[Keys.CHAT_ID] ?: 0L,
        driveMessageId = this[Keys.DRIVE_MESSAGE] ?: 0L,
        driveId = this[Keys.DRIVE_ID].orEmpty(),
        indexMessageId = this[Keys.INDEX_MESSAGE] ?: 0L,
        indexUpdatedAt = this[Keys.INDEX_UPDATED] ?: 0L,
        indexFingerprint = this[Keys.INDEX_FINGERPRINT].orEmpty(),
        photoChatId = this[Keys.PHOTO_CHAT] ?: 0L,
        lastFullSyncAt = this[Keys.FULL_SYNC] ?: 0L,
        newestMessageId = this[Keys.NEWEST_MESSAGE] ?: 0L,
        indexerVersion = this[Keys.INDEXER_VERSION] ?: 0,
    )

    private suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }

    private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
        enumValues<T>().firstOrNull { it.name == this } ?: default
}
