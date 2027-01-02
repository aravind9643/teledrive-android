package io.aravind9643.teledrive.data.remote.protocol

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
/**
 * Encoder/decoder for TeleDrive's structured Telegram channel message format.
 */
object CaptionProtocol {
    const val MAX_CAPTION_LENGTH = 1024
    const val MAX_TITLE_LENGTH = 96
    const val MAX_TAG_LENGTH = 48
    const val SPLIT_PART_SIZE_BYTES = 512L * 1024L * 1024L // 512 MiB
    const val DETAILS_LABEL = "TeleDrive metadata"

    const val KIND_DRIVE = "tddrive1"
    const val KIND_FOLDER = "tdfolder1"
    const val KIND_ALBUM = "tdalbum1"
    const val KIND_FILE = "tdfile1"
    const val KIND_PART = "tdpart1"
    const val KIND_INDEX = "tdindex1"

    val KNOWN_KINDS = setOf(KIND_DRIVE, KIND_FOLDER, KIND_ALBUM, KIND_FILE, KIND_PART, KIND_INDEX)

    private val DIRECTION_MARKS = setOf(
        '\u200E', '\u200F', '\u2028', '\u2029', '\u202A', '\u202B', '\u202C', '\u202D', '\u202E',
        '\u0333', '\u033F', '\u030A', '\uFEFF',
    )

    private val ESCAPED_CHARS = setOf('%', ';', '#', '@', '$')

    enum class SpanType {
        BOLD,
        EXPANDABLE_QUOTE,
        SPOILER,
    }

    data class CaptionSpan(
        val offsetUtf16: Int,
        val lengthUtf16: Int,
        val type: SpanType,
    )

    data class FormattedCaption(
        val text: String,
        val spans: List<CaptionSpan>,
    )

    sealed class ParsedRecord {
        data class Drive(
            val id: String,
            val indexMessageId: Long?,
            val extra: Map<String, String>,
        ) : ParsedRecord()

        data class Folder(
            val id: String,
            val name: String,
            val parentId: String?,
            val starred: Boolean,
            val noPhotos: Boolean,
            val isPrivate: Boolean,
            val trashedAt: Long?,
            val addedAt: Long,
            val changedAt: Long,
            val extra: Map<String, String>,
        ) : ParsedRecord()

        data class Album(
            val id: String,
            val name: String,
            val addedAt: Long,
            val changedAt: Long,
            val extra: Map<String, String>,
        ) : ParsedRecord()

        data class File(
            val id: String,
            val name: String,
            val folderId: String?,
            val mimeType: String,
            val sizeBytes: Long,
            val partCount: Int,
            val partNumber: Int?, // 1-based; only present on later parts when first part missing
            val starred: Boolean,
            val noPhotos: Boolean,
            val isPrivate: Boolean,
            val takenAt: Long?,
            val trashedAt: Long?,
            val albumIds: List<String>,
            val durationSec: Int?,
            val replacedBy: String?,
            val originalSizeBytes: Long?,
            val addedAt: Long,
            val changedAt: Long,
            val extra: Map<String, String>,
        ) : ParsedRecord()

        data class Part(
            val fileId: String,
            val partNumber: Int, // 1-based, >= 2
            val partCount: Int,
            val totalSizeBytes: Long,
            val extra: Map<String, String>,
        ) : ParsedRecord()

        data class Index(
            val driveId: String?,
            val updatedAt: Long?,
            val fingerprint: String?,
            val extra: Map<String, String>,
        ) : ParsedRecord()
    }

    fun escapeValue(raw: String, escapeComma: Boolean = false): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            val mustEscape = ch in ESCAPED_CHARS ||
                ch in DIRECTION_MARKS ||
                ch.code < 0x20 ||
                ch.code == 0x7F ||
                (escapeComma && ch == ',')
            if (mustEscape) {
                val bytes = ch.toString().toByteArray(Charsets.UTF_8)
                for (b in bytes) {
                    sb.append('%')
                    sb.append(((b.toInt() and 0xFF)).toString(16).uppercase().padStart(2, '0'))
                }
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun unescapeValue(encoded: String): String {
        val out = java.io.ByteArrayOutputStream(encoded.length)
        var i = 0
        while (i < encoded.length) {
            if (encoded[i] == '%' && i + 2 < encoded.length) {
                val high = Character.digit(encoded[i + 1], 16)
                val low = Character.digit(encoded[i + 2], 16)
                if (high >= 0 && low >= 0) {
                    out.write(high * 16 + low)
                    i += 3
                    continue
                }
            }
            // Whole code points: encoding half of a surrogate pair turns emoji into "??".
            val codePoint = encoded.codePointAt(i)
            out.write(String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8))
            i += Character.charCount(codePoint)
        }
        return out.toString("UTF-8")
    }

    fun toHashtag(name: String, fallbackId: String = "item"): String {
        val cleaned = buildString {
            var lastUnderscore = false
            for (ch in name.trim()) {
                when {
                    ch.isLetterOrDigit() -> {
                        append(ch)
                        lastUnderscore = false
                    }
                    ch.isWhitespace() || ch == '-' || ch == '_' -> {
                        if (isNotEmpty() && !lastUnderscore) {
                            append('_')
                            lastUnderscore = true
                        }
                    }
                }
            }
        }.trim('_')
        val hasLetter = cleaned.any { it.isLetter() }
        val body = if (hasLetter) cleaned else "folder_${fallbackId.take(6)}"
        return "#${body.take(MAX_TAG_LENGTH)}"
    }

    fun partFileName(originalName: String, partNumber: Int): String {
        return "$originalName.${partNumber.toString().padStart(3, '0')}"
    }

    fun baseNameFromPart(partFileName: String): String {
        return partFileName.replace(Regex("\\.\\d{3}$"), "")
    }

    private fun buildDetailsLine(
        kind: String,
        fields: List<Pair<String, String>>,
        extra: Map<String, String> = emptyMap(),
    ): String {
        val knownKeys = fields.map { it.first }.toSet()
        val parts = mutableListOf(kind)
        // Preserve unknown fields from newer versions first, untouched
        extra.forEach { (k, v) ->
            if (k !in knownKeys && k.isNotBlank()) {
                parts.add("$k=$v")
            }
        }
        fields.forEach { (k, v) ->
            parts.add("$k=$v")
        }
        return parts.joinToString(";")
    }

    private fun formatMessage(
        title: String,
        tagsLine: String?,
        notesLine: String?,
        detailsLine: String,
    ): FormattedCaption {
        var currentTitle = title.take(MAX_TITLE_LENGTH).let {
            if (title.length > MAX_TITLE_LENGTH) it.dropLast(1) + "…" else it
        }
        var currentTags = tagsLine?.takeIf { it.isNotBlank() }
        var currentNotes = notesLine?.takeIf { it.isNotBlank() }

        fun compose(t: String, tags: String?, notes: String?): String {
            return buildString {
                append(t)
                if (!tags.isNullOrBlank()) {
                    append('\n')
                    append(tags)
                }
                if (!notes.isNullOrBlank()) {
                    append('\n')
                    append(notes)
                }
                append('\n')
                append(DETAILS_LABEL)
                append('\n')
                append(detailsLine)
            }
        }

        // Enforce 1024-char limit: drop notes first, then tags, then shorten title. Details never cut.
        var full = compose(currentTitle, currentTags, currentNotes)
        if (full.length > MAX_CAPTION_LENGTH && currentNotes != null) {
            currentNotes = null
            full = compose(currentTitle, currentTags, null)
        }
        if (full.length > MAX_CAPTION_LENGTH && currentTags != null) {
            currentTags = null
            full = compose(currentTitle, null, null)
        }
        if (full.length > MAX_CAPTION_LENGTH) {
            val overhead = compose("", null, null).length
            val allowedTitle = (MAX_CAPTION_LENGTH - overhead).coerceAtLeast(1)
            currentTitle = if (currentTitle.length > allowedTitle && allowedTitle > 1) {
                currentTitle.take(allowedTitle - 1) + "…"
            } else {
                currentTitle.take(allowedTitle)
            }
            full = compose(currentTitle, null, null)
        }

        val spans = mutableListOf<CaptionSpan>()
        if (currentTitle.isNotEmpty()) {
            spans.add(CaptionSpan(0, currentTitle.length, SpanType.BOLD))
        }
        val quotePrefix = "\n$DETAILS_LABEL\n"
        val detailsIdx = full.lastIndexOf(quotePrefix)
        if (detailsIdx >= 0) {
            val quoteStart = detailsIdx + 1
            val quoteLen = full.length - quoteStart
            spans.add(CaptionSpan(quoteStart, quoteLen, SpanType.EXPANDABLE_QUOTE))
            val spoilerStart = quoteStart + DETAILS_LABEL.length + 1
            val spoilerLen = full.length - spoilerStart
            if (spoilerLen > 0) {
                spans.add(CaptionSpan(spoilerStart, spoilerLen, SpanType.SPOILER))
            }
        }
        return FormattedCaption(full, spans)
    }

    fun encodeDrive(driveId: String, indexMessageId: Long? = null, extra: Map<String, String> = emptyMap()): FormattedCaption {
        val fields = mutableListOf("id" to escapeValue(driveId))
        if (indexMessageId != null && indexMessageId > 0L) {
            fields.add("idx" to indexMessageId.toString())
        }
        val details = buildDetailsLine(KIND_DRIVE, fields, extra)
        return formatMessage(
            title = "TeleDrive",
            tagsLine = null,
            notesLine = "Your private Telegram cloud drive. Do not delete this message.",
            detailsLine = details,
        )
    }

    fun encodeFolder(
        folder: DriveFolder,
        parentName: String? = null,
    ): FormattedCaption {
        val fields = mutableListOf(
            "id" to escapeValue(folder.id),
            "name" to escapeValue(folder.name),
        )
        folder.parentId?.let { fields.add("parent" to escapeValue(it)) }
        if (folder.starred) fields.add("star" to "1")
        if (folder.noPhotos) fields.add("nophotos" to "1")
        if (folder.isPrivate) fields.add("private" to "1")
        folder.trashedAt?.let { fields.add("trashed" to it.toString()) }
        fields.add("added" to folder.addedAt.toString())
        fields.add("changed" to folder.changedAt.toString())

        val tags = buildList {
            add(toHashtag(folder.name, folder.id))
            if (!parentName.isNullOrBlank()) {
                add("· in ${toHashtag(parentName, folder.parentId ?: "root")}")
            }
            if (folder.starred) add("#starred")
            if (folder.trashedAt != null) add("#trash")
        }.joinToString(" ")

        return formatMessage(
            title = "\uD83D\uDCC1 ${folder.name}",
            tagsLine = tags,
            notesLine = if (folder.isPrivate) "Private folder" else null,
            detailsLine = buildDetailsLine(KIND_FOLDER, fields, folder.extra),
        )
    }

    fun encodeAlbum(album: DriveAlbum): FormattedCaption {
        val fields = listOf(
            "id" to escapeValue(album.id),
            "name" to escapeValue(album.name),
            "added" to album.addedAt.toString(),
            "changed" to album.changedAt.toString(),
        )
        return formatMessage(
            title = "\uD83D\uDDBC ${album.name}",
            tagsLine = toHashtag(album.name, album.id),
            notesLine = "Album",
            detailsLine = buildDetailsLine(KIND_ALBUM, fields, album.extra),
        )
    }

    fun encodeFile(
        file: DriveFile,
        folderName: String? = null,
    ): FormattedCaption {
        val fields = mutableListOf(
            "id" to escapeValue(file.id),
            "name" to escapeValue(file.name),
        )
        file.folderId?.let { fields.add("folder" to escapeValue(it)) }
        fields.add("type" to escapeValue(file.mimeType))
        fields.add("size" to file.sizeBytes.toString())
        if (file.partCount > 1) fields.add("parts" to file.partCount.toString())
        if (file.starred) fields.add("star" to "1")
        if (file.noPhotos) fields.add("nophotos" to "1")
        if (file.isPrivate) fields.add("private" to "1")
        file.takenAt?.let { fields.add("taken" to it.toString()) }
        file.trashedAt?.let { fields.add("trashed" to it.toString()) }
        if (file.albumIds.isNotEmpty()) {
            fields.add("albums" to file.albumIds.joinToString(",") { escapeValue(it, escapeComma = true) })
        }
        file.durationSec?.let { fields.add("length" to it.toString()) }
        file.replacedBy?.let { fields.add("replacedby" to escapeValue(it)) }
        file.originalSizeBytes?.let { fields.add("original" to it.toString()) }
        fields.add("added" to file.addedAt.toString())
        fields.add("changed" to file.changedAt.toString())

        val tags = buildList {
            if (!folderName.isNullOrBlank()) add(toHashtag(folderName, file.folderId ?: "root"))
            if (file.starred) add("#starred")
            if (file.trashedAt != null) add("#trash")
        }.joinToString(" ").ifBlank { null }

        val notes = buildList {
            if (file.partCount > 1) add("Part 1 of ${file.partCount}")
            if (file.originalSizeBytes != null) add("Reduced size for now. Full quality comes later")
        }.joinToString(" · ").ifBlank { null }

        return formatMessage(
            title = file.name,
            tagsLine = tags,
            notesLine = notes,
            detailsLine = buildDetailsLine(KIND_FILE, fields, file.extra),
        )
    }

    fun encodePart(
        fileId: String,
        fileName: String,
        partNumber: Int, // 1-based, >= 2
        partCount: Int,
        totalSizeBytes: Long,
    ): FormattedCaption {
        val fields = listOf(
            "file" to escapeValue(fileId),
            "part" to partNumber.toString(),
            "parts" to partCount.toString(),
            "size" to totalSizeBytes.toString(),
        )
        return formatMessage(
            title = partFileName(fileName, partNumber),
            tagsLine = null,
            notesLine = "Part $partNumber of $partCount",
            detailsLine = buildDetailsLine(KIND_PART, fields),
        )
    }

    fun encodeIndex(
        driveId: String,
        updatedAt: Long = System.currentTimeMillis(),
        fingerprint: String = "",
    ): FormattedCaption {
        val fields = mutableListOf(
            "drive" to escapeValue(driveId),
            "updated" to updatedAt.toString(),
        )
        if (fingerprint.isNotBlank()) {
            fields.add("fp" to escapeValue(fingerprint))
        }
        return formatMessage(
            title = "teledrive-index.json.gz",
            tagsLine = null,
            notesLine = "Fast index snapshot for this drive",
            detailsLine = buildDetailsLine(KIND_INDEX, fields),
        )
    }

    fun parse(text: String?): ParsedRecord? {
        if (text.isNullOrBlank()) return null
        val line = text.lineSequence()
            .map { it.trim() }
            .lastOrNull { candidate ->
                val kind = candidate.substringBefore(';')
                kind in KNOWN_KINDS
            } ?: return null

        val tokens = line.split(';')
        val kind = tokens.first()
        val rawMap = LinkedHashMap<String, String>()
        for (i in 1 until tokens.size) {
            val token = tokens[i]
            val eqIdx = token.indexOf('=')
            if (eqIdx > 0) {
                val k = token.substring(0, eqIdx)
                val v = token.substring(eqIdx + 1)
                rawMap[k] = v
            }
        }

        val now = System.currentTimeMillis()
        return when (kind) {
            KIND_DRIVE -> {
                val id = rawMap["id"]?.let(::unescapeValue) ?: return null
                val known = setOf("id", "idx")
                ParsedRecord.Drive(
                    id = id,
                    indexMessageId = rawMap["idx"]?.toLongOrNull(),
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            KIND_FOLDER -> {
                val id = rawMap["id"]?.let(::unescapeValue) ?: return null
                val name = rawMap["name"]?.let(::unescapeValue) ?: return null
                val known = setOf("id", "name", "parent", "star", "nophotos", "private", "trashed", "added", "changed")
                ParsedRecord.Folder(
                    id = id,
                    name = name,
                    parentId = rawMap["parent"]?.let(::unescapeValue)?.takeIf { it.isNotBlank() },
                    starred = rawMap["star"] == "1",
                    noPhotos = rawMap["nophotos"] == "1",
                    isPrivate = rawMap["private"] == "1",
                    trashedAt = rawMap["trashed"]?.toLongOrNull(),
                    addedAt = rawMap["added"]?.toLongOrNull() ?: now,
                    changedAt = rawMap["changed"]?.toLongOrNull() ?: now,
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            KIND_ALBUM -> {
                val id = rawMap["id"]?.let(::unescapeValue) ?: return null
                val name = rawMap["name"]?.let(::unescapeValue) ?: return null
                val known = setOf("id", "name", "added", "changed")
                ParsedRecord.Album(
                    id = id,
                    name = name,
                    addedAt = rawMap["added"]?.toLongOrNull() ?: now,
                    changedAt = rawMap["changed"]?.toLongOrNull() ?: now,
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            KIND_FILE -> {
                val id = rawMap["id"]?.let(::unescapeValue) ?: return null
                val name = rawMap["name"]?.let(::unescapeValue) ?: return null
                val known = setOf(
                    "id", "name", "folder", "type", "size", "parts", "part", "star",
                    "nophotos", "private", "taken", "trashed", "albums", "length",
                    "replacedby", "original", "added", "changed",
                )
                val albums = rawMap["albums"]
                    ?.takeIf { it.isNotBlank() }
                    ?.split(',')
                    ?.map(::unescapeValue)
                    ?.filter { it.isNotBlank() }
                    ?: emptyList()
                ParsedRecord.File(
                    id = id,
                    name = name,
                    folderId = rawMap["folder"]?.let(::unescapeValue)?.takeIf { it.isNotBlank() },
                    mimeType = rawMap["type"]?.let(::unescapeValue)?.ifBlank { "application/octet-stream" }
                        ?: "application/octet-stream",
                    sizeBytes = rawMap["size"]?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L,
                    partCount = rawMap["parts"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                    partNumber = rawMap["part"]?.toIntOrNull(),
                    starred = rawMap["star"] == "1",
                    noPhotos = rawMap["nophotos"] == "1",
                    isPrivate = rawMap["private"] == "1",
                    takenAt = rawMap["taken"]?.toLongOrNull(),
                    trashedAt = rawMap["trashed"]?.toLongOrNull(),
                    albumIds = albums,
                    durationSec = rawMap["length"]?.toIntOrNull(),
                    replacedBy = rawMap["replacedby"]?.let(::unescapeValue)?.takeIf { it.isNotBlank() },
                    originalSizeBytes = rawMap["original"]?.toLongOrNull(),
                    addedAt = rawMap["added"]?.toLongOrNull() ?: now,
                    changedAt = rawMap["changed"]?.toLongOrNull() ?: now,
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            KIND_PART -> {
                val fileId = rawMap["file"]?.let(::unescapeValue) ?: return null
                val part = rawMap["part"]?.toIntOrNull() ?: return null
                val parts = rawMap["parts"]?.toIntOrNull() ?: part
                val size = rawMap["size"]?.toLongOrNull() ?: 0L
                val known = setOf("file", "part", "parts", "size")
                ParsedRecord.Part(
                    fileId = fileId,
                    partNumber = part,
                    partCount = parts,
                    totalSizeBytes = size,
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            KIND_INDEX -> {
                val known = setOf("drive", "updated", "fp")
                ParsedRecord.Index(
                    driveId = rawMap["drive"]?.let(::unescapeValue),
                    updatedAt = rawMap["updated"]?.toLongOrNull(),
                    fingerprint = rawMap["fp"]?.let(::unescapeValue),
                    extra = rawMap.filterKeys { it !in known },
                )
            }
            else -> null
        }
    }
}
