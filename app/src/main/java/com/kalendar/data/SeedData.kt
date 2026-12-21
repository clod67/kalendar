package com.kalendar.data

import com.kalendar.core.billing.Member
import com.kalendar.core.billing.MemberRole
import com.kalendar.core.billing.MemberStatus
import com.kalendar.core.billing.SubscriptionTier
import com.kalendar.core.calendar.model.CalendarBook
import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.EventId
import com.kalendar.core.calendar.model.Frequency
import com.kalendar.core.calendar.model.RecurrenceRule
import com.kalendar.core.calendar.model.Weekday
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

object SeedData {

    private fun at(date: LocalDate, hour: Int, minute: Int, zone: ZoneId): ZonedDateTime =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), zone)

    private fun member(
        id: String,
        name: String,
        role: MemberRole,
        mfa: Boolean = false,
        attested: Boolean = false,
        status: MemberStatus = MemberStatus.ACTIVE,
    ) = Member(
        id = id,
        displayName = name,
        email = "${name.lowercase().replace(' ', '.')}@northwind.example",
        role = role,
        status = status,
        hasMfa = mfa,
        devicesAttested = attested,
    )

    fun members(): List<Member> = listOf(
        member("u1", "Ada Lindqvist", MemberRole.OWNER, mfa = true, attested = true),
        member("u2", "Bruno Sato", MemberRole.ADMIN, mfa = true, attested = true),
        member("u3", "Camille Duret", MemberRole.MANAGER, mfa = true, attested = true),
        member("u4", "Dmitri Orlov", MemberRole.MEMBER, mfa = true, attested = true),
        member("u5", "Elena Vargas", MemberRole.MEMBER, mfa = false, attested = true),
        member("u6", "Farid Haddad", MemberRole.MEMBER, mfa = true, attested = false),
        member("u7", "Greta Nilsen", MemberRole.MEMBER, status = MemberStatus.INVITED),
        member("u8", "Hana Ito", MemberRole.MANAGER, status = MemberStatus.INVITED),
    )

    fun calendars(zone: ZoneId): List<CalendarBook> = listOf(
        CalendarBook(
            id = "product",
            name = "Product & Roadmap",
            colorArgb = 0xFF7C5CFF.toInt(),
            timeZone = zone,
            ownerMemberId = "u2",
        ),
        CalendarBook(
            id = "eng",
            name = "Engineering",
            colorArgb = 0xFF2DE1C2.toInt(),
            timeZone = zone,
            ownerMemberId = "u3",
        ),
        CalendarBook(
            id = "rooms",
            name = "Meeting rooms",
            colorArgb = 0xFFFFB86B.toInt(),
            timeZone = zone,
            ownerMemberId = "u1",
        ),
        CalendarBook(
            id = "people",
            name = "People Ops",
            colorArgb = 0xFF6BB8FF.toInt(),
            timeZone = zone,
            ownerMemberId = "u5",
        ),
    )

    fun events(today: LocalDate, zone: ZoneId): List<Event> {
        val month = YearMonth.from(today)
        val firstMonday = month.atDay(1).let { day ->
            if (day.dayOfWeek.value == 1) day else day.plusDays((8 - day.dayOfWeek.value).toLong())
        }
        val members = members()
        fun attendees(vararg ids: String) = ids.map { id ->
            val m = members.first { it.id == id }
            com.kalendar.core.calendar.model.Attendee(
                memberId = m.id,
                displayName = m.displayName,
                email = m.email,
                response = com.kalendar.core.calendar.model.RsvpStatus.ACCEPTED,
            )
        }

        val events = mutableListOf<Event>()

        events += Event(
            id = EventId("standup"),
            calendarId = "eng",
            title = "Engineering standup",
            description = "15 minutes, blockers first.",
            location = "Huddle #eng",
            start = at(firstMonday, 9, 15, zone),
            end = at(firstMonday, 9, 30, zone),
            attendees = attendees("u3", "u4", "u5", "u6"),
            recurrence = RecurrenceRule(
                frequency = Frequency.WEEKLY,
                byDay = setOf(Weekday.MONDAY, Weekday.WEDNESDAY, Weekday.FRIDAY),
                count = 60,
            ),
            reminderMinutesBefore = listOf(5),
        )

        events += Event(
            id = EventId("focus"),
            calendarId = "eng",
            title = "Deep work block",
            description = "Notifications muted company-wide.",
            start = at(firstMonday, 14, 0, zone),
            end = at(firstMonday, 15, 30, zone),
            attendees = attendees("u3"),
            recurrence = RecurrenceRule(
                frequency = Frequency.DAILY,
                byDay = Weekday.businessWeek.toSet(),
                count = 90,
            ),
            visibility = com.kalendar.core.calendar.model.EventVisibility.PRIVATE,
        )

        events += Event(
            id = EventId("one-on-one"),
            calendarId = "product",
            title = "1:1 Camille / Bruno",
            start = at(firstMonday.plusDays(1), 11, 0, zone),
            end = at(firstMonday.plusDays(1), 11, 30, zone),
            attendees = attendees("u2", "u3"),
            recurrence = RecurrenceRule(frequency = Frequency.WEEKLY, count = 30),
            reminderMinutesBefore = listOf(10),
        )

        events += Event(
            id = EventId("all-hands"),
            calendarId = "people",
            title = "Company all-hands",
            description = "Quarterly metrics, roadmap and Q&A.",
            location = "Atrium + stream",
            start = at(firstMonday.plusDays(3), 16, 0, zone),
            end = at(firstMonday.plusDays(3), 17, 0, zone),
            attendees = attendees("u1", "u2", "u3", "u4", "u5", "u6"),
            recurrence = RecurrenceRule(frequency = Frequency.MONTHLY, count = 12),
            videoConferenceUrl = "https://meet.kalendar.example/all-hands",
        )

        events += Event(
            id = EventId("retro"),
            calendarId = "eng",
            title = "Sprint retro",
            start = at(firstMonday.plusDays(4), 15, 0, zone),
            end = at(firstMonday.plusDays(4), 16, 0, zone),
            attendees = attendees("u3", "u4", "u6", "u8"),
            recurrence = RecurrenceRule(frequency = Frequency.WEEKLY, interval = 2, count = 12),
        )

        events += Event(
            id = EventId("design-review"),
            calendarId = "rooms",
            title = "Design review · Room Kepler",
            location = "Room Kepler (seats 8)",
            start = at(firstMonday.plusDays(2), 13, 0, zone),
            end = at(firstMonday.plusDays(2), 14, 0, zone),
            attendees = attendees("u2", "u8", "u4"),
            reminderMinutesBefore = listOf(15),
        )

        events += Event(
            id = EventId("offsite"),
            calendarId = "people",
            title = "Team offsite",
            description = "Strategy sessions, no laptops before lunch.",
            location = "Lisbon",
            start = at(firstMonday.plusDays(8), 0, 0, zone),
            end = at(firstMonday.plusDays(11), 0, 0, zone),
            allDay = true,
            attendees = attendees("u1", "u2", "u3", "u8"),
        )

        events += Event(
            id = EventId("board"),
            calendarId = "product",
            title = "Board meeting",
            description = "Deck frozen 48h before.",
            location = "Board room",
            start = at(firstMonday.plusDays(9), 10, 0, zone),
            end = at(firstMonday.plusDays(9), 12, 0, zone),
            attendees = attendees("u1", "u2", "u5"),
            reminderMinutesBefore = listOf(1440, 60),
        )

        events += Event(
            id = EventId("hiring-sync"),
            calendarId = "people",
            title = "Hiring sync",
            start = at(firstMonday.plusDays(6), 12, 0, zone),
            end = at(firstMonday.plusDays(6), 12, 45, zone),
            attendees = attendees("u5", "u7", "u6"),
            reminderMinutesBefore = listOf(10),
        )

        events += Event(
            id = EventId("customer-call"),
            calendarId = "product",
            title = "Northwind <> Acme renewal",
            location = "Zoom",
            start = at(firstMonday.plusDays(7), 17, 0, zone),
            end = at(firstMonday.plusDays(7), 18, 0, zone),
            attendees = attendees("u2", "u8"),
            videoConferenceUrl = "https://meet.kalendar.example/acme",
        )

        return events
    }

    fun snapshot(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): AppSnapshot =
        AppSnapshot(
            events = events(today, zone),
            calendars = calendars(zone),
            members = members(),
            workspaceName = "Northwind Collective",
            domain = "northwind.example",
            tierId = SubscriptionTier.PLUS.id,
            seats = 8,
            cycleName = "ANNUAL",
        )
}
