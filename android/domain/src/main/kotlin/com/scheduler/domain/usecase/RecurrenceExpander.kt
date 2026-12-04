package com.scheduler.domain.usecase

import com.scheduler.domain.model.Frequency
import com.scheduler.domain.model.Recurrence
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

/** Computes which dates a repeat rule produces. Pure date arithmetic, no storage. */
object RecurrenceExpander {

    /** Dates in [from, to] (inclusive) on which [rule], starting at [start], occurs. */
    fun occurrences(start: LocalDate, rule: Recurrence, from: LocalDate, to: LocalDate): List<LocalDate> {
        if (to.isBefore(from)) return emptyList()
        val last = rule.endDate?.let { minOf(it, to) } ?: to
        // A count limit depends on every earlier occurrence, so scan from the start.
        val scanFrom = if (rule.count != null) start else maxOf(start, from)
        if (last.isBefore(scanFrom)) return emptyList()

        val result = mutableListOf<LocalDate>()
        var seen = 0
        var day = scanFrom
        while (!day.isAfter(last)) {
            if (matches(start, rule, day)) {
                seen++
                if (rule.count != null && seen > rule.count) break
                if (!day.isBefore(from)) result += day
            }
            day = day.plusDays(1)
        }
        return result
    }

    private fun matches(start: LocalDate, rule: Recurrence, day: LocalDate): Boolean {
        if (day.isBefore(start)) return false
        return when (rule.frequency) {
            Frequency.DAILY -> ChronoUnit.DAYS.between(start, day) % rule.interval == 0L

            Frequency.WEEKLY -> {
                val days = rule.weekdays.ifEmpty { setOf(start.dayOfWeek) }
                val startWeek = start.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val dayWeek = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                day.dayOfWeek in days && ChronoUnit.WEEKS.between(startWeek, dayWeek) % rule.interval == 0L
            }

            Frequency.MONTHLY -> {
                val months = ChronoUnit.MONTHS.between(YearMonth.from(start), YearMonth.from(day))
                // A rule on the 31st falls on the last day of shorter months.
                val target = minOf(start.dayOfMonth, YearMonth.from(day).lengthOfMonth())
                months % rule.interval == 0L && day.dayOfMonth == target
            }
        }
    }
}
