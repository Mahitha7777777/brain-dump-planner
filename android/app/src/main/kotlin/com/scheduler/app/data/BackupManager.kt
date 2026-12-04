package com.scheduler.app.data

import com.scheduler.app.data.db.CategoryEntity
import com.scheduler.app.data.db.EntryEntity
import com.scheduler.app.data.db.OverrideEntity
import com.scheduler.app.data.db.PlanningNightEntity
import com.scheduler.app.data.db.RecurrenceEntity
import com.scheduler.app.data.db.SchedulerDao
import com.scheduler.domain.model.Settings
import com.scheduler.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * Exports everything to one JSON document and restores it. The file is the user's only protection
 * against uninstalling the app or losing the phone, so import validates before it touches any data.
 */
class BackupManager(private val dao: SchedulerDao, private val settings: SettingsRepository) {

    suspend fun export(): String {
        val s = settings.settings.first()
        return JSONObject().apply {
            put("format", FORMAT)
            put("version", VERSION)
            put("categories", JSONArray(dao.allCategories().map { it.toJson() }))
            put("recurrences", JSONArray(dao.allRules().map { it.toJson() }))
            put("entries", JSONArray(dao.allEntries().map { it.toJson() }))
            put("overrides", JSONArray(dao.allOverrides().map { it.toJson() }))
            put("planningNights", JSONArray(dao.allNights()))
            put(
                "settings",
                JSONObject()
                    .put("weekStart", s.weekStart.name)
                    .put("themeId", s.themeId)
                    .put("nightlyEnabled", s.nightlyEnabled)
                    .put("nightlyMinuteOfDay", s.nightlyTime.hour * 60 + s.nightlyTime.minute)
                    .put("defaultAlertOffsetMinutes", s.defaultAlertOffsetMinutes)
                    .put("taskTimeAlerts", s.taskTimeAlerts),
            )
        }.toString(2)
    }

    /** Replaces all data with the backup. Throws [IllegalArgumentException] for a file that is not a valid backup. */
    suspend fun import(json: String) {
        val parsed = try {
            parse(json)
        } catch (e: JSONException) {
            throw IllegalArgumentException("This file is not a valid Scheduler backup.", e)
        }
        dao.replaceAll(parsed.categories, parsed.rules, parsed.entries, parsed.overrides, parsed.nights)
        parsed.settings?.let { restored -> settings.update { restored } }
    }

    private class Parsed(
        val categories: List<CategoryEntity>,
        val rules: List<RecurrenceEntity>,
        val entries: List<EntryEntity>,
        val overrides: List<OverrideEntity>,
        val nights: List<PlanningNightEntity>,
        val settings: Settings?,
    )

    private fun parse(json: String): Parsed {
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "This file is not a Scheduler backup." }
        require(root.optInt("version") <= VERSION) { "This backup was made by a newer version of the app." }
        val s = root.optJSONObject("settings")
        return Parsed(
            categories = root.getJSONArray("categories").objects().map { it.toCategory() },
            rules = root.getJSONArray("recurrences").objects().map { it.toRule() },
            entries = root.getJSONArray("entries").objects().map { it.toEntry() },
            overrides = root.getJSONArray("overrides").objects().map { it.toOverride() },
            nights = root.getJSONArray("planningNights").let { a -> List(a.length()) { PlanningNightEntity(a.getLong(it)) } },
            settings = s?.let {
                val minute = it.getInt("nightlyMinuteOfDay")
                Settings(
                    weekStart = DayOfWeek.valueOf(it.getString("weekStart")),
                    themeId = it.getString("themeId"),
                    nightlyEnabled = it.getBoolean("nightlyEnabled"),
                    nightlyTime = LocalTime.of(minute / 60, minute % 60),
                    defaultAlertOffsetMinutes = it.getInt("defaultAlertOffsetMinutes"),
                    taskTimeAlerts = it.getBoolean("taskTimeAlerts"),
                )
            },
        )
    }

    private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

    private fun JSONObject.longOrNull(key: String): Long? = if (isNull(key) || !has(key)) null else getLong(key)
    private fun JSONObject.intOrNull(key: String): Int? = if (isNull(key) || !has(key)) null else getInt(key)

    private fun CategoryEntity.toJson() = JSONObject().put("id", id).put("name", name).put("colorArgb", colorArgb)
    private fun JSONObject.toCategory() = CategoryEntity(getLong("id"), getString("name"), getLong("colorArgb"))

    private fun RecurrenceEntity.toJson() = JSONObject()
        .put("id", id).put("frequency", frequency).put("repeatInterval", repeatInterval).put("weekdayMask", weekdayMask)
        .put("endEpochDay", endEpochDay ?: JSONObject.NULL).put("occurrenceCount", occurrenceCount ?: JSONObject.NULL)

    private fun JSONObject.toRule() = RecurrenceEntity(
        getLong("id"), getString("frequency"), getInt("repeatInterval"), getInt("weekdayMask"),
        longOrNull("endEpochDay"), intOrNull("occurrenceCount"),
    )

    private fun EntryEntity.toJson() = JSONObject()
        .put("id", id).put("type", type).put("title", title).put("notes", notes)
        .put("dateEpochDay", dateEpochDay).put("minuteOfDay", minuteOfDay ?: JSONObject.NULL)
        .put("priority", priority).put("categoryId", categoryId ?: JSONObject.NULL).put("status", status)
        .put("alertOffsetMinutes", alertOffsetMinutes ?: JSONObject.NULL)
        .put("recurrenceId", recurrenceId ?: JSONObject.NULL)
        .put("completedAtMs", completedAtMs ?: JSONObject.NULL).put("cancelledAtMs", cancelledAtMs ?: JSONObject.NULL)

    private fun JSONObject.toEntry() = EntryEntity(
        id = getLong("id"), type = getString("type"), title = getString("title"), notes = getString("notes"),
        dateEpochDay = getLong("dateEpochDay"), minuteOfDay = intOrNull("minuteOfDay"),
        priority = getString("priority"), categoryId = longOrNull("categoryId"), status = getString("status"),
        alertOffsetMinutes = intOrNull("alertOffsetMinutes"), recurrenceId = longOrNull("recurrenceId"),
        completedAtMs = longOrNull("completedAtMs"), cancelledAtMs = longOrNull("cancelledAtMs"),
    )

    private fun OverrideEntity.toJson() = JSONObject()
        .put("entryId", entryId).put("dateEpochDay", dateEpochDay).put("status", status).put("skipped", skipped)
        .put("completedAtMs", completedAtMs ?: JSONObject.NULL).put("cancelledAtMs", cancelledAtMs ?: JSONObject.NULL)

    private fun JSONObject.toOverride() = OverrideEntity(
        getLong("entryId"), getLong("dateEpochDay"), getString("status"), getBoolean("skipped"),
        longOrNull("completedAtMs"), longOrNull("cancelledAtMs"),
    )

    private companion object {
        const val FORMAT = "scheduler-backup"
        const val VERSION = 1
    }
}
