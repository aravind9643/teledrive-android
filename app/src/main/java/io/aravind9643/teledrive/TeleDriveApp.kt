package io.aravind9643.teledrive

import coil3.memory.MemoryCache
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder

class TeleDriveApp : Application(), SingletonImageLoader.Factory {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_TRANSFERS, getString(R.string.channel_transfers_name), NotificationManager.IMPORTANCE_LOW)
                .apply { description = getString(R.string.channel_transfers_desc) },
        )
    }

    override fun newImageLoader(context: PlatformContext) = ImageLoader.Builder(context)
        .components { add(VideoFrameDecoder.Factory()) }
        .crossfade(true)
        .memoryCache { MemoryCache.Builder().maxSizePercent(context, if (graph.saveMemory.value) 0.08 else 0.25).build() }
        .build()

    companion object {
        const val CHANNEL_TRANSFERS = "transfers"
    }
}
