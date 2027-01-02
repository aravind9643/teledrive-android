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

private suspend fun tellResult(app: TeleDriveApplication, before: Set<String>) {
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
        NotificationCompat.Builder(app, TeleDriveApplication.CHANNEL_TRANSFERS).setSmallIcon(R.drawable.ic_notification).setContentTitle(text).setContentIntent(open).setAutoCancel(true).setSilent(true).build(),
    )
}

internal const val IMPORT_ID = 4202
private const val RESULT_ID = 4203
internal const val OPEN_TIMEOUT_MS = 90_000L
private const val TRANSFERS_ID = 4200
internal const val BACKUP_ID = 4201

internal suspend fun CoroutineWorker.keepingAlive(
    title: Int,
    notificationId: Int,
    block: suspend (TeleDriveApplication) -> androidx.work.ListenableWorker.Result,
): androidx.work.ListenableWorker.Result = coroutineScope {
    val app = applicationContext as TeleDriveApplication
    app.graph.telegram.start()

    suspend fun show(done: Long, total: Long, left: Int) {
        val open = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).setAction(MainActivity.ACTION_ACTIVITY), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(app, TeleDriveApplication.CHANNEL_TRANSFERS)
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
