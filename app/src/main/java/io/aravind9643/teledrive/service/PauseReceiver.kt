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

/** The Pause button in the notification. */
class PauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TeleDriveApplication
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
