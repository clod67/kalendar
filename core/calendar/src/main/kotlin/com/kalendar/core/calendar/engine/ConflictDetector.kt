package com.kalendar.core.calendar.engine

import com.kalendar.core.calendar.model.Occurrence
import java.time.Duration

data class Conflict(
    val first: Occurrence,
    val second: Occurrence,
) {
    val overlap: Duration
        get() {
            val start = maxOf(first.start.toInstant(), second.start.toInstant())
            val end = minOf(first.end.toInstant(), second.end.toInstant())
            return Duration.between(start, end)
        }

    val sameCalendar: Boolean get() = first.event.calendarId == second.event.calendarId
}

object ConflictDetector {

    fun detect(occurrences: List<Occurrence>, includeAllDay: Boolean = false): List<Conflict> {
        val candidates = occurrences
            .filter { includeAllDay || !it.isAllDay }
            .sortedBy { it.start.toInstant() }

        val conflicts = mutableListOf<Conflict>()
        val active = mutableListOf<Occurrence>()

        for (occurrence in candidates) {
            active.removeAll { it.end.toInstant() <= occurrence.start.toInstant() }
            for (other in active) {
                if (other.overlaps(occurrence)) {
                    conflicts += Conflict(first = other, second = occurrence)
                }
            }
            active += occurrence
        }
        return conflicts.distinctBy { setOf(it.first.event.id.value, it.first.start.toInstant(), it.second.event.id.value, it.second.start.toInstant()) }
    }

    fun hasConflicts(occurrences: List<Occurrence>, includeAllDay: Boolean = false): Boolean =
        detect(occurrences, includeAllDay).isNotEmpty()
}
