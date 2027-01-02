package io.aravind9643.teledrive.data.protocol

import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.ZoneId
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val MARKS = Regex("\\p{Mn}+")

    /** Lower case and without accents, so "resume" finds "Résumé". */
    fun String.fold(): String = java.text.Normalizer.normalize(this, java.text.Normalizer.Form.NFD).replace(MARKS, "").lowercase()

    fun formatBytes(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L)
        if (value < 1024L) return "$value B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var size = value.toDouble()
        var idx = -1
        while (size >= 1024.0 && idx < units.lastIndex) {
            size /= 1024.0
            idx++
        }
        return if (size >= 100 || idx == 0) {
            String.format(Locale.US, "%.0f %s", size, units[idx])
        } else {
            String.format(Locale.US, "%.1f %s", size, units[idx])
        }
    }

    fun formatDuration(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        val hours = s / 3600
        val minutes = (s % 3600) / 60
        val secs = s % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        return if (bytesPerSec <= 0L) "—" else "${formatBytes(bytesPerSec)}/s"
    }

    fun formatRelativeDate(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val diff = nowMs - epochMs
        val absDiff = abs(diff)
        val minute = 60_000L
        val hour = 60 * minute
        val day = 24 * hour
        return when {
            absDiff < minute -> "Just now"
            diff in minute until hour -> "${diff / minute}m ago"
            diff in hour until day -> "${diff / hour}h ago"
            diff in day until 2 * day -> "Yesterday"
            diff in 2 * day until 7 * day -> "${diff / day}d ago"
            else -> {
                val targetYear = Calendar.getInstance().apply { timeInMillis = epochMs }.get(Calendar.YEAR)
                val currentYear = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.YEAR)
                val pattern = if (targetYear == currentYear) "MMM d" else "MMM d, yyyy"
                SimpleDateFormat(pattern, Locale.getDefault()).format(Date(epochMs))
            }
        }
    }

    fun formatMonthHeader(epochMs: Long): String {
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(epochMs))
    }

    /** The day as someone would say it: Today, Yesterday, Sat, Dec 12, with the year once it isn't this one. */
    fun formatDayHeader(epochMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        val zone = java.time.ZoneId.systemDefault()
        val day = java.time.Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate()
        val today = java.time.Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        return when {
            day == today -> "Today"
            day == today.minusDays(1) -> "Yesterday"
            else -> SimpleDateFormat(if (day.year == today.year) "EEE, MMM d" else "EEE, MMM d, yyyy", Locale.getDefault()).format(Date(epochMs))
        }
    }

    /** Days of one month, written once: Dec 14 – 20. */
    fun formatDayRange(from: Long, to: Long): String =
        "${SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(from))} – ${SimpleDateFormat("d", Locale.getDefault()).format(Date(to))}"

    fun formatFullDate(epochMs: Long): String {
        return SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(epochMs))
    }

    fun daysUntilTrashPurge(trashedAt: Long, nowMs: Long = System.currentTimeMillis()): Int {
        val purgeAt = trashedAt + 30L * 24L * 60L * 60L * 1000L
        val remainingMs = purgeAt - nowMs
        return (remainingMs / (24L * 60L * 60L * 1000L)).toInt().coerceAtLeast(0)
    }

    /**
     * Reads a search like "today", "2026", "dec" or "dec 2026" as a stretch of time.
     * Returns the first and last millisecond, or null when it isn't a date.
     */
    fun parseDateRange(query: String, nowMs: Long = System.currentTimeMillis()): Pair<Long, Long>? {
        val words = query.trim().lowercase(Locale.US).split(Regex("\\s+"))
        val zone = ZoneId.systemDefault()
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        fun range(from: LocalDate, until: LocalDate) =
            from.atStartOfDay(zone).toInstant().toEpochMilli() to until.atStartOfDay(zone).toInstant().toEpochMilli() - 1

        val year = words.last().takeIf { it.matches(Regex("20\\d{2}")) }?.toInt()
        val month = Month.entries.firstOrNull { words.first().length >= 3 && it.name.lowercase(Locale.US).startsWith(words.first()) }
        return when {
            words == listOf("today") -> range(today, today.plusDays(1))
            words == listOf("yesterday") -> range(today.minusDays(1), today)
            words.size == 2 && words[0] in setOf("this", "last") -> {
                val back = if (words[0] == "last") 1L else 0L
                when (words[1]) {
                    "week" -> today.with(java.time.temporal.WeekFields.of(Locale.getDefault()).dayOfWeek(), 1).minusWeeks(back).let { range(it, it.plusWeeks(1)) }
                    "month" -> today.withDayOfMonth(1).minusMonths(back).let { range(it, it.plusMonths(1)) }
                    "year" -> today.withDayOfYear(1).minusYears(back).let { range(it, it.plusYears(1)) }
                    else -> null
                }
            }
            words.size == 1 && year != null -> range(LocalDate.of(year, 1, 1), LocalDate.of(year + 1, 1, 1))
            month != null && (words.size == 1 || words.size == 2 && year != null) -> {
                // A month on its own means the latest one that has begun.
                val from = LocalDate.of(year ?: if (month > today.month) today.year - 1 else today.year, month, 1)
                range(from, from.plusMonths(1))
            }
            else -> null
        }
    }
}
