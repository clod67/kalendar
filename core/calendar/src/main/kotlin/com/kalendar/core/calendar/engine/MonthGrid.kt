package com.kalendar.core.calendar.engine

import com.kalendar.core.calendar.model.Weekday
import com.kalendar.core.calendar.model.rotateTo
import com.kalendar.core.calendar.model.weekOrder
import java.time.LocalDate
import java.time.YearMonth

data class DayCell(
    val date: LocalDate,
    val inMonth: Boolean,
    val weekend: Boolean,
    val isToday: Boolean = false,
)

data class MonthGrid(
    val month: YearMonth,
    val weekStart: Weekday,
    val weeks: List<List<DayCell>>,
) {
    val days: List<DayCell> get() = weeks.flatten()

    val label: String get() = "${month.month.name.lowercase().replaceFirstChar(Char::uppercase)} ${month.year}"

    fun weekIndexFor(date: LocalDate): Int? =
        weeks.indexOfFirst { week -> week.any { it.date == date } }.takeIf { it >= 0 }

    fun cellFor(date: LocalDate): DayCell? = days.firstOrNull { it.date == date }
}

object MonthGridFactory {

    fun of(
        month: YearMonth,
        weekStart: Weekday = Weekday.MONDAY,
        today: LocalDate? = null,
    ): MonthGrid {
        val firstOfMonth = month.atDay(1)
        val leadingDays = firstOfMonth.dayOfWeek.let { Weekday.of(it).rotateTo(weekStart) }
        val gridStart = firstOfMonth.minusDays(leadingDays.toLong())
        val lastOfMonth = month.atEndOfMonth()
        val trailingDays = lastOfMonth.dayOfWeek
            .let { Weekday.of(it) }
            .let { (6 - it.rotateTo(weekStart)) }

        val totalDays = leadingDays + month.lengthOfMonth() + trailingDays
        val weeks = (0 until totalDays / 7).map { weekIndex ->
            (0 until 7).map { dayIndex ->
                val date = gridStart.plusDays((weekIndex * 7 + dayIndex).toLong())
                DayCell(
                    date = date,
                    inMonth = YearMonth.from(date) == month,
                    weekend = Weekday.of(date.dayOfWeek).isWeekend,
                    isToday = date == today,
                )
            }
        }
        return MonthGrid(month = month, weekStart = weekStart, weeks = weeks)
    }

    fun weekdayLabels(weekStart: Weekday): List<String> =
        weekOrder(weekStart).map { it.name.take(1) + it.name.drop(1).take(1).lowercase() }
}
