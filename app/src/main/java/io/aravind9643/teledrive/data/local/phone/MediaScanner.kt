package io.aravind9643.teledrive.data.local.phone

import io.aravind9643.teledrive.data.model.LocalMediaFolder
import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat

data class LocalMedia(
    val id: Long,
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val takenAt: Long,
    val bucketId: String,
    val bucketName: String,
    val isVideo: Boolean = false,
    val mimeType: String = "image/jpeg",
)

class MediaScanner(private val context: Context) {
    val permissions: Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        )
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    val canRead: Boolean
        get() = permissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    fun folders(): List<LocalMediaFolder> = scan().groupBy { it.bucketId }.map { (id, items) ->
        LocalMediaFolder(id, items.first().bucketName, items.size, items.first().uri.toString())
    }.sortedByDescending { it.itemCount }

    /** Newest first. An empty [buckets] means every folder. */
    fun scan(buckets: Set<String> = emptySet()): List<LocalMedia> =
        (query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI) + query(MediaStore.Video.Media.EXTERNAL_CONTENT_URI))
            .filter { buckets.isEmpty() || it.bucketId in buckets }
            .sortedByDescending { it.takenAt }

    private fun query(collection: Uri): List<LocalMedia> {
        val columns = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            "datetaken",
            MediaStore.MediaColumns.DATE_ADDED,
            "bucket_id",
            "bucket_display_name",
            MediaStore.MediaColumns.MIME_TYPE,
        )
        val video = collection == MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val found = ArrayList<LocalMedia>()
        context.contentResolver.query(collection, columns, null, null, null)?.use { row ->
            while (row.moveToNext()) {
                val size = row.getLong(2)
                if (size <= 0) continue
                val id = row.getLong(0)
                found += LocalMedia(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    name = row.getString(1) ?: "Photo $id",
                    sizeBytes = size,
                    takenAt = row.getLong(3).takeIf { it > 0 } ?: (row.getLong(4) * 1000),
                    bucketId = row.getString(5).orEmpty(),
                    bucketName = row.getString(6).orEmpty().ifBlank { "Phone" },
                    isVideo = video,
                    mimeType = row.getString(7) ?: if (video) "video/mp4" else "image/jpeg",
                )
            }
        }
        return found
    }
}
