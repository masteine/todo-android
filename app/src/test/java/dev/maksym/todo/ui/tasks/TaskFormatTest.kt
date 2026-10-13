package dev.maksym.todo.ui.tasks

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TaskFormatTest {

    private val today = LocalDate.of(2026, 9, 24).toEpochDay()

    @Test
    fun relativeDaysUseWords() {
        assertEquals("Сьогодні", formatDue(today, null, today))
        assertEquals("Завтра", formatDue(today + 1, null, today))
        assertEquals("вчора, 20:00", formatDue(today - 1, 20 * 60, today))
    }

    @Test
    fun timeIsAppendedAfterDay() {
        assertEquals("Сьогодні, 09:05", formatDue(today, 9 * 60 + 5, today))
    }

    @Test
    fun noDateMeansNoText() {
        assertNull(formatDue(null, null, today))
    }

    @Test
    fun distantDateShowsWeekdayAndMonth() {
        assertEquals("Сб, 26 вересня", formatDue(today + 2, null, today))
    }

    @Test
    fun otherYearAppendsYear() {
        val nextYear = LocalDate.of(2027, 1, 5).toEpochDay()
        assertEquals("Вт, 5 січня 2027", formatDue(nextYear, null, today))
    }

    @Test
    fun headerDateIsCapitalised() {
        assertEquals("Четвер, 24 вересня", formatHeaderDate(today))
    }

    @Test
    fun taskCountPluralises() {
        assertEquals("1 справа", formatTaskCount(1))
        assertEquals("2 справи", formatTaskCount(2))
        assertEquals("5 справ", formatTaskCount(5))
        assertEquals("11 справ", formatTaskCount(11))
        assertEquals("21 справа", formatTaskCount(21))
        assertEquals("0 справ", formatTaskCount(0))
    }

    @Test
    fun archiveDayLabels() {
        val d = LocalDate.of(2026, 9, 24)
        assertEquals("Сьогодні", formatArchiveDay(d, d))
        assertEquals("Вчора", formatArchiveDay(d.minusDays(1), d))
        assertEquals("20 вересня", formatArchiveDay(d.minusDays(4), d))
    }
}
