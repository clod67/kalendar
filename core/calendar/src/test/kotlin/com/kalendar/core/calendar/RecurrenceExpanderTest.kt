package com.kalendar.core.calendar

import com.kalendar.core.calendar.engine.RecurrenceExpander
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Frequency
import com.kalendar.core.calendar.model.RecurrenceRule
import com.kalendar.core.calendar.model.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class RecurrenceExpanderTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val monday = LocalDate.of(2025, 3, 3)

    private fun event(
        start: ZonedDateTime,
        end: ZonedDateTime,
        rule: RecurrenceRule? = null,
        exDates: Set<LocalDate> = emptySet(),
        allDay: Boolean = false,
    ) = Event(
        id = EventId("evt"),
        calendarId = "cal",
        title = "Standup",
        start = start,
        end = end,
        allDay = allDay,
        recurrence = rule,
        exDates = exDates,
    )

    @Test
    fun `non recurring event inside window is returned once`() {
        val start = ZonedDateTime.of(2025, 3, 5, 9, 0, 0, 0, berlin)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1)),
            monday..monday.plusDays(10),
        )
        assertEquals(1, occurrences.size)
        assertEquals(start, occurrences.single().start)
        assertTrue(!occurrences.single().recurring)
    }

    @Test
    fun `non recurring event outside window is dropped`() {
        val start = ZonedDateTime.of(2025, 4, 5, 9, 0, 0, 0, berlin)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1)),
            monday..monday.plusDays(10),
        )
        assertTrue(occurrences.isEmpty())
    }

    @Test
    fun `weekly rule with byDay expands business days`() {
        val start = ZonedDateTime.of(2025, 3, 3, 10, 0, 0, 0, berlin)
        val rule = RecurrenceRule(
            frequency = Frequency.WEEKLY,
            byDay = setOf(Weekday.MONDAY, Weekday.WEDNESDAY, Weekday.FRIDAY),
        )
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusMinutes(30), rule),
            monday..monday.plusDays(6),
        )
        assertEquals(
            listOf(3, 5, 7),
            occurrences.map { it.start.dayOfMonth },
        )
        assertEquals(DayOfWeek.MONDAY, occurrences[0].start.dayOfWeek)
        assertEquals(DayOfWeek.WEDNESDAY, occurrences[1].start.dayOfWeek)
        assertEquals(DayOfWeek.FRIDAY, occurrences[2].start.dayOfWeek)
    }

    @Test
    fun `weekly interval of two skips a week`() {
        val start = ZonedDateTime.of(2025, 3, 3, 10, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.WEEKLY, interval = 2)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule),
            monday..monday.plusWeeks(5),
        )
        assertEquals(listOf(3, 17, 31), occurrences.map { it.start.dayOfMonth })
    }

    @Test
    fun `count limits the series`() {
        val start = ZonedDateTime.of(2025, 3, 3, 10, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.DAILY, count = 3)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule),
            monday..monday.plusDays(30),
        )
        assertEquals(3, occurrences.size)
    }

    @Test
    fun `until stops the series`() {
        val start = ZonedDateTime.of(2025, 3, 3, 10, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.DAILY, until = monday.plusDays(2))
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule),
            monday..monday.plusDays(30),
        )
        assertEquals(3, occurrences.size)
    }

    @Test
    fun `monthly rule clamps to the last day of short months`() {
        val start = ZonedDateTime.of(2025, 1, 31, 9, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.MONTHLY)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule),
            LocalDate.of(2025, 1, 31)..LocalDate.of(2025, 4, 30),
        )
        assertEquals(
            listOf(LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 28), LocalDate.of(2025, 3, 31), LocalDate.of(2025, 4, 30)),
            occurrences.map { it.start.toLocalDate() },
        )
    }

    @Test
    fun `excluded dates are skipped`() {
        val start = ZonedDateTime.of(2025, 3, 3, 10, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.DAILY, count = 4)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule, exDates = setOf(monday.plusDays(1))),
            monday..monday.plusDays(10),
        )
        assertEquals(listOf(3, 5, 6), occurrences.map { it.start.dayOfMonth })
    }

    @Test
    fun `daily occurrences keep wall clock time across daylight saving change`() {
        val start = ZonedDateTime.of(2025, 3, 28, 9, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.DAILY, count = 5)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusHours(1), rule),
            LocalDate.of(2025, 3, 28)..LocalDate.of(2025, 4, 5),
        )
        assertEquals(5, occurrences.size)
        assertTrue(occurrences.all { it.start.hour == 9 && it.start.minute == 0 })
        assertEquals(5, occurrences.map { it.start.toInstant() }.distinct().size)
    }

    @Test
    fun `all day occurrences span the whole day`() {
        val start = ZonedDateTime.of(2025, 3, 3, 0, 0, 0, 0, berlin)
        val rule = RecurrenceRule(frequency = Frequency.WEEKLY, count = 2)
        val occurrences = RecurrenceExpander.expand(
            event(start, start.plusDays(1), rule, allDay = true),
            monday..monday.plusDays(14),
        )
        assertEquals(2, occurrences.size)
        assertTrue(occurrences.all { it.duration.toHours() == 24L })
    }

    @Test
    fun `calendar book keeps its time zone`() {
        val book = CalendarBook(id = "cal", name = "Ops", timeZone = berlin)
        assertEquals(berlin, book.timeZone)
    }
}
