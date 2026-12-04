package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class StatsCalculatorTest {

    private val today = LocalDate.of(2025, 5, 14)
    private fun d(day: Int) = LocalDate.of(2025, 5, day)

    private fun task(day: Int, status: EntryStatus, category: Long? = null) =
        Entry(type = EntryType.TASK, title = "t", date = d(day), status = status, categoryId = category)

    @Test
    fun `completion rate ignores cancelled and future tasks`() {
        val entries = listOf(
            task(5, EntryStatus.DONE), task(6, EntryStatus.DONE), task(7, EntryStatus.DONE),
            task(8, EntryStatus.OPEN),
            task(9, EntryStatus.CANCELLED),
            task(20, EntryStatus.OPEN),
        )
        val s = StatsCalculator.compute(entries, d(1), d(31), today, DayOfWeek.SUNDAY)
        assertEquals(3, s.done)
        assertEquals(1, s.cancelled)
        assertEquals(1, s.overdue)
        assertEquals(75, s.completionPercent)
    }

    @Test
    fun `reminders are not counted`() {
        val reminder = Entry(type = EntryType.REMINDER, title = "r", date = d(5), status = EntryStatus.DONE)
        val s = StatsCalculator.compute(listOf(reminder), d(1), d(31), today, DayOfWeek.SUNDAY)
        assertEquals(0, s.done)
    }

    @Test
    fun `no tasks gives zero percent`() {
        assertEquals(0, StatsCalculator.compute(emptyList(), d(1), d(31), today, DayOfWeek.SUNDAY).completionPercent)
    }

    @Test
    fun `per week buckets follow the chosen week start`() {
        // 4 May 2025 is a Sunday. Done on Sat 3 May, Sun 4 May and Mon 5 May.
        val entries = listOf(task(3, EntryStatus.DONE), task(4, EntryStatus.DONE), task(5, EntryStatus.DONE))
        val sunday = StatsCalculator.compute(entries, d(1), d(10), today, DayOfWeek.SUNDAY)
        assertEquals(listOf(1, 2), sunday.perWeek.map { it.done })
        val monday = StatsCalculator.compute(entries, d(1), d(10), today, DayOfWeek.MONDAY)
        assertEquals(listOf(2, 1), monday.perWeek.map { it.done })
    }

    @Test
    fun `done by category`() {
        val entries = listOf(task(5, EntryStatus.DONE, 1), task(6, EntryStatus.DONE, 1), task(7, EntryStatus.DONE))
        val s = StatsCalculator.compute(entries, d(1), d(31), today, DayOfWeek.SUNDAY)
        assertEquals(mapOf<Long?, Int>(1L to 2, null to 1), s.doneByCategory)
    }
}
