package io.aravind9643.teledrive

import io.aravind9643.teledrive.app.AppGraph
import io.aravind9643.teledrive.service.MovedWorkers
import io.aravind9643.core.ui.notify.ensureChannel
import coil3.memory.MemoryCache
import android.app.Application
import androidx.work.Configuration
import android.app.NotificationManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder

class TeleDriveApplication : Application(), SingletonImageLoader.Factory, Configuration.Provider {
    val graph: AppGraph by lazy { AppGraph(this) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(MovedWorkers).build()

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this, CHANNEL_TRANSFERS, getString(R.string.channel_transfers_name), NotificationManager.IMPORTANCE_LOW, getString(R.string.channel_transfers_desc))
    }

    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context)
        .components { add(VideoFrameDecoder.Factory()) }
        .crossfade(true)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, if (graph.saveMemory.value) 0.08 else 0.25).build() }
        .build()

    companion object {
        // Stored by Android with the channel; kept as it was.
        const val CHANNEL_TRANSFERS = "transfers"
    }
}
