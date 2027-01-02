package io.aravind9643.teledrive.data.transfer

import kotlinx.coroutines.flow.first
import io.aravind9643.teledrive.data.network.MobileBackup
import io.aravind9643.teledrive.data.model.TransferStatus
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import android.provider.MediaStore
import android.content.pm.PackageManager
import android.content.BroadcastReceiver
import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.aravind9643.teledrive.MainActivity
import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.TeleDriveApp
import io.aravind9643.teledrive.data.local.UserPreferences
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Holds the process in the foreground while the queue has work, so leaving the app doesn't stop it. */
class TransferWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = keepingAlive(R.string.notification_transfers, TRANSFERS_ID) { app ->
        withTimeoutOrNull(OPEN_TIMEOUT_MS) { app.graph.session.awaitAnchor() } ?: return@keepingAlive Result.retry()
        val before = app.graph.transfers.transfers.first().filter { !it.isActive }.map { it.id }.toSet()
        app.graph.transfers.awaitIdle()
        if (app.graph.transfers.waitsForWifi()) onWifi(app)
        tellResult(app, before)
        Result.success()
    }

    companion object {
        private const val NAME = "teledrive_transfers"

        /** Wakes the queue when the phone is next on Wi-Fi, for what was held back until then. */
        private fun onWifi(context: Context) = WorkManager.getInstance(context).enqueueUniqueWork(
            "teledrive_transfers_wifi",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<TransferWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build()).build(),
        )

        fun ensureRunning(context: Context) = WorkManager.getInstance(context).enqueueUniqueWork(
            NAME,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<TransferWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }
}

/** Backs up new photos. Android runs it only while the Wi-Fi and charging rules are met. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as TeleDriveApp
        val prefs = app.graph.preferences.current()
        if (!prefs.backupEnabled || prefs.isBackupPaused || !app.graph.scanner.canRead) return Result.success()
        return keepingAlive(R.string.notification_backup, BACKUP_ID) {
            withTimeoutOrNull(OPEN_TIMEOUT_MS) { app.graph.session.awaitAnchor() } ?: return@keepingAlive Result.retry()
            // Which photos are missing can only be judged against an index that is up to date.
            app.graph.session.refresh()
            if (app.graph.session.status.value.error != null) return@keepingAlive Result.retry()
            try {
                app.graph.transfers.setBackupAllowed(true)
                // Photos taken while this runs go along with it.
                do {
                    val found = app.graph.backup.queueNew()
                    app.graph.transfers.awaitIdle()
                } while (found > 0 && !app.graph.preferences.current().isBackupPaused)
                Result.success()
            } finally {
                withContext(NonCancellable) { app.graph.transfers.setBackupAllowed(false) }
            }
        }
    }

    companion object {
        private const val PERIODIC = "teledrive_photo_backup_periodic"
        private const val NOW = "teledrive_photo_backup_now"

        /** Puts the schedule in line with the settings. */
        fun apply(context: Context, prefs: UserPreferences) {
            val work = WorkManager.getInstance(context)
            if (!prefs.backupEnabled) {
                work.cancelUniqueWork(PERIODIC)
                work.cancelUniqueWork(NOW)
                work.cancelUniqueWork(PhotoWatchWorker.NAME)
                return
            }
            work.enqueueUniquePeriodicWork(
                PERIODIC,
                ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<BackupWorker>(3, TimeUnit.HOURS).setConstraints(prefs.rules()).build(),
            )
            PhotoWatchWorker.watch(context)
        }

        /** Starts unless one is under way, which picks up new photos by itself. */
        fun runSoon(context: Context, prefs: UserPreferences, delayMs: Long = 0L) = WorkManager.getInstance(context).enqueueUniqueWork(
            NOW,
            if (delayMs > 0) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(prefs.rules()).setInitialDelay(delayMs, TimeUnit.MILLISECONDS).build(),
        )

        fun runNow(context: Context, prefs: UserPreferences) = WorkManager.getInstance(context).enqueueUniqueWork(
            NOW,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<BackupWorker>().setConstraints(prefs.rules()).build(),
        )

        private fun UserPreferences.rules() = Constraints.Builder()
            .setRequiredNetworkType(if (backupMobile == MobileBackup.NEVER && !smallCopiesFirst) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresCharging(backupChargingOnly)
            .build()
    }
}

/** Android wakes this the moment a photo is added to the phone. */
class PhotoWatchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val prefs = (applicationContext as TeleDriveApp).graph.preferences.current()
        if (!prefs.backupEnabled) return Result.success()
        if (!prefs.isBackupPaused) BackupWorker.runSoon(applicationContext, prefs)
        watch(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        const val NAME = "teledrive_photo_watch"

        fun watch(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.KEEP) = WorkManager.getInstance(context).enqueueUniqueWork(
            NAME,
            policy,
            OneTimeWorkRequestBuilder<PhotoWatchWorker>().setConstraints(
                Constraints.Builder()
                    .addContentUriTrigger(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, true)
                    .addContentUriTrigger(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
                    .setTriggerContentUpdateDelay(20, TimeUnit.SECONDS)
                    .setTriggerContentMaxDelay(5, TimeUnit.MINUTES)
                    .build(),
            ).build(),
        )
    }
}

/** Unpacks a Google Photos export and sends it, however long that takes. */
class ImportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = keepingAlive(R.string.notification_import, IMPORT_ID) { app ->
        withTimeoutOrNull(OPEN_TIMEOUT_MS) { app.graph.session.awaitAnchor() } ?: return@keepingAlive Result.retry()
        app.graph.importer.run()
        app.graph.transfers.awaitIdle()
        Result.success()
    }

    companion object {
        private const val NAME = "teledrive_import"

        fun start(context: Context) = WorkManager.getInstance(context).enqueueUniqueWork(
            NAME, ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<ImportWorker>().setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build(),
        )

        fun stop(context: Context) = WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }
}

/** The Pause button in the notification. */
class PauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TeleDriveApp
        val pending = goAsync()
        app.graph.scope.launch {
            try {
                ImportWorker.stop(context)
                app.graph.transfers.pauseAll()
            } finally {
                pending.finish()
            }
        }
    }
}

private suspend fun tellResult(app: TeleDriveApp, before: Set<String>) {
    val finished = app.graph.transfers.transfers.first().filter { !it.isBackup && it.id !in before }
    val failed = finished.count { it.status == TransferStatus.FAILED }
    val done = finished.count { it.status == TransferStatus.COMPLETED }
    // On screen the app shows this itself.
    if (done + failed == 0 || ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val open = PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_ACTIVITY), PendingIntent.FLAG_IMMUTABLE)
    val text = if (failed > 0) app.resources.getQuantityString(R.plurals.files_failed, failed, failed) else app.resources.getQuantityString(R.plurals.files_done, done, done)
    NotificationManagerCompat.from(app).notify(
        RESULT_ID,
        NotificationCompat.Builder(app, TeleDriveApp.CHANNEL_TRANSFERS).setSmallIcon(R.drawable.ic_notification).setContentTitle(text).setContentIntent(open).setAutoCancel(true).setSilent(true).build(),
    )
}

private const val IMPORT_ID = 4202
private const val RESULT_ID = 4203
private const val OPEN_TIMEOUT_MS = 90_000L
private const val TRANSFERS_ID = 4200
private const val BACKUP_ID = 4201

private suspend fun CoroutineWorker.keepingAlive(
    title: Int,
    notificationId: Int,
    block: suspend (TeleDriveApp) -> androidx.work.ListenableWorker.Result,
): androidx.work.ListenableWorker.Result = coroutineScope {
    val app = applicationContext as TeleDriveApp
    app.graph.telegram.start()

    suspend fun show(done: Long, total: Long, left: Int) {
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_ACTIVITY), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(app, TeleDriveApp.CHANNEL_TRANSFERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(app.getString(title))
            .setContentText(if (left > 0) app.resources.getQuantityString(R.plurals.files_left, left, left) else null)
            .setProgress(1000, if (total > 0) (done * 1000 / total).toInt() else 0, total <= 0)
            .setContentIntent(open)
            .addAction(0, app.getString(R.string.action_pause), PendingIntent.getBroadcast(app, 1, Intent(app, PauseReceiver::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .setSilent(true)
            .build()
        val info = if (Build.VERSION.SDK_INT >= 29) ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(notificationId, notification)
        // Android may refuse this from the background. The work then runs without a notification.
        runCatching { setForeground(info) }
    }

    show(0, 0, 0)
    val ticker = launch {
        combine(app.graph.transfers.transfers, app.graph.transfers.progress) { items, live ->
            val active = items.filter { it.isActive }
            Triple(active.sumOf { live[it.id]?.bytes ?: it.transferredBytes }, active.sumOf { it.totalBytes }, active.size)
        }.sample(1_500).collect { (done, total, left) -> show(done, total, left) }
    }
    try {
        block(app)
    } finally {
        ticker.cancel()
    }
}
