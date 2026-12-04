package com.scheduler.domain.usecase

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals

class CalendarMathTest {

    @Test
    fun `month grid has 42 days starting on the chosen weekday`() {
        val sunday = CalendarMath.monthGrid(YearMonth.of(2025, 5), DayOfWeek.SUNDAY)
        assertEquals(42, sunday.size)
        assertEquals(LocalDate.of(2025, 4, 27), sunday.first())
        val monday = CalendarMath.monthGrid(YearMonth.of(2025, 5), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2025, 4, 28), monday.first())
        assertEquals(LocalDate.of(2025, 5, 31), monday.last { it.month.value == 5 })
    }

    @Test
    fun `month starting on the week start has no leading days`() {
        // 1 June 2025 is a Sunday
        assertEquals(LocalDate.of(2025, 6, 1), CalendarMath.monthGrid(YearMonth.of(2025, 6), DayOfWeek.SUNDAY).first())
    }

    @Test
    fun `week contains the date and respects week start`() {
        val date = LocalDate.of(2025, 5, 14) // Wednesday
        assertEquals(LocalDate.of(2025, 5, 11), CalendarMath.weekOf(date, DayOfWeek.SUNDAY).first())
        assertEquals(LocalDate.of(2025, 5, 12), CalendarMath.weekOf(date, DayOfWeek.MONDAY).first())
        assertEquals(7, CalendarMath.weekOf(date, DayOfWeek.MONDAY).size)
    }

    @Test
    fun `night rolls over at 5 AM`() {
        assertEquals(LocalDate.of(2025, 5, 13), PlanningStreak.nightOf(LocalDateTime.of(2025, 5, 14, 1, 30)))
        assertEquals(LocalDate.of(2025, 5, 14), PlanningStreak.nightOf(LocalDateTime.of(2025, 5, 14, 5, 0)))
        assertEquals(LocalDate.of(2025, 5, 14), PlanningStreak.nightOf(LocalDateTime.of(2025, 5, 14, 23, 0)))
    }
}
