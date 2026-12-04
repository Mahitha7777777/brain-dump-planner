package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class CarryOverAndStreakTest {

    private val today = LocalDate.of(2025, 5, 14)
    private val now = Instant.parse("2025-05-14T16:30:00Z")

    private fun task(id: Long, title: String, status: EntryStatus = EntryStatus.OPEN, date: LocalDate = today) =
        Entry(id = id, type = EntryType.TASK, title = title, date = date, status = status)

    @Test
    fun `candidates are only open tasks of that day`() {
        val entries = listOf(
            task(1, "open today"),
            task(2, "done today", EntryStatus.DONE),
            task(3, "cancelled today", EntryStatus.CANCELLED),
            task(4, "open tomorrow", date = today.plusDays(1)),
            Entry(id = 5, type = EntryType.REMINDER, title = "reminder", date = today),
        )
        assertEquals(listOf(1L), CarryOver.candidates(entries, today).map { it.id })
    }

    @Test
    fun `keep changes nothing`() {
        val e = task(1, "a")
        assertEquals(e, CarryOver.apply(e, CarryOverChoice.Keep, now))
    }

    @Test
    fun `move changes only the date`() {
        val e = task(1, "a")
        val moved = CarryOver.apply(e, CarryOverChoice.MoveTo(today.plusDays(1)), now)
        assertEquals(today.plusDays(1), moved.date)
        assertEquals(EntryStatus.OPEN, moved.status)
    }

    @Test
    fun `cancel keeps the entry and records when`() {
        val cancelled = CarryOver.apply(task(1, "a"), CarryOverChoice.Cancel, now)
        assertEquals(EntryStatus.CANCELLED, cancelled.status)
        assertEquals(now, cancelled.cancelledAt)
        assertEquals(today, cancelled.date)
    }

    @Test
    fun `complete then reopen clears timestamps`() {
        val done = task(1, "a").complete(now)
        assertEquals(now, done.completedAt)
        val reopened = done.reopen()
        assertEquals(EntryStatus.OPEN, reopened.status)
        assertNull(reopened.completedAt)
    }

    @Test
    fun `blank title is rejected`() {
        assertFailsWith<IllegalArgumentException> { task(1, "   ") }
    }

    @Test
    fun `streak counts back from today when tonight is planned`() {
        val planned = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(4))
        assertEquals(3, PlanningStreak.current(planned, today))
    }

    @Test
    fun `streak is still alive before tonight is planned`() {
        val planned = setOf(today.minusDays(1), today.minusDays(2))
        assertEquals(2, PlanningStreak.current(planned, today))
    }

    @Test
    fun `streak resets after a missed night`() {
        val planned = setOf(today.minusDays(2), today.minusDays(3))
        assertEquals(0, PlanningStreak.current(planned, today))
    }
}
