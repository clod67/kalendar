package com.kalendar.core.calendar.engine

import com.kalendar.core.calendar.model.Occurrence
import java.time.LocalTime
import java.time.ZonedDateTime

data class EventDraft(
    val title: String,
    val calendarId: String,
    val start: ZonedDateTime,
    val end: ZonedDateTime,
    val allDay: Boolean = false,
    val location: String = "",
    val description: String = "",
    val attendeeCount: Int = 0,
    val hasRecurrence: Boolean = false,
    val reminderMinutesBefore: List<Int> = emptyList(),
)

data class EventLimits(
    val maxAttendees: Int = 20,
    val maxDurationHours: Int = 12,
    val allowRecurrence: Boolean = true,
    val maxReminders: Int = 3,
)

enum class ValidationIssue(val message: String) {
    BLANK_TITLE("Event needs a title"),
    END_NOT_AFTER_START("End time must be after start time"),
    TOO_MANY_ATTENDEES("Too many attendees for your plan"),
    DURATION_TOO_LONG("Event is longer than your plan allows"),
    RECURRENCE_NOT_ALLOWED("Recurring events are not included in your plan"),
    TOO_MANY_REMINDERS("Too many reminders for your plan"),
    INVALID_REMINDER("Reminder offset must not be negative"),
    ALL_DAY_WRONG_DURATION("All-day events must span whole days"),
}

object EventValidator {

    fun validate(draft: EventDraft, limits: EventLimits = EventLimits()): List<ValidationIssue> = buildList {
        if (draft.title.isBlank()) add(ValidationIssue.BLANK_TITLE)
        if (!draft.end.isAfter(draft.start)) add(ValidationIssue.END_NOT_AFTER_START)
        if (draft.attendeeCount > limits.maxAttendees) add(ValidationIssue.TOO_MANY_ATTENDEES)
        if (!draft.allDay && java.time.Duration.between(draft.start, draft.end).toHours() > limits.maxDurationHours) {
            add(ValidationIssue.DURATION_TOO_LONG)
        }
        if (draft.hasRecurrence && !limits.allowRecurrence) add(ValidationIssue.RECURRENCE_NOT_ALLOWED)
        if (draft.reminderMinutesBefore.size > limits.maxReminders) add(ValidationIssue.TOO_MANY_REMINDERS)
        if (draft.reminderMinutesBefore.any { it < 0 }) add(ValidationIssue.INVALID_REMINDER)
        if (draft.allDay) {
            val endIsMidnight = draft.end.toLocalTime() == LocalTime.MIDNIGHT
            val spansWholeDays = endIsMidnight && draft.end.toLocalDate().isAfter(draft.start.toLocalDate())
            if (!spansWholeDays) add(ValidationIssue.ALL_DAY_WRONG_DURATION)
        }
    }
}
