package io.aravind9643.teledrive.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    @Test
    fun formatBytesReadable() {
        assertEquals("0 B", Formatters.formatBytes(0))
        assertEquals("512 B", Formatters.formatBytes(512))
        assertEquals("1 KB", Formatters.formatBytes(1024))
        assertEquals("1.5 MB", Formatters.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.0 GB", Formatters.formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatDurationReadable() {
        assertEquals("0:45", Formatters.formatDuration(45))
        assertEquals("3:05", Formatters.formatDuration(185))
        assertEquals("1:02:03", Formatters.formatDuration(3723))
    }

    @Test
    fun parseDateRanges() {
        val yearRange = Formatters.parseDateRange("2026")
        assertNotNull(yearRange)
        assertNotNull(Formatters.parseDateRange("today"))
        assertNotNull(Formatters.parseDateRange("yesterday"))
        assertNull(Formatters.parseDateRange("invoice.pdf"))
    }
}
