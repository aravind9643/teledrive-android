package io.aravind9643.teledrive.data.protocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FormattersTest {

    @Test
    fun parseDateRanges() {
        val yearRange = Formatters.parseDateRange("2026")
        assertNotNull(yearRange)
        assertNotNull(Formatters.parseDateRange("today"))
        assertNotNull(Formatters.parseDateRange("yesterday"))
        assertNull(Formatters.parseDateRange("invoice.pdf"))
    }
}
