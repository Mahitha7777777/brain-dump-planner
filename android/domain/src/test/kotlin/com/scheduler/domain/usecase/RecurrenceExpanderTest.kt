package com.scheduler.domain.usecase

import com.scheduler.domain.model.Frequency
import com.scheduler.domain.model.Recurrence
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class RecurrenceExpanderTest {

    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)

    @Test
    fun `daily every 2 days`() {
        val rule = Recurrence(frequency = Frequency.DAILY, interval = 2)
        val result = RecurrenceExpander.occurrences(d(2025, 5, 1), rule, d(2025, 5, 1), d(2025, 5, 9))
        assertEquals(listOf(1, 3, 5, 7, 9).map { d(2025, 5, it) }, result)
    }

    @Test
    fun `range starting after the start date keeps the interval alignment`() {
        val rule = Recurrence(frequency = Frequency.DAILY, interval = 2)
        val result = RecurrenceExpander.occurrences(d(2025, 5, 1), rule, d(2025, 5, 4), d(2025, 5, 8))
        assertEquals(listOf(5, 7).map { d(2025, 5, it) }, result)
    }

    @Test
    fun `weekly on mon wed fri`() {
        val rule = Recurrence(
            frequency = Frequency.WEEKLY,
            weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
        )
        // 12 May 2025 is a Monday
        val result = RecurrenceExpander.occurrences(d(2025, 5, 12), rule, d(2025, 5, 12), d(2025, 5, 18))
        assertEquals(listOf(12, 14, 16).map { d(2025, 5, it) }, result)
    }

    @Test
    fun `weekly defaults to the start weekday`() {
        val rule = Recurrence(frequency = Frequency.WEEKLY)
        val result = RecurrenceExpander.occurrences(d(2025, 5, 14), rule, d(2025, 5, 14), d(2025, 6, 4))
        assertEquals(listOf(d(2025, 5, 14), d(2025, 5, 21), d(2025, 5, 28), d(2025, 6, 4)), result)
    }

    @Test
    fun `every other week`() {
        val rule = Recurrence(frequency = Frequency.WEEKLY, interval = 2)
        val result = RecurrenceExpander.occurrences(d(2025, 5, 14), rule, d(2025, 5, 14), d(2025, 6, 11))
        assertEquals(listOf(d(2025, 5, 14), d(2025, 5, 28), d(2025, 6, 11)), result)
    }

    @Test
    fun `monthly on the 31st falls on the last day of shorter months`() {
        val rule = Recurrence(frequency = Frequency.MONTHLY)
        val result = RecurrenceExpander.occurrences(d(2025, 1, 31), rule, d(2025, 1, 1), d(2025, 4, 30))
        assertEquals(listOf(d(2025, 1, 31), d(2025, 2, 28), d(2025, 3, 31), d(2025, 4, 30)), result)
    }

    @Test
    fun `end date is inclusive`() {
        val rule = Recurrence(frequency = Frequency.DAILY, endDate = d(2025, 5, 3))
        val result = RecurrenceExpander.occurrences(d(2025, 5, 1), rule, d(2025, 5, 1), d(2025, 5, 10))
        assertEquals(listOf(1, 2, 3).map { d(2025, 5, it) }, result)
    }

    @Test
    fun `count limits total occurrences even when the range starts later`() {
        val rule = Recurrence(frequency = Frequency.DAILY, count = 5)
        val result = RecurrenceExpander.occurrences(d(2025, 5, 1), rule, d(2025, 5, 4), d(2025, 5, 31))
        assertEquals(listOf(4, 5).map { d(2025, 5, it) }, result)
    }

    @Test
    fun `nothing before the start date`() {
        val rule = Recurrence(frequency = Frequency.DAILY)
        assertTrue(RecurrenceExpander.occurrences(d(2025, 6, 1), rule, d(2025, 5, 1), d(2025, 5, 31)).isEmpty())
    }

    @Test
    fun `end date and count together are rejected`() {
        assertFailsWith<IllegalArgumentException> {
            Recurrence(frequency = Frequency.DAILY, endDate = d(2025, 6, 1), count = 3)
        }
    }
}
