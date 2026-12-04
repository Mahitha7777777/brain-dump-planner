package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryStatus
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AlertPlannerTest {

    private val now = LocalDateTime.of(2025, 5, 14, 12, 0)
    private val day = LocalDate.of(2025, 5, 14)

    private fun entry(
        id: Long,
        type: EntryType = EntryType.REMINDER,
        time: LocalTime? = LocalTime.of(15, 0),
        status: EntryStatus = EntryStatus.OPEN,
        offset: Int? = null,
        date: LocalDate = day,
    ) = Entry(id = id, type = type, title = "e$id", date = date, time = time, status = status, alertOffsetMinutes = offset)

    @Test
    fun `reminder alerts at its time`() {
        val alerts = AlertPlanner.plan(listOf(entry(1)), Settings(), now)
        assertEquals(LocalDateTime.of(2025, 5, 14, 15, 0), alerts.single().fireAt)
    }

    @Test
    fun `entry offset overrides the default`() {
        val settings = Settings(defaultAlertOffsetMinutes = 30)
        val alerts = AlertPlanner.plan(listOf(entry(1, offset = 10), entry(2)), settings, now)
        assertEquals(
            listOf(LocalTime.of(14, 30), LocalTime.of(14, 50)),
            alerts.map { it.fireAt.toLocalTime() },
        )
    }

    @Test
    fun `done, cancelled, untimed and past entries do not alert`() {
        val entries = listOf(
            entry(1, status = EntryStatus.DONE),
            entry(2, status = EntryStatus.CANCELLED),
            entry(3, time = null),
            entry(4, time = LocalTime.of(9, 0)),
        )
        assertEquals(emptyList(), AlertPlanner.plan(entries, Settings(), now))
    }

    @Test
    fun `tasks alert only when the setting is on`() {
        val task = entry(1, type = EntryType.TASK)
        assertEquals(1, AlertPlanner.plan(listOf(task), Settings(taskTimeAlerts = true), now).size)
        assertEquals(0, AlertPlanner.plan(listOf(task), Settings(taskTimeAlerts = false), now).size)
    }

    @Test
    fun `alerts are sorted soonest first`() {
        val entries = listOf(entry(1, time = LocalTime.of(18, 0)), entry(2, time = LocalTime.of(13, 0)))
        assertEquals(listOf(2L, 1L), AlertPlanner.plan(entries, Settings(), now).map { it.entryId })
    }

    @Test
    fun `nightly fires today if still ahead, otherwise tomorrow`() {
        val settings = Settings(nightlyTime = LocalTime.of(22, 0))
        assertEquals(LocalDateTime.of(2025, 5, 14, 22, 0), AlertPlanner.nextNightly(settings, now))
        assertEquals(
            LocalDateTime.of(2025, 5, 15, 22, 0),
            AlertPlanner.nextNightly(settings, LocalDateTime.of(2025, 5, 14, 22, 0)),
        )
    }

    @Test
    fun `nightly disabled gives null`() {
        assertNull(AlertPlanner.nextNightly(Settings(nightlyEnabled = false), now))
    }
}
