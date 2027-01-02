package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.feature.activity.moving
import io.aravind9643.teledrive.feature.timeline.mediaGroups
import io.aravind9643.teledrive.feature.timeline.onThisDay
import io.aravind9643.teledrive.feature.viewer.skipFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PhotoGroupsTest {
    private fun at(year: Int, month: Int, day: Int, hour: Int = 12) = LocalDateTime.of(year, month, day, hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun photo(id: String, taken: Long) = DriveFile(id, "$id.jpg", mimeType = "image/jpeg", takenAt = taken)
    private val now = at(2026, 3, 2)

    @Test fun `days are named and each month is announced once`() {
        val files = listOf(photo("a", now), photo("b", at(2026, 3, 2, 1)), photo("c", at(2026, 3, 1)), photo("d", at(2026, 2, 27)), photo("e", at(2025, 2, 27)))
        val groups = mediaGroups(files, byDay = true, now)
        assertEquals(listOf(2, 1, 1, 1), groups.map { it.files.size })
        assertEquals(listOf("Today", "Yesterday"), groups.take(2).map { it.title })
        assertEquals(listOf(true, false, true, true), groups.map { it.month != null })
        // A list keyed by title can't hold the same one twice.
        assertEquals(groups.size, groups.map { it.title }.toSet().size)
        assertEquals(3, mediaGroups(files, byDay = false, now).size)
    }

    @Test fun `quiet days share a row and busy ones don't`() {
        val quiet = listOf(photo("a", at(2025, 12, 20)), photo("b", at(2025, 12, 17)), photo("c", at(2025, 12, 14)), photo("d", at(2025, 12, 11)))
        assertEquals(listOf(listOf("a", "b", "c"), listOf("d")), mediaGroups(quiet, true, now).map { g -> g.files.map { it.id } })
        val busy = (1..4).map { photo("x$it", at(2025, 12, 20, it)) } + photo("y", at(2025, 12, 19))
        assertEquals(listOf(4, 1), mediaGroups(busy, true, now).map { it.files.size })
        // Nothing is joined across a month's end.
        assertEquals(2, mediaGroups(listOf(photo("n", at(2025, 12, 1)), photo("o", at(2025, 11, 30))), true, now).size)
    }

    @Test fun `two taps skip from the sides only`() = assertEquals(listOf(-10_000L, 0L, 10_000L, 0L), listOf(skipFor(10f, 900), skipFor(450f, 900), skipFor(890f, 900), skipFor(5f, 0)))

    @Test fun `only earlier years come back on this day`() {
        val files = listOf(photo("now", now), photo("one", at(2025, 3, 2)), photo("three", at(2023, 3, 2)), photo("near", at(2025, 3, 3)))
        assertEquals(listOf(1 to "one", 3 to "three"), onThisDay(files, now).map { it.first to it.second.single().id })
    }

    @Test fun `a queue that only waits isn't called moving`() {
        fun item(id: String, status: TransferStatus) = TransferItem(id = id, type = TransferType.UPLOAD, fileName = id, fileId = id, status = status, totalBytes = 100)
        assertNull(moving(listOf(item("a", TransferStatus.QUEUED), item("b", TransferStatus.COMPLETED)), emptyMap()))
        assertEquals("Uploading 2 files", moving(listOf(item("a", TransferStatus.QUEUED), item("b", TransferStatus.RUNNING)), emptyMap())?.text)
        assertEquals("1 file didn't make it", moving(listOf(item("a", TransferStatus.FAILED)), emptyMap())?.text)
    }
}
