package io.aravind9643.teledrive.data.remote.protocol

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionProtocolTest {

    @Test
    fun escapeAndUnescapeSpecialCharacters() {
        val original = "Q3; 100% #final @alice \$50\nline2\u200E"
        val escaped = CaptionProtocol.escapeValue(original)
        assertTrue(!escaped.contains(';'))
        assertTrue(!escaped.contains('#'))
        assertTrue(!escaped.contains('@'))
        assertTrue(!escaped.contains('$'))
        assertTrue(!escaped.contains('\n'))
        assertEquals(original, CaptionProtocol.unescapeValue(escaped))
    }

    @Test
    fun fileEncodeDecodeRoundTripPreservesFieldsAndExtra() {
        val file = DriveFile(
            id = "file_abc123",
            name = "Q3; 100% #final.pdf",
            folderId = "fld_1",
            mimeType = "application/pdf",
            sizeBytes = 2_345_678L,
            partCount = 2,
            starred = true,
            noPhotos = true,
            isPrivate = true,
            takenAt = 1_700_000_000_000L,
            albumIds = listOf("alb1", "alb,2"),
            durationSec = 42,
            addedAt = 1_700_000_100_000L,
            changedAt = 1_700_000_200_000L,
            extra = mapOf("futureflag" to "v9"),
        )
        val caption = CaptionProtocol.encodeFile(file, folderName = "Tax returns 2026")
        assertTrue(caption.text.length <= CaptionProtocol.MAX_CAPTION_LENGTH)
        assertTrue(caption.text.contains("#Tax_returns_2026"))
        assertTrue(caption.text.contains("#starred"))
        assertTrue(caption.spans.any { it.type == CaptionProtocol.SpanType.BOLD })
        assertTrue(caption.spans.any { it.type == CaptionProtocol.SpanType.EXPANDABLE_QUOTE })
        assertTrue(caption.spans.any { it.type == CaptionProtocol.SpanType.SPOILER })

        val parsed = CaptionProtocol.parse(caption.text) as? CaptionProtocol.ParsedRecord.File
        assertNotNull(parsed)
        assertEquals(file.id, parsed!!.id)
        assertEquals(file.name, parsed.name)
        assertEquals(file.folderId, parsed.folderId)
        assertEquals(file.mimeType, parsed.mimeType)
        assertEquals(file.sizeBytes, parsed.sizeBytes)
        assertEquals(file.partCount, parsed.partCount)
        assertEquals(true, parsed.starred)
        assertEquals(true, parsed.noPhotos)
        assertEquals(true, parsed.isPrivate)
        assertEquals(file.albumIds, parsed.albumIds)
        assertEquals(42, parsed.durationSec)
        assertEquals("v9", parsed.extra["futureflag"])
    }

    @Test
    fun folderEncodeDecodeRoundTrip() {
        val folder = DriveFolder(
            id = "fld_42",
            name = "Invoices & Receipts",
            parentId = "root_sub",
            starred = true,
            isPrivate = true,
            addedAt = 1_700_000_000_000L,
            changedAt = 1_700_000_005_000L,
        )
        val caption = CaptionProtocol.encodeFolder(folder, parentName = "Finance")
        val parsed = CaptionProtocol.parse(caption.text) as? CaptionProtocol.ParsedRecord.Folder
        assertNotNull(parsed)
        assertEquals(folder.id, parsed!!.id)
        assertEquals(folder.name, parsed.name)
        assertEquals(folder.parentId, parsed.parentId)
        assertEquals(true, parsed.starred)
        assertEquals(true, parsed.isPrivate)
    }

    @Test
    fun albumAndPartAndDriveRoundTrip() {
        val drive = CaptionProtocol.encodeDrive("drv_99", indexMessageId = 777L)
        val parsedDrive = CaptionProtocol.parse(drive.text) as? CaptionProtocol.ParsedRecord.Drive
        assertEquals("drv_99", parsedDrive?.id)
        assertEquals(777L, parsedDrive?.indexMessageId)

        val album = DriveAlbum("alb_1", "Summer Trip", addedAt = 10L, changedAt = 20L)
        val parsedAlbum = CaptionProtocol.parse(CaptionProtocol.encodeAlbum(album).text) as? CaptionProtocol.ParsedRecord.Album
        assertEquals("alb_1", parsedAlbum?.id)
        assertEquals("Summer Trip", parsedAlbum?.name)

        val part = CaptionProtocol.encodePart("file_1", "movie.mkv", partNumber = 2, partCount = 4, totalSizeBytes = 2_000_000_000L)
        val parsedPart = CaptionProtocol.parse(part.text) as? CaptionProtocol.ParsedRecord.Part
        assertEquals("file_1", parsedPart?.fileId)
        assertEquals(2, parsedPart?.partNumber)
        assertEquals(4, parsedPart?.partCount)
    }

    @Test
    fun hashtagsAndPartNamesFollowVaultRules() {
        assertEquals("#Tax_returns_2026", CaptionProtocol.toHashtag("Tax returns 2026"))
        assertEquals("#folder_123456", CaptionProtocol.toHashtag("🎉 2026", fallbackId = "12345678"))
        assertEquals("movie.mkv.001", CaptionProtocol.partFileName("movie.mkv", 1))
        assertEquals("movie.mkv.012", CaptionProtocol.partFileName("movie.mkv", 12))
        assertEquals("movie.mkv", CaptionProtocol.baseNameFromPart("movie.mkv.003"))
    }
}
