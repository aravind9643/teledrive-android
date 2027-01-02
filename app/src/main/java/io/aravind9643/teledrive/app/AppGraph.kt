package io.aravind9643.teledrive.app

import io.aravind9643.teledrive.BuildConfig
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.PlayPositionEntity
import io.aravind9643.teledrive.data.local.phone.MediaScanner
import io.aravind9643.teledrive.data.local.phone.OfflineKeeper
import io.aravind9643.teledrive.data.local.phone.PhoneShelf
import io.aravind9643.teledrive.data.local.phone.PhoneUploads
import io.aravind9643.teledrive.data.local.phone.StorageCare
import io.aravind9643.teledrive.data.local.phone.TreeReader
import io.aravind9643.teledrive.data.local.phone.WatchedFolders
import io.aravind9643.teledrive.data.prefs.ApiCredentialsStore
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramClient
import io.aravind9643.teledrive.data.repository.ContentIndexer
import io.aravind9643.teledrive.data.repository.TelegramChats
import io.aravind9643.teledrive.data.repository.backup.BackupManager
import io.aravind9643.teledrive.data.repository.backup.TakeoutImporter
import io.aravind9643.teledrive.data.repository.drive.ChannelPhoto
import io.aravind9643.teledrive.data.repository.drive.DriveLocator
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.drive.DriveSession
import io.aravind9643.teledrive.data.repository.drive.ForwardFiler
import io.aravind9643.teledrive.data.repository.drive.Outbox
import io.aravind9643.teledrive.data.repository.drive.PreviewMaker
import io.aravind9643.teledrive.data.repository.drive.SyncEngine
import io.aravind9643.teledrive.data.repository.network.NetworkWatch
import io.aravind9643.teledrive.data.repository.network.Proxies
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadDesk
import io.aravind9643.teledrive.data.repository.transfer.UploadSource
import io.aravind9643.teledrive.feature.intro.Tour
import io.aravind9643.teledrive.service.BackupWorker
import io.aravind9643.teledrive.service.DriveDocumentsProvider
import io.aravind9643.teledrive.service.ImportWorker
import io.aravind9643.teledrive.service.ShareTargets
import io.aravind9643.teledrive.service.TransferWorker
import io.aravind9643.core.ui.intro.IntroStore
import io.aravind9643.core.lock.AppLock
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import io.aravind9643.core.ui.theme.ThemeMode
import io.aravind9643.core.ui.theme.ThemeStore
import io.aravind9643.core.update.AppUpdater
import io.aravind9643.core.update.UpdateState
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.launch
import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Everything that lives as long as the process, wired by hand in one place. */
class AppGraph(private val context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val preferences = PreferencesManager(context)
    private val database = DriveDatabase.create(context)
    private val dao = database.driveDao()
    val network = NetworkWatch(context)
    private val source = UploadSource(context)
    val telegram = TelegramClient(context, ApiCredentialsStore(context), scope)

    val saveMemory = preferences.preferences.map { it.saveMemory }.stateIn(scope, SharingStarted.Eagerly, false)

    private val sender = MessageSender(telegram, scope)
    val outbox = Outbox(telegram, sender, database)
    val sync = SyncEngine(context, telegram, sender, database, preferences)
    val locator = DriveLocator(telegram, sender, preferences)
    val session: DriveSession = DriveSession(
        context, telegram, locator, sync, outbox, database, preferences, { network.metered.value }, scope,
        repository = { repository }, transfers = { transfers }, filer = ForwardFiler(telegram, dao, preferences) { repository },
        photo = ChannelPhoto(telegram, preferences) { ChannelPhoto.draw(context) }, chores = { chores() },
    )
    private val chatId: suspend () -> Long = { session.awaitAnchor().chatId }

    val repository: DriveRepository = DriveRepository(telegram, database, outbox, preferences, scope, session::pushChanges)
    val fetcher = FileFetcher(context, telegram, database.driveDao(), chatId)
    val transfers: TransferQueue = TransferQueue(
        context, telegram, sender, database, fetcher, source, chatId, scope,
        onWork = { TransferWorker.ensureRunning(context) },
        metered = network.metered, rules = preferences.dataRules, onUploaded = { item, bytes -> desk.uploaded(item, bytes) },
        shelf = PhoneShelf(context), slots = { if (saveMemory.value) 1 else 2 },
    )
    val scanner = MediaScanner(context)
    val backup = BackupManager(scanner, telegram, database.driveDao(), preferences, repository, transfers, chatId) { network.metered.value }
    val importer = TakeoutImporter(context, repository, transfers, source, dao, preferences)
    val desk: UploadDesk = UploadDesk(repository, transfers, source, preferences, network.metered)
    private val trees = TreeReader(context)
    val phone = PhoneUploads(trees, scanner, repository, transfers, dao)
    val watched = WatchedFolders(trees, dao, { repository }, { transfers })
    val storage = StorageCare(context, telegram, dao)
    val offline = OfflineKeeper(repository, dao, transfers)
    val contents = ContentIndexer(dao, repository, fetcher, network.metered)
    val chats = TelegramChats(telegram, sender, dao, chatId)
    val proxies = Proxies(telegram)
    val previews = PreviewMaker(context, fetcher, source, transfers)
    /** The one updater of the process, so Android's answer after an install finds it. */
    val updater = AppUpdater(context, "aravind9643/teledrive-android", "TeleDrive", BuildConfig.VERSION_NAME)
    val themes = ThemeStore(context)
    val tour = Tour(IntroStore(context))
    /** The one app lock of the process. A lock set in 1.0.0 carries over the first time. */
    val lock = AppLock(context).also { lock ->
        runBlocking { preferences.takeOldLock() }?.let { (on, minutes) ->
            lock.lockAfterMillis = minutes * 60_000L
            lock.setEnabled(on)
        }
    }
    private val reading = Mutex()

    /** Upkeep after each read of the drive. One failing doesn't stop the others. */
    private suspend fun chores() {
        val prefs = preferences.current()
        runCatching { watched.check() }
        if (preferences.importRunning()) ImportWorker.start(context)
        if (prefs.backupEnabled && !prefs.isBackupPaused && System.currentTimeMillis() - prefs.lastBackupAt > 15 * 60_000L) BackupWorker.runSoon(context, prefs)
        if (reading.tryLock()) scope.launch {
            try {
                runCatching { storage.tidy() }
                runCatching { contents.run() }
            } finally {
                reading.unlock()
            }
        }
    }

    /** The quiet check when the app opens, at most once a day and only if the person wants it. A version they put off stays quiet. */
    suspend fun checkForUpdate() {
        val memory = preferences.updateMemory()
        if (BuildConfig.DEBUG || !memory.automatic || updater.state.value != UpdateState.Idle) return
        if (System.currentTimeMillis() - memory.checkedAt in 0 until 24 * 60 * 60_000L) return
        updater.check()
        preferences.setUpdateChecked(System.currentTimeMillis())
        when (val state = updater.state.value) {
            is UpdateState.Available -> if (state.update.version == memory.skipped) updater.dismiss()
            // Said nothing when asked, so it says nothing now either.
            else -> updater.dismiss()
        }
    }

    suspend fun forgetLostBackups() = dao.forgetLostBackups()
    suspend fun savePosition(fileId: String, position: Long, length: Long) =
        // The very start and the credits aren't places to come back to.
        if (length > 60_000 && position in 10_000 until length * 95 / 100) dao.savePosition(PlayPositionEntity(fileId, position, length)) else dao.deletePosition(fileId)
    suspend fun finished(fileId: String) = dao.deletePosition(fileId)
    suspend fun position(fileId: String): Long = dao.position(fileId)?.positionMs ?: 0L
    val backupRecords = database.driveDao().observeBackupRecords()

    init {
        session.begin()
        scope.launch {
            preferences.takeOldTheme()?.let { (mode, dynamic) ->
                themes.update { it.copy(mode = ThemeMode.entries.firstOrNull { m -> m.name == mode } ?: it.mode, dynamicColor = dynamic ?: it.dynamicColor) }
            }
        }
        scope.launch { runCatching { offline.run() } }
        scope.launch {
            combine(preferences.preferences, repository.snapshot, lock.enabled) { prefs, drive, locked ->
                // Folder names don't belong in the share sheet of an app that is locked.
                if (locked || !drive.loaded) emptyList() else prefs.recentFolders.mapNotNull { id -> drive.visibleFolders.firstOrNull { it.id == id } }
            }.distinctUntilChanged().collect { ShareTargets.show(context, it) }
        }
        scope.launch {
            combine(lock.enabled, preferences.preferences.map { it.showInPicker }) { locked, shown -> locked to shown }.distinctUntilChanged().collect { DriveDocumentsProvider.rootsChanged(context) }
        }
    }
}
