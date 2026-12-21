package com.kalendar.core.calendar.engine

import com.kalendar.core.calendar.model.Event
import com.kalendar.core.calendar.model.Frequency
import com.kalendar.core.calendar.model.Occurrence
import com.kalendar.core.calendar.model.RecurrenceRule
import com.kalendar.core.calendar.model.Weekday
import com.kalendar.core.calendar.model.toWeekday
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Expands an [Event] into concrete [Occurrence]s that intersect an inclusive date window.
 * Recurrence is resolved in the event's own zone, so wall-clock times stay stable across DST changes.
 */
object RecurrenceExpander {

    const val MAX_SERIES_STEPS: Int = 5_000

    fun expand(event: Event, window: ClosedRange<LocalDate>, maxOccurrences: Int = 1_000): List<Occurrence> {
        require(!window.endInclusive.isBefore(window.start)) { "Window end is before window start" }

        val rule = event.recurrence
        if (rule == null) {
            val single = Occurrence(event = event, start = event.start, end = event.end, index = 0, recurring = false)
            return if (overlapsWindow(single, window, event.start.zone)) listOf(single) else emptyList()
        }

        return seriesDates(event, rule, window.endInclusive, maxOccurrences)
            .mapIndexed { index, date -> occurrenceFor(event, date, index) }
            .filter { overlapsWindow(it, window, event.start.zone) }
    }

    fun expandAll(
        events: List<Event>,
        window: ClosedRange<LocalDate>,
        maxOccurrences: Int = 1_000,
    ): List<Occurrence> = events.flatMap { expand(it, window, maxOccurrences) }

    fun seriesOccurrenceCount(event: Event): Int? {
        val rule = event.recurrence ?: return 1
        val windowEnd = rule.until ?: return rule.count
        val dates = seriesDates(event, rule, windowEnd, MAX_SERIES_STEPS)
        return dates.size
    }

    private fun occurrenceFor(event: Event, date: LocalDate, index: Int): Occurrence {
        val zone = event.start.zone
        val start = if (event.allDay) {
            date.atStartOfDay(zone)
        } else {
            ZonedDateTime.of(date, event.start.toLocalTime(), zone)
        }
        val end = if (event.allDay) {
            date.plusDays(1).atStartOfDay(zone)
        } else {
            start.plus(event.duration)
        }
        return Occurrence(event = event, start = start, end = end, index = index, recurring = true)
    }

    private fun seriesDates(
        event: Event,
        rule: RecurrenceRule,
        windowEnd: LocalDate,
        maxOccurrences: Int,
    ): List<LocalDate> {
        val originDate = event.start.toLocalDate()
        if (windowEnd.isBefore(originDate)) return emptyList()

        val dates = ArrayList<LocalDate>()
        var produced = 0

        for (date in candidateDates(rule, originDate, windowEnd)) {
            if (date.isBefore(originDate) || date.isAfter(windowEnd)) break
            rule.until?.let { if (date.isAfter(it)) return dates }
            rule.count?.let { if (produced >= it) return dates }
            produced++
            if (date !in event.exDates) {
                dates += date
                if (dates.size >= maxOccurrences) return dates
            }
        }
        return dates
    }

    private fun candidateDates(
        rule: RecurrenceRule,
        originDate: LocalDate,
        windowEnd: LocalDate,
    ): Sequence<LocalDate> = sequence {
        val interval = rule.interval.coerceAtLeast(1).toLong()
        var steps = 0

        when (rule.frequency) {
            Frequency.DAILY -> {
                var date = originDate
                while (steps++ < MAX_SERIES_STEPS && !date.isAfter(windowEnd)) {
                    if (rule.byDay.isEmpty() || date.dayOfWeek.toWeekday() in rule.byDay) yield(date)
                    date = date.plusDays(interval)
                }
            }

            Frequency.WEEKLY -> {
                val weekdays: List<Weekday> = if (rule.byDay.isEmpty()) {
                    listOf(originDate.dayOfWeek.toWeekday())
                } else {
                    rule.byDay.sortedBy { it.isoDayNumber }
                }
                val anchor = originDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                var week = 0L
                while (steps < MAX_SERIES_STEPS) {
                    val weekStart = anchor.plusWeeks(week * interval)
                    if (weekStart.isAfter(windowEnd)) break
                    for (weekday in weekdays) {
                        val date = weekStart.plusDays((weekday.isoDayNumber - 1).toLong())
                        if (!date.isAfter(windowEnd)) yield(date)
                    }
                    week++
                    steps++
                }
            }

            Frequency.MONTHLY -> {
                var months = 0L
                while (steps++ < MAX_SERIES_STEPS) {
                    val month = originDate.withDayOfMonth(1).plusMonths(months * interval)
                    if (month.isAfter(windowEnd)) break
                    val datesInMonth = if (rule.byDay.isEmpty()) {
                        listOf(month.withDayOfMonth(minOf(originDate.dayOfMonth, month.lengthOfMonth())))
                    } else {
                        (1..month.lengthOfMonth())
                            .map { month.withDayOfMonth(it) }
                            .filter { it.dayOfWeek.toWeekday() in rule.byDay }
                    }
                    for (date in datesInMonth) {
                        if (!date.isAfter(windowEnd)) yield(date)
                    }
                    months++
                }
            }

            Frequency.YEARLY -> {
                var years = 0L
                while (steps++ < MAX_SERIES_STEPS) {
                    val anchorMonth = originDate.withDayOfMonth(1).plusYears(years * interval)
                    if (anchorMonth.isAfter(windowEnd)) break
                    val date = anchorMonth.withDayOfMonth(minOf(originDate.dayOfMonth, anchorMonth.lengthOfMonth()))
                    if (rule.byDay.isEmpty() || date.dayOfWeek.toWeekday() in rule.byDay) {
                        if (!date.isAfter(windowEnd)) yield(date)
                    }
                    years++
                }
            }
        }
    }

    private fun overlapsWindow(occurrence: Occurrence, window: ClosedRange<LocalDate>, zone: ZoneId): Boolean {
        val windowStart = window.start.atStartOfDay(zone).toInstant()
        val windowEnd = window.endInclusive.plusDays(1).atStartOfDay(zone).toInstant()
        return occurrence.start.toInstant() < windowEnd && windowStart < occurrence.end.toInstant()
    }
}
