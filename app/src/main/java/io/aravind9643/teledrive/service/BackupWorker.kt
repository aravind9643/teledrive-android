package io.aravind9643.teledrive.service

import io.aravind9643.teledrive.MainActivity
import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.TeleDriveApplication
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.prefs.UserPreferences
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import kotlinx.coroutines.flow.first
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
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/** Backs up new photos. Android runs it only while the Wi-Fi and charging rules are met. */
class BackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as TeleDriveApplication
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
