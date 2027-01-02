package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.prefs.DriveCheckpoint
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.remote.telegram.AuthStep
import io.aravind9643.teledrive.data.remote.telegram.ConnectionStatus
import io.aravind9643.teledrive.data.remote.telegram.TelegramClient
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.TdApi
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.delay
import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

data class DriveStatus(
    val anchor: DriveAnchor? = null,
    val syncing: Boolean = false,
    /** Messages read so far, while a long read is under way. */
    val messagesRead: Int = 0,
    val lastSyncedAt: Long = 0L,
    val error: String? = null,
)

/** Opens the drive when someone is signed in and keeps it current, with or without a screen. */
class DriveSession(
    private val context: Context,
    private val telegram: TelegramClient,
    private val locator: DriveLocator,
    private val sync: SyncEngine,
    private val outbox: Outbox,
    private val db: DriveDatabase,
    private val checkpoints: PreferencesManager,
    private val metered: () -> Boolean,
    private val scope: CoroutineScope,
    private val repository: () -> DriveRepository,
    private val transfers: () -> TransferQueue,
    private val filer: ForwardFiler,
    private val photo: ChannelPhoto,
    /** What runs after each read of the drive, once it can be trusted to be current. */
    private val chores: suspend (DriveAnchor) -> Unit,
) {
    private val _status = MutableStateFlow(DriveStatus())
    val status: StateFlow<DriveStatus> = _status.asStateFlow()

    private val opening = Mutex()
    private val arrivals = Channel<Unit>(Channel.CONFLATED)
    private val outboxSignal = Channel<Unit>(Channel.CONFLATED)

    fun begin() {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            telegram.updates.collect { update ->
                val anchor = _status.value.anchor ?: return@collect
                try {
                    sync.onUpdate(anchor.chatId, update)
                    if (update is TdApi.UpdateNewMessage && update.message.chatId == anchor.chatId) arrivals.trySend(Unit)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The next read of the channel picks up whatever this one missed.
                }
            }
        }
        scope.launch {
            telegram.auth.collect { if (it.step is AuthStep.SignedIn) scope.launch { refresh() } }
        }
        scope.launch {
            var wasReady = false
            telegram.connection.collect { connection ->
                val ready = connection == ConnectionStatus.READY
                if (ready && !wasReady) {
                    pushChanges()
                    if (_status.value.error != null) scope.launch { refresh() }
                }
                wasReady = ready
            }
        }
        scope.launch {
            // A burst of forwards arrives one by one, so wait until it's over.
            arrivals.receiveAsFlow().debounce(4_000).collect { _status.value.anchor?.let { fileForwards(it) } }
        }
        scope.launch {
            while (true) {
                delay(5 * 60_000L)
                if (_status.value.anchor != null && telegram.connection.value == ConnectionStatus.READY) checkpoints.setLastInTouch(System.currentTimeMillis())
            }
        }
        scope.launch {
            for (signal in outboxSignal) {
                val anchor = _status.value.anchor ?: continue
                try {
                    outbox.flush(anchor.chatId)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Still in the outbox. The next change or connection tries again.
                }
            }
        }
    }

    fun pushChanges() {
        outboxSignal.trySend(Unit)
    }

    suspend fun refresh(full: Boolean = false) = opening.withLock {
        val user = (telegram.auth.value.step as? AuthStep.SignedIn)?.user ?: return@withLock
        _status.update { it.copy(syncing = true, messagesRead = 0, error = null) }
        try {
            val previous = checkpoints.read().userId
            if (previous != 0L && previous != user.id) wipe()
            checkpoints.update { it.copy(userId = user.id) }

            val anchor = _status.value.anchor ?: locator.locate().also { found -> _status.update { it.copy(anchor = found) } }
            // Telegram replays only about a hundred missed changes, so after a longer absence read it all.
            val away = System.currentTimeMillis() - checkpoints.lastInTouch()
            val stale = away > if (metered()) 6 * 3_600_000L else 30 * 60_000L
            sync.sync(anchor, full || stale) { count -> _status.update { it.copy(messagesRead = count) } }
            checkpoints.setLastInTouch(System.currentTimeMillis())
            _status.update { it.copy(syncing = false, lastSyncedAt = System.currentTimeMillis()) }
            pushChanges()
            transfers().start()
            scope.launch { keepHouse(anchor) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _status.update { it.copy(syncing = false, error = e.message ?: "The drive couldn't be read.") }
        }
    }

    private suspend fun fileForwards(anchor: DriveAnchor) = try {
        filer.run(anchor.chatId)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // They stay under Forwarded, to be moved by hand or with the next read.
    }

    private suspend fun keepHouse(anchor: DriveAnchor) {
        // Tried again after the next read if it fails. The drive works without it.
        runCatching { withTimeoutOrNull(60_000) { photo.ensure(anchor.chatId) } }
        fileForwards(anchor)
        runCatching { chores(anchor) }
        runCatching { repository().emptyExpiredTrash(anchor.chatId) }
        runCatching { sync.saveSnapshot(anchor, minAgeMs = 3 * SyncEngine.DAY_MS) }
    }

    suspend fun awaitAnchor(): DriveAnchor = status.mapNotNull { it.anchor }.first()

    suspend fun signOut() {
        transfers().cancelAll()
        telegram.signOut()
        wipe()
    }

    /** The index belongs to one account and must never show under another. */
    private suspend fun wipe() = withContext(Dispatchers.IO) {
        _status.value = DriveStatus()
        db.clearAllTables()
        checkpoints.update { DriveCheckpoint() }
        checkpoints.setForwardsSince(0L)
        checkpoints.setLastInTouch(0L)
        checkpoints.setImportRunning(false)
        listOf(File(context.filesDir, "offline"), File(context.filesDir, "import"), File(context.cacheDir, "assembled"), File(context.cacheDir, "uploads"))
            .forEach { it.deleteRecursively() }
    }
}
