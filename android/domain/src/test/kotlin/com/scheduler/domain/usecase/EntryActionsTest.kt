package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Frequency
import com.scheduler.domain.model.Recurrence
import kotlinx.coroutines.test.runTest
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EntryActionsTest {

    private val now = Instant.parse("2025-05-14T10:00:00Z")
    private val repo = FakeEntryRepository()
    private val actions = EntryActions(repo) { now }

    private fun d(day: Int) = LocalDate.of(2025, 5, day)
    private fun task(title: String, date: LocalDate) = Entry(type = EntryType.TASK, title = title, date = date)
    private fun daily() = Recurrence(frequency = Frequency.DAILY)

    /** A daily "Gym" starting 12 May; returns the expanded occurrences for 12 to 18 May. */
    private suspend fun seriesWeek(): List<Entry> {
        actions.create(task("Gym", d(12)), daily())
        return repo.expanded(d(12), d(18))
    }

    private fun List<Entry>.on(day: Int) = first { it.date == d(day) }

    @Test
    fun `completing a single entry stores status and time`() = runTest {
        val id = actions.create(task("Report", d(14)), null)
        actions.setDone(repo.get(id)!!, true)
        val e = repo.get(id)!!
        assertEquals(EntryStatus.DONE, e.status)
        assertEquals(now, e.completedAt)
    }

    @Test
    fun `cancel then restore`() = runTest {
        val id = actions.create(task("Old", d(14)), null)
        actions.cancel(repo.get(id)!!)
        assertEquals(EntryStatus.CANCELLED, repo.get(id)!!.status)
        actions.restore(repo.get(id)!!)
        assertEquals(EntryStatus.OPEN, repo.get(id)!!.status)
    }

    @Test
    fun `completing one occurrence leaves the others open`() = runTest {
        val week = seriesWeek()
        actions.setDone(week.on(14), true)
        val after = repo.expanded(d(12), d(18))
        assertEquals(EntryStatus.DONE, after.on(14).status)
        assertEquals(EntryStatus.OPEN, after.on(13).status)
        assertEquals(EntryStatus.OPEN, after.on(15).status)
        assertEquals(7, after.size)
    }

    @Test
    fun `undoing an occurrence removes its override`() = runTest {
        val week = seriesWeek()
        actions.setDone(week.on(14), true)
        actions.setDone(repo.expanded(d(14), d(14)).single(), false)
        assertTrue(repo.overrides.isEmpty())
    }

    @Test
    fun `delete this occurrence hides only that day`() = runTest {
        val week = seriesWeek()
        actions.delete(week.on(14), EditScope.THIS)
        val after = repo.expanded(d(12), d(18))
        assertEquals(6, after.size)
        assertTrue(after.none { it.date == d(14) })
    }

    @Test
    fun `delete this and following ends the series the day before`() = runTest {
        val week = seriesWeek()
        actions.delete(week.on(15), EditScope.THIS_AND_FOLLOWING)
        val after = repo.expanded(d(12), d(31))
        assertEquals(listOf(12, 13, 14).map { d(it) }, after.map { it.date })
    }

    @Test
    fun `delete all removes the series`() = runTest {
        val week = seriesWeek()
        actions.delete(week.on(14), EditScope.ALL)
        assertTrue(repo.entries.isEmpty())
        assertTrue(repo.rules.isEmpty())
    }

    @Test
    fun `this-and-following on the first occurrence deletes everything`() = runTest {
        val week = seriesWeek()
        actions.delete(week.on(12), EditScope.THIS_AND_FOLLOWING)
        assertTrue(repo.entries.isEmpty())
        assertTrue(repo.rules.isEmpty())
    }

    @Test
    fun `edit this occurrence detaches it and keeps the rest`() = runTest {
        val week = seriesWeek()
        val gym14 = week.on(14)
        actions.update(gym14, gym14.copy(title = "Gym (late)"), daily(), EditScope.THIS)
        val after = repo.expanded(d(12), d(18))
        assertEquals(7, after.size)
        assertEquals("Gym (late)", after.on(14).title)
        assertNull(after.on(14).recurrenceId)
        assertEquals("Gym", after.on(15).title)
    }

    @Test
    fun `edit all changes the title everywhere and keeps the start date`() = runTest {
        val week = seriesWeek()
        val gym14 = week.on(14)
        actions.update(gym14, gym14.copy(title = "Workout"), daily(), EditScope.ALL)
        val after = repo.expanded(d(12), d(18))
        assertTrue(after.all { it.title == "Workout" })
        assertEquals(d(12), after.first().date)
    }

    @Test
    fun `edit this and following splits the series`() = runTest {
        val week = seriesWeek()
        val gym15 = week.on(15)
        actions.update(gym15, gym15.copy(title = "Run"), daily(), EditScope.THIS_AND_FOLLOWING)
        val after = repo.expanded(d(12), d(18))
        assertEquals(listOf("Gym", "Gym", "Gym", "Run", "Run", "Run", "Run"), after.map { it.title })
    }

    @Test
    fun `dragging one occurrence to another day moves only that one`() = runTest {
        val week = seriesWeek()
        actions.move(week.on(14), d(20), EditScope.THIS)
        val after = repo.expanded(d(12), d(21))
        assertTrue(after.none { it.date == d(14) && it.recurrenceId == null })
        assertNotNull(after.firstOrNull { it.date == d(20) && it.recurrenceId == null })
    }

    @Test
    fun `moving a normal entry changes its date`() = runTest {
        val id = actions.create(task("Report", d(14)), null)
        actions.move(repo.get(id)!!, d(16), EditScope.ALL)
        assertEquals(d(16), repo.get(id)!!.date)
    }

    @Test
    fun `removing the rule turns a series into one entry`() = runTest {
        val week = seriesWeek()
        val gym14 = week.on(14)
        actions.update(gym14, gym14, null, EditScope.ALL)
        assertTrue(repo.rules.isEmpty())
        assertEquals(1, repo.expanded(d(12), d(18)).size)
    }

    @Test
    fun `weekly rule keeps its weekdays when only the title changes`() = runTest {
        val rule = Recurrence(frequency = Frequency.WEEKLY, weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        actions.create(task("Gym", d(12)), rule)
        val first = repo.expanded(d(12), d(12)).single()
        actions.update(first, first.copy(title = "Lift"), rule, EditScope.ALL)
        assertEquals(listOf(12, 16), repo.expanded(d(12), d(18)).map { it.date.dayOfMonth })
    }
}
