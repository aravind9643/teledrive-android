package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.feature.editor.cropTo
import io.aravind9643.teledrive.feature.editor.dragCrop
import io.aravind9643.teledrive.feature.search.SearchTime
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PhotoEditTest {
    @Test fun `a shape takes the largest piece from the middle`() {
        assertEquals(Rect(0.25f, 0f, 0.75f, 1f), cropTo(1f, 2000, 1000))
        assertEquals(Rect(0f, 0.25f, 1f, 0.75f), cropTo(1f, 1000, 2000))
        assertEquals(Rect(0f, 0f, 1f, 1f), cropTo(null, 7, 3))
    }

    @Test fun `the frame stays inside the picture and never closes`() {
        val half = Rect(0.25f, 0.25f, 0.75f, 0.75f)
        assertEquals(Rect(0.5f, 0f, 1f, 0.5f), dragCrop(half, 0, 0, Offset(9f, -9f)))
        assertEquals(Rect(0f, 0f, 0.75f, 0.75f), dragCrop(half, -1, -1, Offset(-9f, -9f)))
        val small = dragCrop(half, 1, 1, Offset(-9f, -9f))
        assertTrue(small.width > 0.09f && small.height > 0.09f)
    }

    @Test fun `times for searching start at midnight`() {
        val now = ZonedDateTime.of(2026, 3, 10, 15, 0, 0, 0, ZoneId.of("UTC"))
        fun at(year: Int, month: Int, day: Int, hour: Int = 0) = ZonedDateTime.of(year, month, day, hour, 0, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        assertTrue(at(2026, 3, 10) in SearchTime.TODAY.range(now) && at(2026, 3, 9, 23) !in SearchTime.TODAY.range(now))
        assertTrue(at(2026, 3, 4) in SearchTime.WEEK.range(now) && at(2026, 3, 3, 23) !in SearchTime.WEEK.range(now))
        assertTrue(at(2025, 1, 1) in SearchTime.LAST_YEAR.range(now) && at(2025, 12, 31, 23) in SearchTime.LAST_YEAR.range(now) && at(2026, 1, 1) !in SearchTime.LAST_YEAR.range(now))
    }
}
