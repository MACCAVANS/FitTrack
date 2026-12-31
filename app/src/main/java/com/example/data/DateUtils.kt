package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Local calendar date helpers compatible with minSdk 24+ (no java.time desugaring needed).
 * All date keys follow ISO yyyy-MM-dd in the device's current local time zone.
 */
object DateUtils {

    private const val DATE_KEY_PATTERN = "yyyy-MM-dd"
    private val DATE_KEY_REGEX = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun isValidDateKey(value: String?): Boolean {
        return value != null && DATE_KEY_REGEX.matches(value)
    }

    fun dateKeyForMillis(
        millis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val formatter = SimpleDateFormat(DATE_KEY_PATTERN, Locale.US)
        formatter.timeZone = timeZone
        return formatter.format(Date(millis))
    }

    fun lastSevenDateKeys(
        todayMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): List<String> {
        val calendar = Calendar.getInstance(timeZone).apply {
            timeInMillis = todayMillis
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val formatter = SimpleDateFormat(DATE_KEY_PATTERN, Locale.US).apply {
            this.timeZone = timeZone
        }
        return List(7) { index ->
            val key = formatter.format(calendar.time)
            if (index < 6) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
            }
            key
        }
    }

    fun calendarForDateKey(
        dateKey: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Calendar {
        val parts = dateKey.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1) - 1
        val day = parts.getOrNull(2)?.toIntOrNull() ?: 1
        return Calendar.getInstance(timeZone).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
        }
    }

    fun formatFullDate(
        dateKey: String,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val date = calendarForDateKey(dateKey, timeZone).time
        val formatter = SimpleDateFormat("EEEE, MMM d", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(date)
    }

    fun formatShortDay(
        dateKey: String,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val date = calendarForDateKey(dateKey, timeZone).time
        val formatter = SimpleDateFormat("EEE", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(date)
    }

    fun formatDayNumber(
        dateKey: String,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val date = calendarForDateKey(dateKey, timeZone).time
        val formatter = SimpleDateFormat("d", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(date)
    }

    fun formatTime(
        millis: Long,
        locale: Locale = Locale.getDefault(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val formatter = SimpleDateFormat("h:mm a", locale).apply {
            this.timeZone = timeZone
        }
        return formatter.format(Date(millis))
    }

    /**
     * Returns milliseconds remaining until the next local midnight (00:00:00.000).
     * Adds a tiny positive floor so callers never loop tightly on boundary ticks.
     */
    fun millisUntilNextLocalMidnight(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): Long {
        val nextMidnight = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return (nextMidnight.timeInMillis - nowMillis).coerceAtLeast(1_000L)
    }
}
