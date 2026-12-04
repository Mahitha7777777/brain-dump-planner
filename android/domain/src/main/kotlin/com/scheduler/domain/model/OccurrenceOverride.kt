package com.scheduler.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * Per-day state of one occurrence of a repeating entry, so completing today's "Gym"
 * does not complete every "Gym". An occurrence with no override is simply OPEN.
 * [skipped] hides the occurrence entirely (used when one occurrence is edited or deleted on its own).
 */
data class OccurrenceOverride(
    val entryId: Long,
    val date: LocalDate,
    val status: EntryStatus = EntryStatus.OPEN,
    val skipped: Boolean = false,
    val completedAt: Instant? = null,
    val cancelledAt: Instant? = null,
)
