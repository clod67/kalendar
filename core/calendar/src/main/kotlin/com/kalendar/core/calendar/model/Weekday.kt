package com.kalendar.core.calendar.model

import kotlinx.serialization.Serializable
import java.time.DayOfWeek

@Serializable
enum class Weekday(val isoDayNumber: Int) {
    MONDAY(1),
    TUESDAY(2),
    WEDNESDAY(3),
    THURSDAY(4),
    FRIDAY(5),
    SATURDAY(6),
    SUNDAY(7),
    ;

    val dayOfWeek: DayOfWeek get() = DayOfWeek.of(isoDayNumber)

    val isWeekend: Boolean get() = this == SATURDAY || this == SUNDAY

    companion object {
        fun of(dayOfWeek: DayOfWeek): Weekday = entries[dayOfWeek.value - 1]

        val businessWeek: List<Weekday> = listOf(MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY)
    }
}

fun DayOfWeek.toWeekday(): Weekday = Weekday.of(this)

fun Weekday.rotateTo(weekStart: Weekday): Int = (isoDayNumber - weekStart.isoDayNumber + 7) % 7

fun weekOrder(weekStart: Weekday): List<Weekday> =
    (0..6).map { offset -> Weekday.entries[(weekStart.isoDayNumber - 1 + offset) % 7] }
