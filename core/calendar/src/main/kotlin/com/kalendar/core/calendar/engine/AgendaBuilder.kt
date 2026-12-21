package com.kalendar.core.calendar.engine

import com.kalendar.core.calendar.model.Occurrence
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class AgendaDay(
    val date: LocalDate,
    val items: List<Occurrence>,
) {
    val isEmpty: Boolean get() = items.isEmpty()

    val allDayItems: List<Occurrence> get() = items.filter { it.isAllDay }

    val timedItems: List<Occurrence> get() = items.filterNot { it.isAllDay }

    fun busyMinutes(zone: ZoneId): Int = timedItems.sumOf { occurrence ->
        Duration.between(occurrence.startIn(zone), occurrence.endIn(zone)).toMinutes().toInt()
    }
}

data class TimelineSlot(
    val occurrence: Occurrence,
    val startFraction: Float,
    val endFraction: Float,
)

object AgendaBuilder {

    fun build(
        occurrences: List<Occurrence>,
        window: ClosedRange<LocalDate>,
        zone: ZoneId,
    ): List<AgendaDay> {
        val byDate: Map<LocalDate, List<Occurrence>> = occurrences
            .flatMap { occurrence -> daysCovered(occurrence, window, zone).map { it to occurrence } }
            .groupBy({ it.first }, { it.second })

        return generateSequence(window.start) { date -> date.plusDays(1) }
            .takeWhile { !it.isAfter(window.endInclusive) }
            .map { date -> AgendaDay(date = date, items = byDate[date].orEmpty().sortedBy { it.start.toInstant() }) }
            .toList()
    }

    fun forDate(occurrences: List<Occurrence>, date: LocalDate, zone: ZoneId): AgendaDay =
        AgendaDay(
            date = date,
            items = occurrences.filter { it.overlapsDay(date, zone) }.sortedBy { it.start.toInstant() },
        )

    fun timeline(
        day: AgendaDay,
        zone: ZoneId,
        dayStart: LocalTime = LocalTime.of(7, 0),
        dayEnd: LocalTime = LocalTime.of(22, 0),
    ): List<TimelineSlot> {
        val windowStart = ZonedDateTime.of(day.date, dayStart, zone)
        val windowEnd = ZonedDateTime.of(day.date, dayEnd, zone)
        val total = Duration.between(windowStart, windowEnd).toMinutes().toDouble()
        if (total <= 0.0) return emptyList()

        return day.timedItems.mapNotNull { occurrence ->
            val start = occurrence.startIn(zone)
            val end = occurrence.endIn(zone)
            if (end <= windowStart || start >= windowEnd) return@mapNotNull null
            TimelineSlot(
                occurrence = occurrence,
                startFraction = (Duration.between(windowStart, start).toMinutes() / total).toFloat().coerceIn(0f, 1f),
                endFraction = (Duration.between(windowStart, end).toMinutes() / total).toFloat().coerceIn(0f, 1f),
            )
        }
    }

    private fun daysCovered(occurrence: Occurrence, window: ClosedRange<LocalDate>, zone: ZoneId): List<LocalDate> {
        val startDate = occurrence.startIn(zone).toLocalDate()
        val endLocal = occurrence.endInZone(zone)
        val endDate = if (endLocal.toLocalTime() == LocalTime.MIDNIGHT && occurrence.end.isAfter(occurrence.start)) {
            endLocal.toLocalDate().minusDays(1)
        } else {
            endLocal.toLocalDate()
        }.coerceAtLeast(startDate)

        val from = maxOf(startDate, window.start)
        val to = minOf(endDate, window.endInclusive)
        if (to.isBefore(from)) return emptyList()
        return generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
    }

    private fun Occurrence.endInZone(zone: ZoneId): ZonedDateTime = end.withZoneSameInstant(zone)
}
