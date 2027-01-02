package io.aravind9643.teledrive.data.remote.telegram

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFilePart
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol.ParsedRecord
import org.drinkless.tdlib.TdApi

/** What one channel message says about the drive. */
sealed interface DriveRecord {
    data class Marker(val driveId: String, val indexMessageId: Long) : DriveRecord
    data class Folder(val folder: DriveFolder) : DriveRecord
    data class Album(val album: DriveAlbum) : DriveRecord
    data class File(val file: DriveFile, val firstPart: DriveFilePart) : DriveRecord
    data class Part(val part: DriveFilePart) : DriveRecord
}

/** The media in a message, whichever kind Telegram filed it as. */
class MediaContent(
    val file: TdApi.File,
    val thumbnail: TdApi.File?,
    val name: String,
    val mimeType: String,
    val caption: String,
    val durationSec: Int? = null,
)

object MessageCodec {
    fun media(message: TdApi.Message): MediaContent? = when (val c = message.content) {
        is TdApi.MessageDocument -> MediaContent(
            c.document.document, c.document.thumbnail?.file,
            c.document.fileName.orEmpty().ifBlank { "Document ${message.id}" },
            c.document.mimeType.orEmpty().ifBlank { "application/octet-stream" },
            c.caption?.text.orEmpty(),
        )
        is TdApi.MessagePhoto -> c.photo.sizes.maxByOrNull { it.width * it.height }?.let { best ->
            MediaContent(
                best.photo, c.photo.sizes.filter { it.width >= 300 }.minByOrNull { it.width }?.photo,
                "Photo ${message.id}.jpg", "image/jpeg", c.caption?.text.orEmpty(),
            )
        }
        is TdApi.MessageVideo -> MediaContent(
            c.video.video, c.video.thumbnail?.file,
            c.video.fileName.orEmpty().ifBlank { "Video ${message.id}.mp4" },
            c.video.mimeType.orEmpty().ifBlank { "video/mp4" }, c.caption?.text.orEmpty(), c.video.duration,
        )
        is TdApi.MessageAnimation -> MediaContent(
            c.animation.animation, c.animation.thumbnail?.file,
            c.animation.fileName.orEmpty().ifBlank { "Animation ${message.id}.mp4" },
            c.animation.mimeType.orEmpty().ifBlank { "video/mp4" }, c.caption?.text.orEmpty(), c.animation.duration,
        )
        is TdApi.MessageAudio -> MediaContent(
            c.audio.audio, c.audio.albumCoverThumbnail?.file,
            c.audio.fileName.orEmpty().ifBlank { "Audio ${message.id}.mp3" },
            c.audio.mimeType.orEmpty().ifBlank { "audio/mpeg" }, c.caption?.text.orEmpty(), c.audio.duration,
        )
        is TdApi.MessageVoiceNote -> MediaContent(
            c.voiceNote.voice, null, "Voice ${message.id}.ogg", "audio/ogg", c.caption?.text.orEmpty(), c.voiceNote.duration,
        )
        else -> null
    }

    fun decode(message: TdApi.Message): DriveRecord? {
        // A message still on its way out has a temporary id that never appears again.
        if (message.sendingState != null) return null
        (message.content as? TdApi.MessageText)?.let { return decodeText(message.id, it.text.text) }

        val media = media(message) ?: return null
        val size = media.file.size.takeIf { it > 0 } ?: media.file.expectedSize
        return when (val record = CaptionProtocol.parse(media.caption)) {
            is ParsedRecord.Index -> null
            is ParsedRecord.Part -> DriveRecord.Part(
                DriveFilePart(record.fileId, (record.partNumber - 1).coerceAtLeast(1), message.id, size),
            )
            is ParsedRecord.File -> DriveRecord.File(
                DriveFile(
                    id = record.id,
                    name = record.name,
                    folderId = record.folderId,
                    mimeType = record.mimeType,
                    sizeBytes = record.sizeBytes.takeIf { it > 0 } ?: size,
                    partCount = record.partCount,
                    messageId = message.id,
                    starred = record.starred,
                    noPhotos = record.noPhotos,
                    isPrivate = record.isPrivate,
                    takenAt = record.takenAt,
                    trashedAt = record.trashedAt,
                    albumIds = record.albumIds,
                    durationSec = record.durationSec ?: media.durationSec,
                    replacedBy = record.replacedBy,
                    originalSizeBytes = record.originalSizeBytes,
                    addedAt = record.addedAt,
                    changedAt = record.changedAt,
                    extra = record.extra,
                ),
                DriveFilePart(record.id, 0, message.id, size),
            )
            // Sent or forwarded into the channel from another Telegram app.
            else -> {
                val at = message.date * 1000L
                val id = "fwd_${message.id}"
                DriveRecord.File(
                    DriveFile(
                        id = id,
                        name = media.name,
                        mimeType = media.mimeType,
                        sizeBytes = size,
                        messageId = message.id,
                        durationSec = media.durationSec,
                        adopted = true,
                        addedAt = at,
                        changedAt = at,
                    ),
                    DriveFilePart(id, 0, message.id, size),
                )
            }
        }
    }

    private fun decodeText(messageId: Long, text: String): DriveRecord? = when (val r = CaptionProtocol.parse(text)) {
        is ParsedRecord.Drive -> DriveRecord.Marker(r.id, r.indexMessageId ?: 0L)
        is ParsedRecord.Folder -> DriveRecord.Folder(
            DriveFolder(
                id = r.id, name = r.name, parentId = r.parentId, messageId = messageId, starred = r.starred,
                noPhotos = r.noPhotos, isPrivate = r.isPrivate, trashedAt = r.trashedAt,
                addedAt = r.addedAt, changedAt = r.changedAt, extra = r.extra,
            ),
        )
        is ParsedRecord.Album -> DriveRecord.Album(
            DriveAlbum(r.id, r.name, messageId, r.addedAt, r.changedAt, r.extra),
        )
        else -> null
    }

    fun format(caption: CaptionProtocol.FormattedCaption) = TdApi.FormattedText(
        caption.text,
        caption.spans.map { span ->
            val type = when (span.type) {
                CaptionProtocol.SpanType.BOLD -> TdApi.TextEntityTypeBold()
                CaptionProtocol.SpanType.EXPANDABLE_QUOTE -> TdApi.TextEntityTypeExpandableBlockQuote()
                CaptionProtocol.SpanType.SPOILER -> TdApi.TextEntityTypeSpoiler()
            }
            TdApi.TextEntity(span.offsetUtf16, span.lengthUtf16, type)
        }.toTypedArray(),
    )

    fun text(caption: CaptionProtocol.FormattedCaption) =
        TdApi.InputMessageText(format(caption), TdApi.LinkPreviewOptions(true, "", false, false, false), false)
}
