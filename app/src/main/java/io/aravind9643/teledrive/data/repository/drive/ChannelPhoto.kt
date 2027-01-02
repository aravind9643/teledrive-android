package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.data.prefs.CheckpointStore
import io.aravind9643.teledrive.data.remote.telegram.TelegramGateway
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import org.drinkless.tdlib.TdApi
import java.io.File

/** Gives the drive's channel the app's logo, so it's easy to tell apart in Telegram. */
class ChannelPhoto(
    private val gateway: TelegramGateway,
    private val checkpoints: CheckpointStore,
    private val picture: () -> File,
) {
    /** Does it once for a channel without a photo. One the person chose, or took away later, is left alone. */
    suspend fun ensure(chatId: Long) {
        if (checkpoints.read().photoChatId == chatId) return
        if (gateway.call(TdApi.GetChat(chatId)).photo == null) {
            gateway.call(TdApi.SetChatPhoto(chatId, TdApi.InputChatPhotoStatic(TdApi.InputFileLocal(picture().path))))
        }
        checkpoints.update { it.copy(photoChatId = chatId) }
    }

    companion object {
        private const val SIZE = 640

        /** The launcher icon as a square JPEG, which is what Telegram takes. Telegram cuts the circle itself. */
        fun draw(context: Context): File {
            val bitmap = createBitmap(SIZE, SIZE)
            val canvas = Canvas(bitmap)
            // Launchers show the middle 72 of an icon's 108 units.
            val margin = SIZE * 18 / 72
            for (layer in listOf(R.drawable.ic_launcher_background, R.drawable.ic_launcher_foreground)) {
                ContextCompat.getDrawable(context, layer)!!.apply { setBounds(-margin, -margin, SIZE + margin, SIZE + margin) }.draw(canvas)
            }
            return File(context.cacheDir, "channel-photo.jpg").also { file ->
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            }
        }
    }
}
