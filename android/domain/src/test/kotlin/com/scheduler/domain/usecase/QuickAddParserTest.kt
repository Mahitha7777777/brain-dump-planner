package com.scheduler.domain.usecase

import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QuickAddParserTest {

    // Wednesday 14 May 2025
    private val today = LocalDate.of(2025, 5, 14)

    @Test
    fun `tomorrow and am time`() {
        val r = QuickAddParser.parse("call dentist tomorrow 10am", today)
        assertEquals("Call dentist", r.title)
        assertEquals(LocalDate.of(2025, 5, 15), r.date)
        assertEquals(LocalTime.of(10, 0), r.time)
    }

    @Test
    fun `pm time with minutes and at keyword`() {
        val r = QuickAddParser.parse("pick up kids at 5:30pm", today)
        assertEquals("Pick up kids", r.title)
        assertEquals(LocalTime.of(17, 30), r.time)
        assertNull(r.date)
    }

    @Test
    fun `twelve am and twelve pm`() {
        assertEquals(LocalTime.of(0, 15), QuickAddParser.parse("x 12:15am", today).time)
        assertEquals(LocalTime.of(12, 0), QuickAddParser.parse("x 12pm", today).time)
    }

    @Test
    fun `24 hour time`() {
        assertEquals(LocalTime.of(18, 30), QuickAddParser.parse("train 18:30", today).time)
    }

    @Test
    fun `weekday resolves to the next occurrence`() {
        assertEquals(LocalDate.of(2025, 5, 16), QuickAddParser.parse("gym friday", today).date)
    }

    @Test
    fun `same weekday means next week`() {
        assertEquals(LocalDate.of(2025, 5, 21), QuickAddParser.parse("review wednesday", today).date)
    }

    @Test
    fun `in n days`() {
        val r = QuickAddParser.parse("renew card in 3 days", today)
        assertEquals("Renew card", r.title)
        assertEquals(LocalDate.of(2025, 5, 17), r.date)
    }

    @Test
    fun `explicit day and month in both orders`() {
        assertEquals(LocalDate.of(2025, 5, 20), QuickAddParser.parse("tax 20 may", today).date)
        assertEquals(LocalDate.of(2025, 6, 2), QuickAddParser.parse("tax june 2nd", today).date)
    }

    @Test
    fun `date already passed this year rolls to next year`() {
        assertEquals(LocalDate.of(2026, 3, 1), QuickAddParser.parse("party 1 march", today).date)
    }

    @Test
    fun `impossible date is left in the title`() {
        val r = QuickAddParser.parse("deadline 31 feb", today)
        assertNull(r.date)
        assertEquals("Deadline 31 feb", r.title)
    }

    @Test
    fun `dangling preposition is removed`() {
        assertEquals("Call mom", QuickAddParser.parse("call mom on friday at 6pm", today).title)
    }

    @Test
    fun `plain text is unchanged apart from the first letter`() {
        val r = QuickAddParser.parse("buy milk", today)
        assertEquals("Buy milk", r.title)
        assertNull(r.date)
        assertNull(r.time)
    }

    @Test
    fun `input that is only a date gives an empty title`() {
        assertEquals("", QuickAddParser.parse("tomorrow", today).title)
    }
}
