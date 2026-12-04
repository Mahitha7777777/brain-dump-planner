package com.scheduler.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.scheduler.app.SchedulerApp
import com.scheduler.domain.model.Entry
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.usecase.AlertPlanner
import com.scheduler.domain.usecase.CarryOver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Runs [block] off the main thread and keeps the process alive until it finishes. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try {
            block()
        } finally {
            pending.finish()
        }
    }
}

private fun Context.container() = (applicationContext as SchedulerApp).container

private suspend fun findOccurrence(context: Context, entryId: Long, epochDay: Long): Entry? {
    val day = LocalDate.ofEpochDay(epochDay)
    return context.container().entries.observeBetween(day, day).first().firstOrNull { it.id == entryId }
}

/** Fires for reminder/task alerts and for the nightly "Plan tomorrow" prompt. */
class AlertReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        async {
            val container = context.container()
            when (intent.action) {
                NotifyIntents.ACTION_NIGHTLY -> {
                    val today = LocalDate.now()
                    val openToday = CarryOver.candidates(container.entries.observeBetween(today, today).first(), today).size
                    container.notifications.showNightly(openToday)
                    // Arm tomorrow's prompt so it keeps repeating even if the app is never opened.
                    val settings = container.settings.settings.first()
                    container.alarms.scheduleNightly(AlertPlanner.nextNightly(settings, LocalDateTime.now()))
                }

                NotifyIntents.ACTION_ALERT -> {
                    val entryId = intent.getLongExtra(NotifyIntents.EXTRA_ENTRY_ID, -1)
                    val epochDay = intent.getLongExtra(NotifyIntents.EXTRA_EPOCH_DAY, -1)
                    val title = intent.getStringExtra(NotifyIntents.EXTRA_TITLE) ?: return@async
                    val type = runCatching { EntryType.valueOf(intent.getStringExtra(NotifyIntents.EXTRA_TYPE).orEmpty()) }
                        .getOrDefault(EntryType.REMINDER)
                    // The entry may have been completed, moved or deleted since the alarm was set.
                    val current = findOccurrence(context, entryId, epochDay)
                    if (current != null && current.isOpen) {
                        container.notifications.showAlert(entryId, epochDay, current.title.ifBlank { title }, type)
                    }
                }
            }
        }
    }
}

/** Handles the buttons on notifications. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        async {
            val container = context.container()
            val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)
            val entryId = intent.getLongExtra(NotifyIntents.EXTRA_ENTRY_ID, -1)
            val epochDay = intent.getLongExtra(NotifyIntents.EXTRA_EPOCH_DAY, -1)

            when (intent.action) {
                NotifyIntents.ACTION_DONE ->
                    findOccurrence(context, entryId, epochDay)?.let { container.actions.setDone(it, true) }

                NotifyIntents.ACTION_SNOOZE -> {
                    val title = intent.getStringExtra(NotifyIntents.EXTRA_TITLE) ?: return@async
                    val type = runCatching { EntryType.valueOf(intent.getStringExtra(NotifyIntents.EXTRA_TYPE).orEmpty()) }
                        .getOrDefault(EntryType.REMINDER)
                    container.alarms.snoozeAlert(entryId, epochDay, title, type, NotifyIntents.SNOOZE_ALERT_MINUTES)
                }

                NotifyIntents.ACTION_SNOOZE_NIGHTLY -> container.alarms.snoozeNightly(NotifyIntents.SNOOZE_NIGHTLY_MINUTES)
            }
            if (notificationId >= 0) container.notifications.cancel(notificationId)
        }
    }
}

/** After a reboot, app update or clock change the system forgets alarms, so register them again. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // The receiver is exported so the system can reach it. Ignore anything a third-party app might send.
        if (intent.action !in SYSTEM_EVENTS) return
        async { context.container().coordinator.syncOnce() }
    }

    private companion object {
        val SYSTEM_EVENTS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
        )
    }
}
