package com.kalendar.core.calendar

import com.kalendar.core.calendar.model.Attendee
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Frequency
import com.kalendar.core.calendar.model.RecurrenceRule
import com.kalendar.core.calendar.model.RsvpStatus
import com.kalendar.core.calendar.model.Weekday
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class EventSerializationTest {

    private val json = Json { prettyPrint = false; ignoreUnknownKeys = true }

    @Test
    fun `event survives a json round trip`() {
        val berlin = ZoneId.of("Europe/Berlin")
        val start = ZonedDateTime.of(2025, 3, 3, 9, 30, 0, 0, berlin)
        val event = Event(
            id = EventId("evt-1"),
            calendarId = "ops",
            title = "Weekly sync",
            description = "Roadmap",
            location = "Room 4",
            start = start,
            end = start.plusMinutes(45),
            attendees = listOf(Attendee(memberId = "m1", displayName = "Ada", response = RsvpStatus.ACCEPTED)),
            recurrence = RecurrenceRule(
                frequency = Frequency.WEEKLY,
                byDay = setOf(Weekday.MONDAY, Weekday.THURSDAY),
                count = 10,
                until = LocalDate.of(2025, 12, 31),
            ),
            exDates = setOf(LocalDate.of(2025, 3, 6)),
            reminderMinutesBefore = listOf(10, 60),
        )

        val restored = json.decodeFromString<Event>(json.encodeToString(Event.serializer(), event))

        assertEquals(event, restored)
        assertEquals(berlin, restored.start.zone)
        assertEquals(start, restored.start)
    }

    @Test
    fun `calendar book keeps id, colour and zone`() {
        val book = CalendarBook(id = "ops", name = "Operations", colorArgb = 0xFF00C2A8.toInt(), timeZone = ZoneId.of("America/New_York"))
        val restored = json.decodeFromString<CalendarBook>(json.encodeToString(CalendarBook.serializer(), book))
        assertEquals(book, restored)
    }
}
