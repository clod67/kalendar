package com.kalendar.core.calendar

import com.kalendar.core.calendar.engine.AgendaBuilder
import com.kalendar.core.calendar.engine.ConflictDetector
import com.kalendar.core.calendar.engine.EventDraft
import com.kalendar.core.calendar.engine.EventLimits
import com.kalendar.core.calendar.engine.EventValidator
import com.kalendar.core.calendar.engine.MonthGridFactory
import com.kalendar.core.calendar.engine.ValidationIssue
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Occurrence
import com.kalendar.core.calendar.model.Weekday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class MonthGridTest {

    private val berlin = ZoneId.of("Europe/Berlin")

    @Test
    fun `march 2025 starts on saturday and needs six weeks`() {
        val grid = MonthGridFactory.of(YearMonth.of(2025, 3), Weekday.MONDAY)
        assertEquals(6, grid.weeks.size)
        assertEquals(LocalDate.of(2025, 2, 24), grid.weeks.first().first().date)
        assertEquals(LocalDate.of(2025, 4, 6), grid.weeks.last().last().date)
        assertTrue(grid.weeks.all { it.size == 7 })
    }

    @Test
    fun `sunday week start shifts the leading cell`() {
        val grid = MonthGridFactory.of(YearMonth.of(2025, 3), Weekday.SUNDAY)
        assertEquals(LocalDate.of(2025, 2, 23), grid.weeks.first().first().date)
    }

    @Test
    fun `february 2021 fits into four weeks`() {
        val grid = MonthGridFactory.of(YearMonth.of(2021, 2), Weekday.MONDAY)
        assertEquals(4, grid.weeks.size)
        assertEquals(28, grid.days.count { it.inMonth })
    }

    @Test
    fun `today flag is applied to the matching cell`() {
        val today = LocalDate.of(2025, 3, 12)
        val grid = MonthGridFactory.of(YearMonth.of(2025, 3), Weekday.MONDAY, today)
        assertEquals(today, grid.days.single { it.isToday }.date)
    }

    @Test
    fun `weekday labels follow the week start`() {
        assertEquals(listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su"), MonthGridFactory.weekdayLabels(Weekday.MONDAY))
        assertEquals(listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa"), MonthGridFactory.weekdayLabels(Weekday.SUNDAY))
    }
}

class AgendaAndConflictTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val day = LocalDate.of(2025, 3, 3)

    private fun occurrence(id: String, startHour: Int, durationMinutes: Long, date: LocalDate = day): Occurrence {
        val start = ZonedDateTime.of(date, java.time.LocalTime.of(startHour, 0), berlin)
        val event = Event(
            id = EventId(id),
            calendarId = "cal",
            title = id,
            start = start,
            end = start.plusMinutes(durationMinutes),
        )
        return Occurrence(event = event, start = event.start, end = event.end)
    }

    @Test
    fun `agenda groups occurrences by day and sorts them`() {
        val agenda = AgendaBuilder.build(
            occurrences = listOf(
                occurrence("late", 15, 60),
                occurrence("early", 9, 60),
                occurrence("tomorrow", 10, 30, day.plusDays(1)),
            ),
            window = day..day.plusDays(2),
            zone = berlin,
        )
        assertEquals(3, agenda.size)
        assertEquals(listOf("early", "late"), agenda[0].items.map { it.title })
        assertEquals(listOf("tomorrow"), agenda[1].items.map { it.title })
        assertTrue(agenda[2].isEmpty)
    }

    @Test
    fun `overlapping events are reported as conflicts`() {
        val conflicts = ConflictDetector.detect(
            listOf(
                occurrence("a", 9, 90),
                occurrence("b", 10, 30),
                occurrence("c", 14, 30),
            ),
        )
        assertEquals(1, conflicts.size)
        assertEquals(30L, conflicts.single().overlap.toMinutes())
        assertTrue(conflicts.single().sameCalendar)
    }

    @Test
    fun `back to back events are not conflicts`() {
        assertFalse(ConflictDetector.hasConflicts(listOf(occurrence("a", 9, 60), occurrence("b", 10, 60))))
    }

    @Test
    fun `all day events are ignored unless requested`() {
        val allDayStart = ZonedDateTime.of(day, java.time.LocalTime.MIDNIGHT, berlin)
        val allDay = Event(
            id = EventId("holiday"),
            calendarId = "cal",
            title = "Holiday",
            start = allDayStart,
            end = allDayStart.plusDays(1),
            allDay = true,
        )
        val allDayOccurrence = Occurrence(event = allDay, start = allDay.start, end = allDay.end)
        assertFalse(ConflictDetector.hasConflicts(listOf(allDayOccurrence, occurrence("a", 9, 60))))
        assertTrue(ConflictDetector.hasConflicts(listOf(allDayOccurrence, occurrence("a", 9, 60)), includeAllDay = true))
    }

    @Test
    fun `busy minutes only counts timed items`() {
        val agenda = AgendaBuilder.forDate(listOf(occurrence("a", 9, 60), occurrence("b", 11, 30)), day, berlin)
        assertEquals(90, agenda.busyMinutes(berlin))
        assertEquals(2, agenda.timedItems.size)
    }
}

class EventValidatorTest {

    private val berlin = ZoneId.of("Europe/Berlin")
    private val start = ZonedDateTime.of(2025, 3, 3, 9, 0, 0, 0, berlin)

    @Test
    fun `valid draft has no issues`() {
        val issues = EventValidator.validate(EventDraft(title = "Planning", calendarId = "cal", start = start, end = start.plusHours(1)))
        assertTrue(issues.isEmpty())
    }

    @Test
    fun `blank title and inverted range are reported`() {
        val issues = EventValidator.validate(EventDraft(title = "  ", calendarId = "cal", start = start, end = start.minusHours(1)))
        assertTrue(issues.containsAll(listOf(ValidationIssue.BLANK_TITLE, ValidationIssue.END_NOT_AFTER_START)))
    }

    @Test
    fun `plan limits are enforced`() {
        val issues = EventValidator.validate(
            draft = EventDraft(
                title = "Offsite",
                calendarId = "cal",
                start = start,
                end = start.plusHours(20),
                attendeeCount = 40,
                hasRecurrence = true,
                reminderMinutesBefore = listOf(10, 20, 30, 40),
            ),
            limits = EventLimits(maxAttendees = 10, maxDurationHours = 8, allowRecurrence = false, maxReminders = 2),
        )
        assertTrue(
            issues.containsAll(
                listOf(
                    ValidationIssue.TOO_MANY_ATTENDEES,
                    ValidationIssue.DURATION_TOO_LONG,
                    ValidationIssue.RECURRENCE_NOT_ALLOWED,
                    ValidationIssue.TOO_MANY_REMINDERS,
                ),
            ),
        )
    }

    @Test
    fun `all day events must end at midnight`() {
        val issues = EventValidator.validate(
            EventDraft(
                title = "Holiday",
                calendarId = "cal",
                start = start.toLocalDate().atStartOfDay(berlin),
                end = start.toLocalDate().atTime(14, 0).atZone(berlin),
                allDay = true,
            ),
        )
        assertEquals(listOf(ValidationIssue.ALL_DAY_WRONG_DURATION), issues)
    }

    @Test
    fun `multi day all day events pass the duration limit`() {
        val issues = EventValidator.validate(
            EventDraft(
                title = "Offsite",
                calendarId = "cal",
                start = start.toLocalDate().atStartOfDay(berlin),
                end = start.toLocalDate().plusDays(3).atStartOfDay(berlin),
                allDay = true,
            ),
            limits = EventLimits(maxDurationHours = 4),
        )
        assertTrue(issues.isEmpty())
    }
}
