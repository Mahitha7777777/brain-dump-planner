package com.scheduler.app.notify

import com.scheduler.domain.repository.EntryRepository
import com.scheduler.domain.repository.SettingsRepository
import com.scheduler.domain.usecase.AlertPlanner
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime

/** Keeps the system alarms equal to what [AlertPlanner] says should be scheduled. */
class AlarmCoordinator(
    private val entries: EntryRepository,
    private val settings: SettingsRepository,
    private val alarms: AlarmScheduler,
    private val horizonDays: Long = 30,
) {
    /** One-shot, for receivers that have to finish quickly (boot, time change). */
    suspend fun syncOnce() {
        val today = LocalDate.now()
        apply(entries.observeBetween(today, today.plusDays(horizonDays)).first(), settings.settings.first())
    }

    /** Runs until cancelled, re-syncing on every change to entries or settings. */
    suspend fun keepSynced() {
        val today = LocalDate.now()
        combine(entries.observeBetween(today, today.plusDays(horizonDays)), settings.settings) { e, s -> e to s }
            .collectLatest { (e, s) -> apply(e, s) }
    }

    private fun apply(
        entries: List<com.scheduler.domain.model.Entry>,
        settings: com.scheduler.domain.model.Settings,
    ) {
        val now = LocalDateTime.now()
        alarms.sync(AlertPlanner.plan(entries, settings, now), AlertPlanner.nextNightly(settings, now))
    }
}
