package io.aravind9643.teledrive.data.share

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import io.aravind9643.teledrive.MainActivity
import io.aravind9643.teledrive.R
import io.aravind9643.teledrive.data.model.DriveFolder

/** Folders lately uploaded to, offered right in Android's share sheet. */
object ShareTargets {
    private const val CATEGORY = "io.aravind9643.teledrive.SHARE_FOLDER"
    private const val PREFIX = "folder:"

    fun show(context: Context, folders: List<DriveFolder>) = runCatching {
        ShortcutManagerCompat.setDynamicShortcuts(
            context,
            folders.take(3).map { folder ->
                ShortcutInfoCompat.Builder(context, PREFIX + folder.id)
                    .setShortLabel(folder.name.ifBlank { "Folder" })
                    .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_upload))
                    .setIntent(Intent(context, MainActivity::class.java).setAction(MainActivity.ACTION_FOLDER).putExtra(MainActivity.EXTRA_FOLDER, folder.id))
                    .setCategories(setOf(CATEGORY))
                    .setLongLived(true)
                    .build()
            },
        )
    }

    /** The folder chosen in the share sheet, if one was. */
    fun folderIn(intent: Intent): String? = intent.getStringExtra(ShortcutManagerCompat.EXTRA_SHORTCUT_ID)?.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)
}
