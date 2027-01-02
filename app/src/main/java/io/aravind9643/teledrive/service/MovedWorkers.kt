package io.aravind9643.teledrive.service

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/**
 * WorkManager stores each job with its worker's class name. Jobs queued by 1.0.0 still name the workers where they
 * used to live, so those names are mapped to where the workers are now. Everything else WorkManager makes itself.
 */
object MovedWorkers : WorkerFactory() {
    private val moved = mapOf(
        "io.aravind9643.teledrive.data.transfer.TransferWorker" to TransferWorker::class.java,
        "io.aravind9643.teledrive.data.transfer.BackupWorker" to BackupWorker::class.java,
        "io.aravind9643.teledrive.data.transfer.PhotoWatchWorker" to PhotoWatchWorker::class.java,
        "io.aravind9643.teledrive.data.transfer.ImportWorker" to ImportWorker::class.java,
    )

    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
        moved[workerClassName]?.getConstructor(Context::class.java, WorkerParameters::class.java)?.newInstance(appContext, workerParameters)
}
