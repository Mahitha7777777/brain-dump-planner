package com.scheduler.domain.usecase

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

object CalendarMath {

    /** The 7 days of the week containing [date]. */
    fun weekOf(date: LocalDate, weekStart: DayOfWeek): List<LocalDate> {
        val first = date.with(TemporalAdjusters.previousOrSame(weekStart))
        return List(7) { first.plusDays(it.toLong()) }
    }

    /** Six full weeks that cover [month], so the grid height never changes between months. */
    fun monthGrid(month: YearMonth, weekStart: DayOfWeek): List<LocalDate> {
        val first = month.atDay(1).with(TemporalAdjusters.previousOrSame(weekStart))
        return List(42) { first.plusDays(it.toLong()) }
    }

    fun orderedWeekdays(weekStart: DayOfWeek): List<DayOfWeek> = List(7) { weekStart.plus(it.toLong()) }
}
