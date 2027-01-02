package io.aravind9643.teledrive.data.local.phone

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferException
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File
import java.io.IOException

/** Puts a file from the drive where other apps on the phone find it. */
fun interface Shelf {
    /** [path] names the folders to put it in, with "/" between them. */
    suspend fun save(file: DriveFile, body: File, path: String)
}

/** Photos and videos go to the gallery, everything else to Download, in a folder called TeleDrive. */
class PhoneShelf(private val context: Context) : Shelf {
    override suspend fun save(file: DriveFile, body: File, path: String) {
        if (Build.VERSION.SDK_INT < 29) throw TransferException(TOO_OLD)
        val volume = MediaStore.VOLUME_EXTERNAL_PRIMARY
        val (shelf, home) = when {
            file.kind == FileKind.IMAGE && file.mimeType.startsWith("image/") -> MediaStore.Images.Media.getContentUri(volume) to "Pictures"
            file.kind == FileKind.VIDEO && file.mimeType.startsWith("video/") -> MediaStore.Video.Media.getContentUri(volume) to "Movies"
            else -> MediaStore.Downloads.getContentUri(volume) to "Download"
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, file.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, place(home, path))
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (home != "Download") file.takenAt?.let { put(MediaStore.MediaColumns.DATE_TAKEN, it) }
        }
        val target: Uri = resolver.insert(shelf, values) ?: throw TransferException("The phone couldn't make room for this file.")
        try {
            val out = resolver.openOutputStream(target) ?: throw IOException("The phone couldn't write this file.")
            out.use { body.inputStream().use { input -> input.copyTo(it, FileFetcher.BUFFER) } }
            resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(target, null, null) // Half a file is worse than none.
            throw e
        }
    }

    companion object {
        const val TOO_OLD = "Android 10 or newer is needed for this. Save files one at a time instead, with Save a copy."
        private val UNSAFE = Regex("[\\\\:*?\"<>|\\p{Cntrl}]")

        /** A folder's name may hold what Android's own folders can't. */
        fun place(home: String, path: String): String = (listOf(home, "TeleDrive") + path.split('/').map { it.replace(UNSAFE, "_").trim().trimStart('.') }.filter { it.isNotEmpty() }).joinToString("/")
    }
}
