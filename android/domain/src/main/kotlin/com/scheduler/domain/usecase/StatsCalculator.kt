package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

data class WeekStat(val weekStart: LocalDate, val done: Int)

data class Stats(
    val done: Int,
    val cancelled: Int,
    /** Open tasks whose day has passed. */
    val overdue: Int,
    /** done / (done + overdue) as a whole percent. Cancelled and future tasks are ignored. */
    val completionPercent: Int,
    val perWeek: List<WeekStat>,
    /** Done tasks per category id (null = uncategorised). */
    val doneByCategory: Map<Long?, Int>,
)

/** Statistics over tasks only; reminders are alerts, not goals. */
object StatsCalculator {

    fun compute(entries: List<Entry>, from: LocalDate, to: LocalDate, today: LocalDate, weekStart: DayOfWeek): Stats {
        val tasks = entries.filter { it.type == EntryType.TASK && it.date >= from && it.date <= to }
        val done = tasks.filter { it.status == EntryStatus.DONE }
        val cancelled = tasks.count { it.status == EntryStatus.CANCELLED }
        val overdue = tasks.count { it.status == EntryStatus.OPEN && it.date.isBefore(today) }
        val rate = if (done.size + overdue == 0) 0 else Math.round(done.size * 100f / (done.size + overdue))

        val firstWeek = from.with(TemporalAdjusters.previousOrSame(weekStart))
        val doneByWeek = done.groupingBy { it.date.with(TemporalAdjusters.previousOrSame(weekStart)) }.eachCount()
        val weeks = generateSequence(firstWeek) { it.plusWeeks(1) }.takeWhile { !it.isAfter(to) }
            .map { WeekStat(it, doneByWeek[it] ?: 0) }.toList()

        return Stats(
            done = done.size,
            cancelled = cancelled,
            overdue = overdue,
            completionPercent = rate,
            perWeek = weeks,
            doneByCategory = done.groupingBy { it.categoryId }.eachCount(),
        )
    }
}
