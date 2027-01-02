package io.aravind9643.teledrive.data.remote.protocol

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFilePart
import io.aravind9643.teledrive.data.model.DriveFolder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IndexSnapshotTest {

    @Test
    fun gzipEncodeDecodeRoundTrip() {
        val folders = listOf(DriveFolder(id = "f1", name = "Work", messageId = 10L))
        val albums = listOf(DriveAlbum(id = "a1", name = "Vacation", messageId = 11L))
        val files = listOf(
            DriveFile(
                id = "doc1",
                name = "Report.pdf",
                folderId = "f1",
                mimeType = "application/pdf",
                sizeBytes = 500_000L,
                messageId = 12L,
                starred = true,
                albumIds = listOf("a1"),
            ),
        )
        val parts = mapOf("doc1" to listOf(DriveFilePart("doc1", 0, 12L, 500_000L)))

        val bytes = IndexSnapshot.encodeGzip(folders, albums, files, parts)
        assertTrue(bytes.isNotEmpty())
        val fp = IndexSnapshot.fingerprint(bytes)
        assertEquals(16, fp.length)

        val decoded = IndexSnapshot.decodeGzip(bytes)
        assertNotNull(decoded)
        assertEquals(2, decoded!!.format)
        assertEquals(1, decoded.folders.size)
        assertEquals("Work", decoded.folders.first().n)
        assertEquals(1, decoded.albums.size)
        assertEquals("Vacation", decoded.albums.first().n)
        assertEquals(1, decoded.files.size)
        assertEquals("Report.pdf", decoded.files.first().n)
        assertEquals(true, decoded.files.first().st)
        assertEquals(listOf("a1"), decoded.files.first().al)
    }
}
