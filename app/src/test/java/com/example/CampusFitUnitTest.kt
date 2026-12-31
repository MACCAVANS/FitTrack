package com.example

import com.example.data.DateUtils
import com.example.ui.MinutesValidationResult
import com.example.ui.MinutesValidator
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CampusFitUnitTest {

    @Test
    fun minutesValidator_acceptsValidWholeMinutesInRange() {
        assertEquals(MinutesValidationResult.Valid(1), MinutesValidator.validate("1"))
        assertEquals(MinutesValidationResult.Valid(30), MinutesValidator.validate(" 30 "))
        assertEquals(MinutesValidationResult.Valid(1440), MinutesValidator.validate("1440"))
    }

    @Test
    fun minutesValidator_rejectsEmptyDecimalsZeroNegativeAndOverflow() {
        assertEquals(MinutesValidationResult.Empty, MinutesValidator.validate(""))
        assertEquals(MinutesValidationResult.Empty, MinutesValidator.validate("   "))
        assertEquals(MinutesValidationResult.NotWholeNumber, MinutesValidator.validate("12.5"))
        assertEquals(MinutesValidationResult.NotWholeNumber, MinutesValidator.validate("12,5"))
        assertEquals(MinutesValidationResult.NotWholeNumber, MinutesValidator.validate("abc"))
        assertEquals(MinutesValidationResult.OutOfRange, MinutesValidator.validate("0"))
        assertEquals(MinutesValidationResult.OutOfRange, MinutesValidator.validate("-10"))
        assertEquals(MinutesValidationResult.OutOfRange, MinutesValidator.validate("1441"))
    }

    @Test
    fun lastSevenDateKeys_includesTodayAndSixPriorDays() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 31, 10, 0, 0)
        }
        val keys = DateUtils.lastSevenDateKeys(cal.timeInMillis, utc)
        assertEquals(
            listOf(
                "2026-12-25",
                "2026-12-26",
                "2026-12-27",
                "2026-12-28",
                "2026-12-29",
                "2026-12-30",
                "2026-12-31",
            ),
            keys,
        )
    }

    @Test
    fun millisUntilNextLocalMidnight_returnsExpectedDuration() {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            clear()
            set(2026, Calendar.DECEMBER, 31, 23, 55, 0)
        }
        val remaining = DateUtils.millisUntilNextLocalMidnight(cal.timeInMillis, utc)
        assertEquals(5 * 60 * 1000L, remaining)
        assertTrue(remaining > 0L)
    }
}
