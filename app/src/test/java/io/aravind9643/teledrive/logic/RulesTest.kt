package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.app.toggleBucket
import io.aravind9643.teledrive.data.local.BackupRecordEntity
import io.aravind9643.teledrive.data.local.phone.LocalMedia
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol.ParsedRecord
import io.aravind9643.teledrive.data.repository.backup.BackupPlanner
import io.aravind9643.teledrive.data.repository.backup.TakeoutImporter
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.feature.search.search
import io.aravind9643.teledrive.util.Formatters
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class RulesTest {
    private fun photo(id: Long, name: String = "p$id.jpg", size: Long = 10) = LocalMedia(id, Uri.parse("content://media/$id"), name, size, id, "cam", "Camera")
    private fun record(id: Long, file: String, verified: Boolean) = BackupRecordEntity("content://media/$id", id, "p$id.jpg", 10, id, "cam", file, verified = verified)
    private fun remote(id: String, name: String, trashed: Boolean = false) = DriveFile(id, name, sizeBytes = 10, messageId = 5, trashedAt = if (trashed) 1L else null)

    @Test fun `file names keep emoji and accents through a caption`() {
        for (name in listOf("👨‍👩‍👧 trip.jpg", "Résumé, final.pdf", "100% \"done\" \\ 😀😀.txt", "日本語.txt")) {
            val parsed = CaptionProtocol.parse(CaptionProtocol.encodeFile(DriveFile("id", name), null).text) as ParsedRecord.File
            assertEquals(name, parsed.name)
        }
    }

    @Test fun `private and trashed folders hide everything beneath them`() {
        val drive = DriveSnapshot(
            folders = listOf(DriveFolder("secret", "s", isPrivate = true), DriveFolder("deep", "d", parentId = "secret"), DriveFolder("bin", "b", trashedAt = 1), DriveFolder("ok", "o")),
            files = listOf(DriveFile("1", "a.jpg", "deep"), DriveFile("2", "b.jpg", "bin"), DriveFile("3", "c.jpg", "ok"), DriveFile("4", "d.jpg", "lost")),
        )
        assertEquals(setOf("3", "4"), drive.visibleFiles.map { it.id }.toSet())
        assertEquals(setOf("3", "4"), drive.timeline.map { it.id }.toSet())
        assertEquals(listOf("ok"), drive.visibleFolders.map { it.id })
        assertEquals(listOf("4"), drive.filesIn(null).map { it.id })
        assertTrue(search(drive, "a.jpg", null).second.isEmpty())
    }

    @Test fun `folders that contain each other don't hang the app`() {
        val drive = DriveSnapshot(listOf(DriveFolder("a", "a", "b"), DriveFolder("b", "b", "a")), listOf(DriveFile("f", "f.txt", "a")))
        assertEquals(1, drive.visibleFiles.size)
        assertEquals(setOf("a", "b"), drive.branch("a"))
        assertEquals(2, drive.path("a").size)
    }

    @Test fun `backup skips what is done, claims what is there and drops false records`() {
        val plan = BackupPlanner.plan(
            media = listOf(photo(1), photo(2), photo(3), photo(4)),
            records = listOf(record(1, "gone", verified = true), record(2, "never", verified = false)),
            driveFiles = listOf(remote("three", "p3.jpg")),
            inQueue = setOf("content://media/4"),
        )
        assertEquals(listOf(2L), plan.upload.map { it.id })
        assertEquals(listOf("three"), plan.recognised.map { it.driveFileId })
        assertEquals(listOf("content://media/2"), plan.stale.map { it.localUri })
    }

    @Test fun `only photos confirmed, present and unchanged may be removed`() {
        val removable = BackupPlanner.removable(
            media = listOf(photo(1), photo(2), photo(3), photo(4, size = 99), photo(5)),
            records = listOf(record(1, "a", true), record(2, "b", false), record(3, "c", true), record(4, "d", true)),
            driveFiles = listOf(remote("a", "p1.jpg"), remote("b", "p2.jpg"), remote("c", "p3.jpg", trashed = true), remote("d", "p4.jpg")),
        )
        assertEquals(listOf(1L), removable.map { it.media.id })
    }

    @Test fun `takeout sidecars find their photo and date`() {
        assertEquals("A/x.jpg", TakeoutImporter.sidecarTarget("A/x.jpg.json"))
        assertEquals("A/x.jpg", TakeoutImporter.sidecarTarget("A/x.jpg.supplemental-metadata.json"))
        assertEquals("A/x.jpg", TakeoutImporter.sidecarTarget("A/x.jpg.supplemental-me.json"))
        assertEquals(1_500_000_000_000, TakeoutImporter.takenAt("""{"photoTakenTime":{"timestamp":"1500000000"}}"""))
        assertNull(TakeoutImporter.takenAt("""{"title":"Album"}"""))
    }

    @Test fun `unticking works from the all state and one folder always stays`() {
        val all = setOf("a", "b", "c")
        assertEquals(setOf("b", "c"), toggleBucket(emptySet(), all, "a"))
        assertEquals(emptySet<String>(), toggleBucket(setOf("b", "c"), all, "a"))
        assertEquals(setOf("a"), toggleBucket(setOf("a"), all, "a"))
    }

    @Test fun `search understands months`() {
        val zone = ZoneId.systemDefault()
        fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = at(2026, 3, 10)
        assertEquals(at(2025, 12, 1), Formatters.parseDateRange("dec", now)!!.first)
        assertEquals(at(2026, 3, 1), Formatters.parseDateRange("March", now)!!.first)
        assertEquals(at(2024, 3, 1) - 1, Formatters.parseDateRange("feb 2024", now)!!.second)
        assertNull(Formatters.parseDateRange("my notes", now))
        val drive = DriveSnapshot(files = listOf(DriveFile("1", "a.jpg", takenAt = at(2024, 2, 5)), DriveFile("2", "b.jpg", takenAt = at(2024, 5, 5))))
        assertEquals(listOf("1"), search(drive, "feb 2024", FileKind.IMAGE).second.map { it.id })
    }
}
