package com.scheduler.domain.model

import java.time.DayOfWeek
import java.time.LocalTime

data class Settings(
    val weekStart: DayOfWeek = DayOfWeek.SUNDAY,
    val themeId: String = "charcoal",
    val nightlyEnabled: Boolean = true,
    val nightlyTime: LocalTime = LocalTime.of(22, 0),
    /** Minutes before the event to alert when an entry has no alert of its own. */
    val defaultAlertOffsetMinutes: Int = 0,
    /** Also alert for tasks that have a time (reminders always alert). */
    val taskTimeAlerts: Boolean = true,
) {
    init {
        require(weekStart == DayOfWeek.SUNDAY || weekStart == DayOfWeek.MONDAY) { "Week must start on Sunday or Monday" }
        require(defaultAlertOffsetMinutes >= 0) { "Alert offset must not be negative" }
    }
}
