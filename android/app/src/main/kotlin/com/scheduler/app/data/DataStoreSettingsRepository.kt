package com.scheduler.app.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scheduler.domain.model.Settings
import com.scheduler.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalTime

private val Context.settingsStore by preferencesDataStore(name = "settings")

class DataStoreSettingsRepository(context: Context) : SettingsRepository {
    private val store = context.applicationContext.settingsStore

    private object Keys {
        val weekStart = stringPreferencesKey("week_start")
        val theme = stringPreferencesKey("theme")
        val nightlyEnabled = booleanPreferencesKey("nightly_enabled")
        val nightlyMinute = intPreferencesKey("nightly_minute_of_day")
        val defaultAlert = intPreferencesKey("default_alert_minutes")
        val taskAlerts = booleanPreferencesKey("task_time_alerts")
    }

    override val settings: Flow<Settings> = store.data.map { it.toSettings() }

    override suspend fun update(transform: (Settings) -> Settings) {
        store.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.weekStart] = next.weekStart.name
            prefs[Keys.theme] = next.themeId
            prefs[Keys.nightlyEnabled] = next.nightlyEnabled
            prefs[Keys.nightlyMinute] = next.nightlyTime.hour * 60 + next.nightlyTime.minute
            prefs[Keys.defaultAlert] = next.defaultAlertOffsetMinutes
            prefs[Keys.taskAlerts] = next.taskTimeAlerts
        }
    }

    private fun Preferences.toSettings(): Settings {
        val d = Settings()
        val minute = this[Keys.nightlyMinute] ?: (d.nightlyTime.hour * 60 + d.nightlyTime.minute)
        return Settings(
            weekStart = this[Keys.weekStart]?.let { runCatching { DayOfWeek.valueOf(it) }.getOrNull() } ?: d.weekStart,
            themeId = this[Keys.theme] ?: d.themeId,
            nightlyEnabled = this[Keys.nightlyEnabled] ?: d.nightlyEnabled,
            nightlyTime = LocalTime.of(minute / 60, minute % 60),
            defaultAlertOffsetMinutes = this[Keys.defaultAlert] ?: d.defaultAlertOffsetMinutes,
            taskTimeAlerts = this[Keys.taskAlerts] ?: d.taskTimeAlerts,
        )
    }
}
