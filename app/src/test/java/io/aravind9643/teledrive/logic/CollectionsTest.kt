package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.data.model.DriveAlbum
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.feature.timeline.AlbumOrder
import io.aravind9643.teledrive.feature.timeline.albumFiles
import io.aravind9643.teledrive.feature.timeline.albumOf
import io.aravind9643.teledrive.feature.timeline.gathered
import io.aravind9643.teledrive.feature.timeline.sortAlbums
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CollectionsTest {
    private fun at(year: Int) = java.time.ZonedDateTime.of(year, 6, 1, 12, 0, 0, 0, java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    private fun photo(id: String, year: Int, vararg albums: String) = DriveFile(id, "$id.jpg", mimeType = "image/jpeg", takenAt = at(year), addedAt = 0L, albumIds = albums.toList())
    private val albums = listOf(DriveAlbum("a", "Zoo"), DriveAlbum("b", "beach"))
    private val drive = DriveSnapshot(files = listOf(photo("1", 2020, "a"), photo("2", 2020, "a"), photo("3", 2023, "b")), albums = albums, loaded = true)

    @Test fun `years fill themselves, newest first, and empty ones stay away`() {
        assertEquals(listOf("Favourites", "2023", "2020"), gathered(drive).map { it.first.name })
        assertEquals(listOf("1", "2"), albumFiles(albumOf("*year:2020", drive)!!, drive).map { it.id }.sorted())
        assertEquals(albums[0], albumOf("a", drive))
        assertNull(albumOf("gone", drive))
    }

    @Test fun `albums sort by latest photo, name and size`() {
        val all = albums.map { it to albumFiles(it, drive) }
        fun names(order: AlbumOrder) = sortAlbums(all, order).map { it.first.name }
        assertEquals(listOf("beach", "Zoo"), names(AlbumOrder.LATEST))
        assertEquals(listOf("beach", "Zoo"), names(AlbumOrder.NAME))
        assertEquals(listOf("Zoo", "beach"), names(AlbumOrder.SIZE))
    }
}
