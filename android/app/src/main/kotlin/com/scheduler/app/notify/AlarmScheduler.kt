package com.scheduler.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.scheduler.domain.model.EntryType
import com.scheduler.domain.usecase.Alert
import java.time.LocalDateTime
import java.time.ZoneId

/** Intent extras and actions shared by the notification classes. */
object NotifyIntents {
    const val ACTION_ALERT = "com.scheduler.app.ALERT"
    const val ACTION_NIGHTLY = "com.scheduler.app.NIGHTLY"
    const val ACTION_DONE = "com.scheduler.app.DONE"
    const val ACTION_SNOOZE = "com.scheduler.app.SNOOZE"
    const val ACTION_SNOOZE_NIGHTLY = "com.scheduler.app.SNOOZE_NIGHTLY"

    const val EXTRA_ENTRY_ID = "entryId"
    const val EXTRA_EPOCH_DAY = "epochDay"
    const val EXTRA_TITLE = "title"
    const val EXTRA_TYPE = "type"
    const val EXTRA_OPEN_TONIGHT = "openTonight"

    const val SNOOZE_ALERT_MINUTES = 10L
    const val SNOOZE_NIGHTLY_MINUTES = 15L
}

/**
 * Registers alarms with the system. Each alert has a stable identity (a URI), so registering
 * it again replaces the old alarm, and alarms for entries that disappeared can be cancelled.
 */
class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = context.getSharedPreferences("alarm_registry", Context.MODE_PRIVATE)

    /** Makes the registered alarms equal to [alerts] plus the optional [nightly] prompt. */
    @Synchronized
    fun sync(alerts: List<Alert>, nightly: LocalDateTime?) {
        val wanted = linkedMapOf<String, () -> Unit>()
        alerts.forEach { a ->
            val key = "a:${a.entryId}:${a.entryDate.toEpochDay()}"
            wanted[key] = {
                val intent = alertIntent(key, NotifyIntents.ACTION_ALERT)
                    .putExtra(NotifyIntents.EXTRA_ENTRY_ID, a.entryId)
                    .putExtra(NotifyIntents.EXTRA_EPOCH_DAY, a.entryDate.toEpochDay())
                    .putExtra(NotifyIntents.EXTRA_TITLE, a.entryTitle)
                    .putExtra(NotifyIntents.EXTRA_TYPE, a.type.name)
                setAlarm(a.fireAt.toMillis(), pending(intent))
            }
        }
        if (nightly != null) {
            wanted[NIGHTLY_KEY] = {
                setAlarm(nightly.toMillis(), pending(alertIntent(NIGHTLY_KEY, NotifyIntents.ACTION_NIGHTLY)))
            }
        }

        val previous = prefs.getStringSet(REGISTRY, emptySet()).orEmpty()
        (previous - wanted.keys).forEach { cancel(it) }
        wanted.values.forEach { it() }
        prefs.edit().putStringSet(REGISTRY, wanted.keys.toSet()).apply()
    }

    /** Re-arms only the nightly prompt, used right after it fired. */
    fun scheduleNightly(at: LocalDateTime?) {
        if (at == null) {
            cancel(NIGHTLY_KEY)
        } else {
            setAlarm(at.toMillis(), pending(alertIntent(NIGHTLY_KEY, NotifyIntents.ACTION_NIGHTLY)))
        }
        val keys = prefs.getStringSet(REGISTRY, emptySet()).orEmpty().toMutableSet()
        if (at == null) keys.remove(NIGHTLY_KEY) else keys.add(NIGHTLY_KEY)
        prefs.edit().putStringSet(REGISTRY, keys).apply()
    }

    fun snoozeAlert(entryId: Long, epochDay: Long, title: String, type: EntryType, minutes: Long) {
        val key = "s:$entryId:$epochDay"
        val intent = alertIntent(key, NotifyIntents.ACTION_ALERT)
            .putExtra(NotifyIntents.EXTRA_ENTRY_ID, entryId)
            .putExtra(NotifyIntents.EXTRA_EPOCH_DAY, epochDay)
            .putExtra(NotifyIntents.EXTRA_TITLE, title)
            .putExtra(NotifyIntents.EXTRA_TYPE, type.name)
        setAlarm(System.currentTimeMillis() + minutes * 60_000, pending(intent))
    }

    fun snoozeNightly(minutes: Long) {
        val intent = alertIntent("sn", NotifyIntents.ACTION_NIGHTLY)
        setAlarm(System.currentTimeMillis() + minutes * 60_000, pending(intent))
    }

    private fun cancel(key: String) {
        val action = if (key == NIGHTLY_KEY) NotifyIntents.ACTION_NIGHTLY else NotifyIntents.ACTION_ALERT
        alarmManager.cancel(pending(alertIntent(key, action)))
    }

    private fun alertIntent(key: String, action: String) =
        Intent(context, AlertReceiver::class.java)
            .setAction(action)
            .setData(Uri.parse("scheduler://alarm/$key"))

    private fun pending(intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private fun setAlarm(triggerAtMillis: Long, pi: PendingIntent) {
        try {
            // Exact-alarm permission only exists from Android 12 (API 31). Earlier versions always allow it.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                return
            }
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call. Fall back below.
        }
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
    }

    private fun LocalDateTime.toMillis() = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private companion object {
        const val REGISTRY = "keys"
        const val NIGHTLY_KEY = "nightly"
    }
}
