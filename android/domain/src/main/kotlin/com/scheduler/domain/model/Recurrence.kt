package com.scheduler.domain.model

import java.time.DayOfWeek
import java.time.LocalDate

enum class Frequency { DAILY, WEEKLY, MONTHLY }

/**
 * A repeat rule. The first occurrence is the start date of the entry that owns it.
 * End: at most one of [endDate] (inclusive) or [count] (total occurrences). Both null means never ends.
 */
data class Recurrence(
    val id: Long = 0,
    val frequency: Frequency,
    val interval: Int = 1,
    /** Used by WEEKLY. Empty means the weekday of the start date. */
    val weekdays: Set<DayOfWeek> = emptySet(),
    val endDate: LocalDate? = null,
    val count: Int? = null,
) {
    init {
        require(interval >= 1) { "Interval must be at least 1" }
        require(count == null || count >= 1) { "Count must be at least 1" }
        require(endDate == null || count == null) { "Use either an end date or a count, not both" }
    }
}
