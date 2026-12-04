package com.scheduler.domain.usecase

import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.model.Settings
import java.time.LocalDateTime

/** One notification that should fire at [fireAt] (device local time). */
data class Alert(
    val entryId: Long,
    val entryTitle: String,
    val type: EntryType,
    val entryDate: java.time.LocalDate,
    val fireAt: LocalDateTime,
)

object AlertPlanner {

    /**
     * Alerts still to come, soonest first. Only open entries with a time qualify.
     * Reminders always alert; tasks alert only when [Settings.taskTimeAlerts] is on.
     */
    fun plan(entries: List<Entry>, settings: Settings, now: LocalDateTime): List<Alert> =
        entries
            .asSequence()
            .filter { it.isOpen && it.time != null }
            .filter { it.type == EntryType.REMINDER || settings.taskTimeAlerts }
            .map { e ->
                val offset = (e.alertOffsetMinutes ?: settings.defaultAlertOffsetMinutes).toLong()
                Alert(e.id, e.title, e.type, e.date, LocalDateTime.of(e.date, e.time).minusMinutes(offset))
            }
            .filter { it.fireAt.isAfter(now) }
            .sortedBy { it.fireAt }
            .toList()

    /** The next time the nightly "Plan tomorrow" prompt should fire, or null when it is turned off. */
    fun nextNightly(settings: Settings, now: LocalDateTime): LocalDateTime? {
        if (!settings.nightlyEnabled) return null
        val today = LocalDateTime.of(now.toLocalDate(), settings.nightlyTime)
        return if (today.isAfter(now)) today else today.plusDays(1)
    }
}
