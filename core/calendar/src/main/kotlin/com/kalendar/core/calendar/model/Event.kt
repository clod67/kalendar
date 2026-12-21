package com.kalendar.core.calendar.model

import com.kalendar.core.calendar.serialization.LocalDateSetSerializer
import com.kalendar.core.calendar.serialization.LocalDateSerializer
import com.kalendar.core.calendar.serialization.ZoneIdSerializer
import com.kalendar.core.calendar.serialization.ZonedDateTimeSerializer
import kotlinx.serialization.Serializable
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Serializable
@JvmInline
value class EventId(val value: String) {
    override fun toString(): String = value
}

@Serializable
enum class CalendarKind {
    PERSONAL,
    TEAM,
    ROOM,
    RESOURCE,
}

@Serializable
enum class EventVisibility {
    DEFAULT,
    PRIVATE,
    PUBLIC,
}

@Serializable
enum class RsvpStatus {
    ACCEPTED,
    TENTATIVE,
    DECLINED,
    NEEDS_ACTION,
}

@Serializable
data class Attendee(
    val memberId: String,
    val displayName: String,
    val email: String = "",
    val response: RsvpStatus = RsvpStatus.NEEDS_ACTION,
    val optional: Boolean = false,
    val organizer: Boolean = false,
)

@Serializable
data class CalendarBook(
    val id: String,
    val name: String,
    val kind: CalendarKind = CalendarKind.TEAM,
    val colorArgb: Int = 0xFF7C5CFF.toInt(),
    @Serializable(with = ZoneIdSerializer::class) val timeZone: ZoneId = ZoneId.of("Europe/Berlin"),
    val ownerMemberId: String = "",
    val readOnly: Boolean = false,
)

@Serializable
data class RecurrenceRule(
    val frequency: Frequency,
    val interval: Int = 1,
    val byDay: Set<Weekday> = emptySet(),
    val count: Int? = null,
    @Serializable(with = LocalDateSerializer::class) val until: LocalDate? = null,
)

@Serializable
enum class Frequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
}

@Serializable
data class Event(
    val id: EventId,
    val calendarId: String,
    val title: String,
    val description: String = "",
    val location: String = "",
    @Serializable(with = ZonedDateTimeSerializer::class) val start: ZonedDateTime,
    @Serializable(with = ZonedDateTimeSerializer::class) val end: ZonedDateTime,
    val allDay: Boolean = false,
    val attendees: List<Attendee> = emptyList(),
    val recurrence: RecurrenceRule? = null,
    @Serializable(with = LocalDateSetSerializer::class) val exDates: Set<LocalDate> = emptySet(),
    val reminderMinutesBefore: List<Int> = emptyList(),
    val visibility: EventVisibility = EventVisibility.DEFAULT,
    val videoConferenceUrl: String? = null,
    val createdByMemberId: String = "",
) {
    val duration: Duration get() = Duration.between(start, end)

    val isRecurring: Boolean get() = recurrence != null

    val attendeeCount: Int get() = attendees.size

    fun isOn(date: LocalDate): Boolean {
        val startDate = start.toLocalDate()
        val endDate = end.toLocalDate()
        return !date.isBefore(startDate) && !date.isAfter(endDate)
    }
}

data class Occurrence(
    val event: Event,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val index: Int = 0,
    val recurring: Boolean = false,
) {
    val isAllDay: Boolean get() = event.allDay

    val title: String get() = event.title

    val duration: Duration get() = Duration.between(start, end)

    fun startIn(zone: ZoneId): ZonedDateTime = start.withZoneSameInstant(zone)

    fun endIn(zone: ZoneId): ZonedDateTime = end.withZoneSameInstant(zone)

    fun overlaps(other: Occurrence): Boolean =
        start.toInstant() < other.end.toInstant() && other.start.toInstant() < end.toInstant()

    fun overlapsDay(date: LocalDate, zone: ZoneId): Boolean {
        val dayStart = date.atStartOfDay(zone)
        val dayEnd = date.plusDays(1).atStartOfDay(zone)
        return start.toInstant() < dayEnd.toInstant() && dayStart.toInstant() < end.toInstant()
    }
}
