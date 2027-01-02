package io.aravind9643.teledrive.data.repository.transfer

import io.aravind9643.teledrive.data.model.FileKind
import java.time.format.DateTimeFormatter
import java.time.ZoneOffset
import java.time.ZoneId
import java.time.LocalDateTime
import android.graphics.Matrix
import android.media.ExifInterface
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.InputStream

data class SourceInfo(val name: String, val sizeBytes: Long, val mimeType: String)

/** Zero also means "can't tell". Writing goes ahead then, and fails by itself if the phone really is full. */
internal fun File.hasRoomFor(bytes: Long): Boolean = usableSpace.let { it == 0L || it >= bytes }

/** Reads what the person picked, wherever another app keeps it. */
class UploadSource(private val context: Context) {
    fun info(uri: Uri): SourceInfo {
        var name = if (uri.scheme == "file") File(uri.path.orEmpty()).name else uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        var size = if (uri.scheme == "file") File(uri.path.orEmpty()).length() else -1L
        if (uri.scheme == "content") {
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
                    if (it.moveToFirst()) {
                        it.getString(0)?.let { found -> name = found }
                        if (!it.isNull(1)) size = it.getLong(1)
                    }
                }
            }
        }
        val type = context.contentResolver.getType(uri)
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"
        return SourceInfo(name.ifBlank { "File" }, size, type)
    }

    /** Some apps don't say how big a file is. Then the only way to know is to read it through. */
    fun measure(uri: Uri): Long {
        val known = info(uri).sizeBytes
        if (known > 0) return known
        return open(uri).use { input ->
            val buffer = ByteArray(FileFetcher.BUFFER)
            generateSequence { input.read(buffer).takeIf { it >= 0 } }.sumOf { it.toLong() }
        }
    }

    fun open(uri: Uri): InputStream = try {
        context.contentResolver.openInputStream(uri) ?: throw FileNotFoundException()
    } catch (_: SecurityException) {
        throw TransferException("TeleDrive no longer has access to this file. Pick it again to upload it.")
    } catch (_: FileNotFoundException) {
        throw TransferException("This file is no longer on the phone.")
    }

    /** Copies one part to [target] and returns its length. */
    fun spool(input: InputStream, target: File, limit: Long): Long {
        if (target.parentFile?.hasRoomFor(limit + SPARE_BYTES) == false) throw TransferException("The phone is too full to prepare this upload. Free up some space and retry.")
        val buffer = ByteArray(FileFetcher.BUFFER)
        var written = 0L
        FileOutputStream(target).use { out ->
            while (written < limit) {
                val read = input.read(buffer, 0, minOf(buffer.size.toLong(), limit - written).toInt())
                if (read < 0) break
                out.write(buffer, 0, read)
                written += read
            }
        }
        return written
    }

    fun skip(input: InputStream, bytes: Long) {
        val buffer = ByteArray(FileFetcher.BUFFER)
        var left = bytes
        while (left > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size.toLong(), left).toInt())
            if (read < 0) throw TransferException("This file changed on the phone since the upload began.")
            left -= read
        }
    }

    class Preview(val file: File, val width: Int, val height: Int)

    /** Telegram makes no preview for media sent as a file, so the app sends one along. */
    fun preview(uri: Uri, kind: FileKind, target: File): Preview? = runCatching {
        val bitmap = when (kind) {
            FileKind.IMAGE -> decodeImage(uri, PREVIEW_EDGE) ?: embeddedPreview(uri)
            FileKind.VIDEO -> decodeVideo(uri)
            else -> null
        } ?: return null
        val scale = PREVIEW_EDGE / maxOf(bitmap.width, bitmap.height).toFloat()
        val small = ThumbnailUtils.extractThumbnail(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1), (bitmap.height * scale).toInt().coerceAtLeast(1),
        )
        FileOutputStream(target).use { small.compress(Bitmap.CompressFormat.JPEG, 82, it) }
        Preview(target, small.width, small.height)
    }.getOrNull()

    /** RAW files Android can't decode still carry the picture the camera showed on its screen. */
    private fun embeddedPreview(uri: Uri): Bitmap? = runCatching { open(uri).use { ExifInterface(it).thumbnailBitmap } }.getOrNull()

    private fun decodeImage(uri: Uri, edge: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(uri).use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= edge) sample *= 2
        return open(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
    }

    private fun decodeVideo(uri: Uri): Bitmap? = MediaMetadataRetriever().run {
        try {
            setDataSource(context, uri)
            frameAtTime
        } finally {
            release()
        }
    }

    /** When the camera says it was taken. Null when the file doesn't hold a date. */
    fun takenAt(uri: Uri, kind: FileKind): Long? = runCatching {
        when (kind) {
            FileKind.IMAGE -> open(uri).use { input ->
                val exif = ExifInterface(input)
                val text = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: return null
                val offset = exif.getAttribute("OffsetTimeOriginal")
                exifDate(text, offset)
            }
            FileKind.VIDEO -> MediaMetadataRetriever().run {
                try {
                    setDataSource(context, uri)
                    videoDate(extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE))
                } finally {
                    release()
                }
            }
            else -> null
        }
    }.getOrNull()

    /** A JPEG of about 300 KB to send ahead of the original. */
    fun smallCopy(uri: Uri, target: File): File? = runCatching {
        val bitmap = decodeImage(uri, SMALL_EDGE) ?: return null
        val turned = open(uri).use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }
        val degrees = when (turned) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> 0f }
        val scale = (SMALL_EDGE / maxOf(bitmap.width, bitmap.height).toFloat()).coerceAtMost(1f)
        val matrix = Matrix().apply { postScale(scale, scale); postRotate(degrees) }
        val small = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        FileOutputStream(target).use { small.compress(Bitmap.CompressFormat.JPEG, 78, it) }
        target
    }.getOrNull()

    fun durationSeconds(uri: Uri): Int? = runCatching {
        MediaMetadataRetriever().run {
            try {
                setDataSource(context, uri)
                extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let { (it / 1000).toInt() }
            } finally {
                release()
            }
        }
    }.getOrNull()

    private companion object {
        const val PREVIEW_EDGE = 320
        const val SMALL_EDGE = 1600
        const val SPARE_BYTES = 100L * 1024 * 1024
    }
}

/** EXIF writes local time as `2024:03:09 18:20:11`, with the offset beside it when the camera knew. */
internal fun exifDate(text: String, offset: String?): Long? = runCatching {
    val local = LocalDateTime.parse(text.trim(), DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss"))
    val zone: ZoneId = offset?.let { ZoneOffset.of(it.trim()) } ?: ZoneId.systemDefault()
    local.atZone(zone).toInstant().toEpochMilli().takeIf { it > 0 }
}.getOrNull()

/** Video headers say `20240309T182011.000Z`. Cameras without a clock write 1904, which is no date at all. */
internal fun videoDate(text: String?): Long? = runCatching {
    LocalDateTime.parse(text!!.take(15), DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss")).toInstant(ZoneOffset.UTC).toEpochMilli().takeIf { it > 0 }
}.getOrNull()
