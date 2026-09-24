package dev.maksym.todo.reminders

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AlarmTimesTest {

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
}
