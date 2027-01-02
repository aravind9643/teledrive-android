package io.aravind9643.teledrive.data.remote.protocol

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFilePart
import io.aravind9643.teledrive.data.model.DriveFolder
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Gzipped JSON snapshot (`teledrive-index.json.gz`, format 2) for fast cold-start indexing.
 */
object IndexSnapshot {
    const val FORMAT_VERSION = 2
    const val FILE_NAME = "teledrive-index.json.gz"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    @Serializable
    data class Payload(
        val format: Int = FORMAT_VERSION,
        val folders: List<FolderEntry> = emptyList(),
        val albums: List<AlbumEntry> = emptyList(),
        val files: List<FileEntry> = emptyList(),
    )

    @Serializable
    data class FolderEntry(
        val id: String,
        val p: String? = null,
        val n: String,
        val msg: Long = 0L,
        val ct: Long = 0L,
        val mt: Long = 0L,
        val tr: Long? = null,
        val st: Boolean = false,
        val np: Boolean = false,
        val pr: Boolean = false,
        val x: Map<String, String>? = null,
    )

    @Serializable
    data class AlbumEntry(
        val id: String,
        val n: String,
        val msg: Long = 0L,
        val ct: Long = 0L,
        val mt: Long = 0L,
    )

    @Serializable
    data class PartEntry(
        val i: Int,
        val msg: Long,
        val s: Long,
    )

    @Serializable
    data class FileEntry(
        val id: String,
        val f: String? = null,
        val n: String,
        val m: String = "application/octet-stream",
        val s: Long = 0L,
        val ct: Long = 0L,
        val mt: Long = 0L,
        val pc: Int = 1,
        val st: Boolean = false,
        val np: Boolean = false,
        val pr: Boolean = false,
        val tk: Long? = null,
        val tr: Long? = null,
        val x: Map<String, String>? = null,
        val du: Int? = null,
        val rb: String? = null,
        val ad: Boolean = false,
        val lt: Long? = null,
        val al: List<String> = emptyList(),
        val parts: List<PartEntry> = emptyList(),
        @SerialName("msg") val messageId: Long = 0L,
    )

    fun encodeGzip(
        folders: List<DriveFolder>,
        albums: List<DriveAlbum>,
        files: List<DriveFile>,
        partsByFile: Map<String, List<DriveFilePart>>,
    ): ByteArray {
        val payload = Payload(
            format = FORMAT_VERSION,
            folders = folders.map {
                FolderEntry(
                    id = it.id, p = it.parentId, n = it.name, msg = it.messageId,
                    ct = it.addedAt, mt = it.changedAt, tr = it.trashedAt, st = it.starred,
                    np = it.noPhotos, pr = it.isPrivate, x = it.extra.ifEmpty { null },
                )
            },
            albums = albums.map {
                AlbumEntry(id = it.id, n = it.name, msg = it.messageId, ct = it.addedAt, mt = it.changedAt)
            },
            files = files.map { f ->
                val parts = partsByFile[f.id].orEmpty().map { p ->
                    PartEntry(i = p.partIndex, msg = p.messageId, s = p.sizeBytes)
                }
                FileEntry(
                    id = f.id, f = f.folderId, n = f.name, m = f.mimeType, s = f.sizeBytes,
                    ct = f.addedAt, mt = f.changedAt, pc = f.partCount, st = f.starred,
                    np = f.noPhotos, pr = f.isPrivate, tk = f.takenAt, tr = f.trashedAt,
                    x = f.extra.ifEmpty { null }, du = f.durationSec, rb = f.replacedBy,
                    ad = f.adopted, lt = f.originalSizeBytes, al = f.albumIds,
                    parts = parts, messageId = f.messageId,
                )
            },
        )
        val raw = json.encodeToString(payload).toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(raw) }
        return out.toByteArray()
    }

    fun decodeGzip(bytes: ByteArray): Payload? {
        return runCatching {
            val text = GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes().toString(Charsets.UTF_8) }
            val payload = json.decodeFromString<Payload>(text)
            if (payload.format != FORMAT_VERSION) null else payload
        }.getOrNull()
    }

    fun fingerprint(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.take(8).joinToString("") { "%02x".format(it) }
    }
}
