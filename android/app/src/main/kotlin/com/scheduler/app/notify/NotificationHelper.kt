package com.scheduler.app.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.scheduler.app.MainActivity
import com.scheduler.app.R
import com.scheduler.domain.model.EntryType

class NotificationHelper(private val context: Context) {

    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Reminders and task alerts", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Alerts at the time of a reminder or timed task" },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_NIGHTLY, "Nightly planning", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A nightly prompt to plan tomorrow" },
        )
    }

    fun showNightly(openTasks: Int) {
        val text = when (openTasks) {
            0 -> "Take 5 minutes to empty your head."
            1 -> "Take 5 minutes to empty your head. 1 task is still open today."
            else -> "Take 5 minutes to empty your head. $openTasks tasks are still open today."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_NIGHTLY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Plan tomorrow \uD83C\uDF19")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openTonight())
            .setAutoCancel(true)
            .addAction(0, "Start planning", openTonight())
            .addAction(0, "Snooze 15 min", broadcast(NotifyIntents.ACTION_SNOOZE_NIGHTLY, NIGHTLY_ID, Intent()))
            .build()
        notify(NIGHTLY_ID, notification)
    }

    fun showAlert(entryId: Long, epochDay: Long, title: String, type: EntryType) {
        val label = if (type == EntryType.REMINDER) "Reminder" else "Task"
        val extras = Intent()
            .putExtra(NotifyIntents.EXTRA_ENTRY_ID, entryId)
            .putExtra(NotifyIntents.EXTRA_EPOCH_DAY, epochDay)
            .putExtra(NotifyIntents.EXTRA_TITLE, title)
            .putExtra(NotifyIntents.EXTRA_TYPE, type.name)
        val id = notificationId(entryId, epochDay)
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(openApp())
            .setAutoCancel(true)
            .addAction(0, "Mark done", broadcast(NotifyIntents.ACTION_DONE, id, extras))
            .addAction(0, "Snooze 10 min", broadcast(NotifyIntents.ACTION_SNOOZE, id, extras))
            .build()
        notify(id, notification)
    }

    fun cancel(id: Int) = NotificationManagerCompat.from(context).cancel(id)

    private fun notify(id: Int, notification: android.app.Notification) {
        val manager = NotificationManagerCompat.from(context)
        // Without the notification permission (Android 13+) the system drops notifications.
        if (!manager.areNotificationsEnabled()) return
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked while posting. Nothing useful to do.
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, 0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun openTonight(): PendingIntent = PendingIntent.getActivity(
        context, 1,
        Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(NotifyIntents.EXTRA_OPEN_TONIGHT, true),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun broadcast(action: String, requestCode: Int, extras: Intent): PendingIntent {
        val intent = Intent(context, ActionReceiver::class.java).setAction(action)
        intent.putExtras(extras)
        intent.putExtra(EXTRA_NOTIFICATION_ID, requestCode)
        // Unique request code per notification so actions on different notifications don't collide.
        return PendingIntent.getBroadcast(
            context, requestCode + action.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_NIGHTLY = "nightly"
        const val NIGHTLY_ID = 1
        const val EXTRA_NOTIFICATION_ID = "notificationId"

        fun notificationId(entryId: Long, epochDay: Long): Int = (31 * entryId + epochDay).toInt().coerceAtLeast(100) + 100
    }
}
