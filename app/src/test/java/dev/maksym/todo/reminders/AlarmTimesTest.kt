package dev.maksym.todo.reminders

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmTimesTest {

    private val kyiv = ZoneId.of("Europe/Kyiv")

    private fun zoned(year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int): Instant =
        ZonedDateTime.of(year, month, day, hour, minute, second, 0, kyiv).toInstant()

    @Test
    fun `reminderInstant computes the zoned instant for a normal day`() {
        // 2026-09-24 09:00 Europe/Kyiv is EEST (UTC+3): 06:00 UTC.
        val dueDate = LocalDate.of(2026, 9, 24).toEpochDay()
        val instant = reminderInstant(dueDate, 9 * 60, ZoneId.of("Europe/Kyiv"))
        assertEquals(Instant.parse("2026-09-24T06:00:00Z"), instant)
    }

    @Test
    fun `reminderInstant shifts forward through a DST spring-forward gap`() {
        // 2027-03-28 Europe/Kyiv clocks jump 03:00 -> 04:00 EEST; 03:30 doesn't exist and
        // resolves to 04:30 EEST (UTC+3), i.e. 01:30 UTC.
        val dueDate = LocalDate.of(2027, 3, 28).toEpochDay()
        val instant = reminderInstant(dueDate, 3 * 60 + 30, ZoneId.of("Europe/Kyiv"))
        assertEquals(Instant.parse("2027-03-28T01:30:00Z"), instant)
    }

    @Test
    fun `nextMidnightRefresh from just before midnight rolls to the next day`() {
        val now = zoned(2026, 9, 24, 23, 59, 59)
        val expected = zoned(2026, 9, 25, 0, 0, 5)
        assertEquals(expected, nextMidnightRefresh(now, kyiv))
    }

    @Test
    fun `nextMidnightRefresh from exactly midnight targets today's refresh`() {
        val now = zoned(2026, 9, 25, 0, 0, 0)
        val expected = zoned(2026, 9, 25, 0, 0, 5)
        assertEquals(expected, nextMidnightRefresh(now, kyiv))
    }

    @Test
    fun `nextMidnightRefresh just after today's refresh rolls to the next day`() {
        val now = zoned(2026, 9, 25, 0, 0, 6)
        val expected = zoned(2026, 9, 26, 0, 0, 5)
        assertEquals(expected, nextMidnightRefresh(now, kyiv))
    }

    @Test
    fun `nextMidnightRefresh is unaffected by the fall-back DST day`() {
        // 2026-10-25 Europe/Kyiv: clocks fall back 04:00 EEST -> 03:00 EET; midnight itself is unambiguous.
        val now = zoned(2026, 10, 24, 23, 0, 0)
        val expected = zoned(2026, 10, 25, 0, 0, 5)
        assertEquals(expected, nextMidnightRefresh(now, kyiv))
    }

    @Test
    fun `nextMidnightRefresh is unaffected by the spring-forward DST day`() {
        // 2027-03-28 Europe/Kyiv: clocks spring forward 03:00 -> 04:00; midnight itself is unambiguous.
        val now = zoned(2027, 3, 27, 23, 0, 0)
        val expected = zoned(2027, 3, 28, 0, 0, 5)
        assertEquals(expected, nextMidnightRefresh(now, kyiv))
    }
}
